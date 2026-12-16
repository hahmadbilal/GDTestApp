package com.gamedistrict.promo

import com.gamedistrict.promo.data.BridgeMessages
import com.gamedistrict.promo.data.ImageStore
import com.gamedistrict.promo.data.JsonCache
import com.gamedistrict.promo.data.ParseResult
import com.gamedistrict.promo.data.PromoRequestBody
import com.gamedistrict.promo.data.PromoResponseParser
import com.gamedistrict.promo.domain.Assignment
import com.gamedistrict.promo.domain.Backoff
import com.gamedistrict.promo.domain.Cancellable
import com.gamedistrict.promo.domain.ErrorReasons
import com.gamedistrict.promo.domain.FileStore
import com.gamedistrict.promo.domain.ImageDownloader
import com.gamedistrict.promo.domain.ImageProbe
import com.gamedistrict.promo.domain.WorkQueue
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
import com.gamedistrict.promo.model.PromoEvent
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
    private val work: WorkQueue,
    private val files: FileStore,
    downloader: ImageDownloader,
    probe: ImageProbe,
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
    private val events = EventPipeline(http, main, work, files, store, config.serverUrl + "/v1/events", config.platform, log)
    private val images = ImageStore(files, downloader, probe, wallClock, work)

    // Images per item (SRS FR-30, FR-63): ready paths, loading, or failed.
    private class Images(val iconPath: String?, val creativePath: String?, val failed: Boolean)
    private val itemImages = HashMap<String, Images?>() // keyed by item id and URLs; null value = loading
    private fun PromoItem.imageKey() = "$id|$iconUrl|$creativeUrl"
    private val reportedErrors = HashSet<String>()
    private var holdoutReported = false
    private var lastSeenIconItem: Long? = null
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
        events.load(legacyEventsPath)
        reportIdentity()
        work.submit({ files.readText(ANSWER_FILE) }) { text ->
            if (running && settings == null) restoreCachedAnswer(text)
        }
        fetch()
    }

    var legacyEventsPath: String? = null

    fun stop() {
        running = false
        inFlight = false
        generation++
        timer?.cancel(); timeout?.cancel()
        events.stop()
        // SRS X-7, FR-07: nothing may stay on screen without an engine behind it.
        if (shownItem != null && dismissReason == null) out.dismissPromo(REASON_STOPPED)
        shownItem = null; opened = false; dismissReason = null; storeAway = false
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
                val text = JsonCache.answer(wallClock(), source(), result.body!!)
                work.submit({ files.writeTextAtomic(ANSWER_FILE, text) }) {}
                // A good answer means the network works again: retry images that failed (SRS FR-63).
                itemImages.entries.removeAll { it.value?.failed == true }
                receive(parsed.settings, wallClock())
                schedule(parsed.settings.refreshSeconds * 1000L)
            }
        }
    }

    private fun fail(reason: String, result: HttpResult?) {
        log("promo request failed: $reason")
        lastError = reason
        trackError(reason, 0)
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

    private fun restoreCachedAnswer(text: String?) {
        val cached = JsonCache.read(text) ?: return
        if (cached.source != source()) return // SRS FR-05: never another server's answer
        val at = cached.savedAt
        if (wallClock() - at > CACHE_MAX_AGE_MS || at - wallClock() > CLOCK_SKEW_MS) return
        val parsed = PromoResponseParser.parse(cached.body) as? ParseResult.Ok ?: return // re-sanitized on load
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
        events.paused = !newSettings.enabled
        if (newSettings.holdout && newSettings.enabled && !holdoutReported) { holdoutReported = true; track("holdout", "", 0) }
        reportIdentity()
        prefetch()
        publish()
    }

    // --- events (SRS FR-65–FR-67, FR-82) ---

    private fun track(type: String, placement: String?, targetId: Long, reason: String? = null) {
        if (!running) return
        events.add(PromoEvent(type, placement, targetId, assignment.experimentId, assignment.variantName,
            Uuid.random().toString(), wallClock() / 1000, reason, config.appKey, playerId))
    }

    private fun trackError(reason: String, targetId: Long) {
        if (reportedErrors.add(reason)) track("error", null, targetId, reason)
    }

    // --- images (SRS FR-30, FR-63, FR-64; NFR-06) ---

    private fun candidates(): List<PromoItem> {
        val s = settings ?: return emptyList()
        if (!s.wantsPromo) return emptyList()
        return s.items.filter { it.storeId !in installed && it.storeId != config.ownPackage }
    }

    /** Loads the images of the first two items that can still be shown. */
    private fun prefetch() {
        for (item in candidates().filter { itemImages[it.imageKey()]?.failed != true }.take(PREFETCH_ITEMS)) {
            if (itemImages.containsKey(item.imageKey())) continue
            itemImages[item.imageKey()] = null
            images.ensure(item.iconUrl) { icon ->
                if (!running) return@ensure // a stopped engine's late callback
                images.ensure(item.creativeUrl) { creative ->
                    if (!running) return@ensure
                    val ok = icon != null && creative != null
                    itemImages[item.imageKey()] = Images(icon, creative, !ok)
                    if (!ok) trackError(ErrorReasons.MISSING_IMAGES, item.id)
                    images.trim(settings?.items?.flatMap { listOf(it.iconUrl, it.creativeUrl) }?.toSet() ?: emptySet())
                    if (!ok) prefetch()
                    publish()
                }
            }
        }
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
        for (item in candidates()) {
            val img = itemImages[item.imageKey()] ?: return null // first item still loading: wait, keep answer order
            if (!img.failed) return item
        }
        return null
    }

    private fun publish() {
        if (!running || promoShowing) return // the icon stays as it was while the full-screen is open
        val item = eligibleItem()
        val next = PromoState(
            iconVisible = item != null,
            item = item,
            iconPath = item?.let { itemImages[it.imageKey()]?.iconPath },
            iconPosition = assignment.iconPosition,
            experimentId = assignment.experimentId,
            variant = assignment.variantName,
            closeDelaySeconds = settings?.closeDelaySeconds ?: 3f,
        )
        if (next == state) return
        state = next
        // SRS FR-66: one icon `seen` per appearance; a refresh that keeps the icon is not a new one.
        val shownId = next.item?.id
        if (shownId != null && shownId != lastSeenIconItem) track("seen", "icon", shownId)
        lastSeenIconItem = shownId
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
            prefetch()
            publish()
            return false
        }
        shownItem = item
        opened = false
        dismissReason = null
        if (!out.showPromo(BridgeMessages.promo(item, state.closeDelaySeconds, itemImages[item.imageKey()]?.creativePath))) { shownItem = null; return false }
        return true
    }

    fun promoShown() {
        val item = shownItem ?: return
        if (opened || dismissReason != null) return
        // SRS FR-45: the app went to the background while the shell prepared the promo.
        if (sessions.inBackground) { requestDismiss(REASON_BACKGROUND); return }
        opened = true
        openedAt = main.nowMillis()
        openedThisSession++
        lastSeenIconItem = null // the icon is gone while the full-screen is open
        track("seen", "fullscreen", item.id)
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
        track("tapped", "fullscreen", item.id) // SRS FR-50: before the store opens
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
        if (wasOpened) { track("closed", "fullscreen", item.id); out.message(BridgeMessages.closed(item.id, reason)) }
        state = PromoState.EMPTY // the icon comes back as a new appearance (SRS FR-66)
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
            reportedErrors.clear()
            holdoutReported = false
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
        const val ANSWER_FILE = "answer.json"
        const val PREFETCH_ITEMS = 2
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
        /** Engine stopped or restarted; never sent over the bridge (the host raises its own close). */
        const val REASON_STOPPED = "stopped"
        const val BACKEND_CSHARP = "csharp"
        const val BACKEND_KMP = "kmp"
    }
}
