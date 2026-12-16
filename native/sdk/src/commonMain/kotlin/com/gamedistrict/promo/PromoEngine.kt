package com.gamedistrict.promo

import com.gamedistrict.promo.data.BridgeMessages
import com.gamedistrict.promo.data.ParseResult
import com.gamedistrict.promo.data.PromoRequestBody
import com.gamedistrict.promo.data.PromoResponseParser
import com.gamedistrict.promo.domain.Assignment
import com.gamedistrict.promo.domain.Backoff
import com.gamedistrict.promo.domain.Cancellable
import com.gamedistrict.promo.domain.ErrorReasons
import com.gamedistrict.promo.domain.HttpClient
import com.gamedistrict.promo.domain.InstalledApps
import com.gamedistrict.promo.domain.KeyValueStore
import com.gamedistrict.promo.domain.MainQueue
import com.gamedistrict.promo.domain.PromotedGame
import com.gamedistrict.promo.domain.SessionTracker
import com.gamedistrict.promo.domain.StoreLauncher
import com.gamedistrict.promo.domain.StoreTarget
import com.gamedistrict.promo.domain.VariantAssigner
import com.gamedistrict.promo.model.HttpResult
import com.gamedistrict.promo.model.PromoItem
import com.gamedistrict.promo.model.PromoSettings
import com.gamedistrict.promo.model.PromoState
import kotlin.uuid.Uuid

internal data class EngineConfig(
    val appKey: String,
    val serverUrl: String,
    val platform: String,
    val host: String,
    val ownPackage: String,
    val games: List<PromotedGame>,
)

/** Where the engine reports to the host and the native container. */
internal interface EngineOutput {
    fun message(json: String)
    fun showPromo(promoJson: String): Boolean
    fun dismissPromo(reason: String)
}

/**
 * The promo engine (design §3, §7, §8): fetch → parse → sanitize → assign → pick → publish, plus the
 * full-screen flow, sessions and caps. All state lives on the main queue; no locks.
 */
internal class PromoEngine(
    private val config: EngineConfig,
    private val http: HttpClient,
    private val store: KeyValueStore,
    private val main: MainQueue,
    private val installedApps: InstalledApps,
    private val storeLauncher: StoreLauncher,
    private val wallClock: () -> Long,
    private val random: () -> Double,
    private val log: (String) -> Unit,
    private val out: EngineOutput,
) {
    var level = 0
        private set
    var state = PromoState.EMPTY
        private set
    lateinit var playerId: String
        private set
    var lastError: String? = null
        private set

    private val assigner = VariantAssigner(store)
    private val sessions = SessionTracker()
    private var settings: PromoSettings? = null
    private var settingsAt = 0L
    private var pending: PromoSettings? = null
    private var assignment = Assignment.NONE
    private var installed: Set<String> = emptySet()
    private var failures = 0
    private var generation = 0
    private var timer: Cancellable? = null
    private var timeout: Cancellable? = null
    private var nextFetchAt = 0L
    private var running = false
    private var inFlight = false
    private var lastIdentity = ""
    private var openedThisSession = 0

    // Full-screen flow
    private var shownItem: PromoItem? = null
    private var opened = false
    private var openedAt = 0L
    private var dismissReason: String? = null
    private var storeAway = false

    val holdout: Boolean get() = settings?.holdout == true
    val promoShowing: Boolean get() = shownItem != null

    fun start(playerIdOption: String?, experimentId: String?, variant: String?) {
        if (running) return
        running = true
        playerId = playerIdOption?.takeIf { isUuid(it) }?.also { store.setString(PLAYER_KEY, it) }
            ?: store.getString(PLAYER_KEY)?.takeIf { isUuid(it) }
            ?: Uuid.random().toString().also { store.setString(PLAYER_KEY, it) }
        assigner.import(experimentId, variant)
        restoreCachedAnswer()
        reportIdentity()
        fetch()
    }

    fun stop() {
        running = false
        inFlight = false
        generation++
        timer?.cancel(); timeout?.cancel()
        shownItem = null
    }

    fun setLevel(value: Int) {
        level = maxOf(0, value)
        publish()
    }

    // --- network ---

    private fun fetch() {
        if (!running) return
        timer?.cancel()
        val gen = ++generation
        inFlight = true
        installed = installedApps.installed(config.games).toSet()
        val body = PromoRequestBody.build(config.appKey, playerId, installed.toList(), level, VERSION, config.platform, config.host)
        // SRS FR-14: 5 s total, measured here; a late answer is dropped by its generation (FR-16).
        timeout = main.postDelayed(PROMO_TIMEOUT_SECONDS * 1000L) { onResult(gen, HttpResult(false, 0, error = "timeout")) }
        http.postJson(config.serverUrl + "/v1/promo", body, PROMO_TIMEOUT_SECONDS, PromoResponseParser.MAX_BODY_BYTES) { onResult(gen, it) }
    }

    private fun onResult(gen: Int, result: HttpResult?) {
        if (gen != generation || !running) return
        generation++
        inFlight = false
        timeout?.cancel()
        val reason = ErrorReasons.forFetch(result)
        if (reason != null) return fail(reason, result)
        when (val parsed = PromoResponseParser.parse(result!!.body)) {
            is ParseResult.Rejected -> { log("answer rejected: ${parsed.error}"); fail(ErrorReasons.BAD_ANSWER, result) }
            is ParseResult.Ok -> {
                failures = 0
                lastError = null
                store.setString(CACHE_KEY, result.body!!)
                store.setString(CACHE_AT_KEY, wallClock().toString())
                store.setString(CACHE_SOURCE_KEY, source())
                receive(parsed.settings, wallClock())
                schedule(parsed.settings.refreshSeconds * 1000L)
            }
        }
    }

    private fun fail(reason: String, result: HttpResult?) {
        log("promo request failed: $reason")
        lastError = reason
        failures++
        // SRS FR-61: keep showing the last good answer through failures, up to its max age.
        if (settings != null && wallClock() - settingsAt > CACHE_MAX_AGE_MS) { settings = null; assignment = Assignment.NONE }
        val base = (settings?.retrySeconds ?: DEFAULT_RETRY_SECONDS).toDouble()
        val delay = if (result?.isPermanentFailure == true) MAX_RETRY_SECONDS.toDouble()
            else Backoff.delaySeconds(base, failures, MAX_RETRY_SECONDS.toDouble(), random)
        publish()
        schedule((delay * 1000).toLong())
    }

    private fun schedule(delayMs: Long) {
        timer?.cancel()
        nextFetchAt = main.nowMillis() + delayMs
        if (sessions.inBackground) return // resumed on foreground
        timer = main.postDelayed(delayMs) { fetch() }
    }

    private fun source() = config.serverUrl + "|" + config.appKey

    private fun restoreCachedAnswer() {
        if (store.getString(CACHE_SOURCE_KEY) != source()) return // SRS FR-05: never another server's answer
        val at = store.getString(CACHE_AT_KEY)?.toLongOrNull() ?: return
        if (wallClock() - at > CACHE_MAX_AGE_MS || at - wallClock() > CLOCK_SKEW_MS) return
        val parsed = PromoResponseParser.parse(store.getString(CACHE_KEY)) as? ParseResult.Ok ?: return
        apply(parsed.settings, at)
    }

    /** SRS FR-48/FR-49: while a promo is open only the kill switch applies at once; the rest waits for the close. */
    private fun receive(newSettings: PromoSettings, at: Long) {
        reportBackend(newSettings.legacyBackend)
        if (promoShowing && newSettings.enabled) { pending = newSettings; settingsAt = at; return }
        pending = null
        apply(newSettings, at)
        if (promoShowing) requestDismiss(REASON_KILL_SWITCH)
    }

    private fun apply(newSettings: PromoSettings, at: Long) {
        settings = newSettings
        settingsAt = at
        assignment = if (newSettings.enabled) assigner.resolve(newSettings.experiment, playerId, newSettings.decisionVariant) else Assignment.NONE
        reportIdentity()
        publish()
    }

    private fun reportIdentity() {
        val json = BridgeMessages.identity(playerId, assignment.experimentId, assignment.variantName)
        if (json == lastIdentity) return
        lastIdentity = json
        out.message(json)
    }

    private fun reportBackend(legacy: Boolean) {
        val next = if (legacy) BACKEND_CSHARP else BACKEND_KMP
        if ((store.getString(NEXT_BACKEND_KEY) ?: BACKEND_KMP) == next) return
        store.setString(NEXT_BACKEND_KEY, next)
        out.message(BridgeMessages.backend(next))
    }

    // --- eligibility and state (SRS FR-30, FR-31, FR-37, FR-47, FR-82) ---

    private fun eligibleItem(): PromoItem? {
        val s = settings ?: return null
        if (!s.wantsPromo || openedThisSession >= s.maxFullscreenPerSession || level < s.iconAfterLevel) return null
        return s.items.firstOrNull { it.storeId !in installed && it.storeId != config.ownPackage }
    }

    private fun publish() {
        if (promoShowing) return // the icon stays as it was while the full-screen is open
        val item = eligibleItem()
        val next = PromoState(
            iconVisible = item != null,
            item = item,
            iconPosition = assignment.iconPosition,
            experimentId = assignment.experimentId,
            variant = assignment.variantName,
            closeDelaySeconds = settings?.closeDelaySeconds ?: 3f,
        )
        if (next == state) return
        state = next
        out.message(BridgeMessages.state(next))
    }

    // --- full-screen flow (SRS FR-34, FR-36, FR-39, FR-43, FR-45, FR-48–FR-53) ---

    fun iconTapped(): Boolean {
        if (!running || promoShowing) return false
        val item = state.item?.takeIf { state.iconVisible } ?: return false
        // SRS FR-36: the game may have been installed since the icon appeared.
        val candidates = config.games.filter { it.packageName == item.storeId }
        if (candidates.isNotEmpty() && installedApps.installed(candidates).contains(item.storeId)) {
            installed = installed + item.storeId
            publish()
            return false
        }
        shownItem = item
        opened = false
        dismissReason = null
        if (!out.showPromo(BridgeMessages.promo(item, state.closeDelaySeconds))) { shownItem = null; return false }
        return true
    }

    fun promoShown() {
        val item = shownItem ?: return
        if (opened) return
        opened = true
        openedAt = main.nowMillis()
        openedThisSession++
        out.message(BridgeMessages.opened(item.id))
    }

    fun promoShowFailed(reason: String) {
        if (shownItem == null || opened) return
        log("promo not shown: $reason")
        shownItem = null
    }

    fun closeRequested(source: String) {
        if (!opened || dismissReason != null) return
        if (main.nowMillis() - openedAt < (state.closeDelaySeconds * 1000).toLong()) return // SRS FR-43
        log("close requested by $source")
        requestDismiss(REASON_USER)
    }

    fun installTapped() {
        val item = shownItem ?: return
        if (!opened || storeAway || dismissReason != null) return
        storeAway = true
        storeLauncher.open(StoreTarget(item.storeId, item.storeUrl, item.appStoreId)) { ok ->
            if (shownItem === item) requestDismiss(if (ok) REASON_INSTALL else REASON_STORE_FAILED)
        }
    }

    private fun requestDismiss(reason: String) {
        if (shownItem == null || dismissReason != null) return
        dismissReason = reason
        out.dismissPromo(reason)
    }

    fun promoDismissed() {
        val item = shownItem ?: return
        val reason = dismissReason ?: REASON_USER
        val wasOpened = opened
        shownItem = null; opened = false; dismissReason = null; storeAway = false
        if (wasOpened) out.message(BridgeMessages.closed(item.id, reason))
        val p = pending
        if (p != null) { pending = null; apply(p, settingsAt) } else publish()
    }

    // --- lifecycle (SRS FR-45, FR-55) ---

    fun onBackground() {
        sessions.onBackground(main.nowMillis())
        timer?.cancel()
        if (opened && !storeAway) requestDismiss(REASON_BACKGROUND)
    }

    fun onForeground() {
        storeAway = false
        val newSession = sessions.onForeground(main.nowMillis())
        if (!running) return
        if (newSession) {
            openedThisSession = 0
            publish()
            fetch()
        } else if (!inFlight) {
            val wait = nextFetchAt - main.nowMillis()
            if (wait <= 0) fetch() else { timer?.cancel(); timer = main.postDelayed(wait) { fetch() } }
        }
    }

    private fun isUuid(s: String) = try { Uuid.parse(s); true } catch (_: IllegalArgumentException) { false }

    companion object {
        const val VERSION = "0.2.0"
        const val PLAYER_KEY = "gdpromo.core.player_id"
        const val CACHE_KEY = "gdpromo.core.answer"
        const val CACHE_AT_KEY = "gdpromo.core.answer_at"
        const val CACHE_SOURCE_KEY = "gdpromo.core.answer_source"
        const val NEXT_BACKEND_KEY = "gdpromo.core.next_backend"
        const val PROMO_TIMEOUT_SECONDS = 5
        const val DEFAULT_RETRY_SECONDS = 60
        const val MAX_RETRY_SECONDS = 900
        const val CACHE_MAX_AGE_MS = 7L * 24 * 3600 * 1000
        const val CLOCK_SKEW_MS = 24L * 3600 * 1000
        const val REASON_USER = "user"
        const val REASON_INSTALL = "install"
        const val REASON_KILL_SWITCH = "kill_switch"
        const val REASON_BACKGROUND = "background"
        const val REASON_STORE_FAILED = "store_failed"
        const val BACKEND_CSHARP = "csharp"
        const val BACKEND_KMP = "kmp"
    }
}
