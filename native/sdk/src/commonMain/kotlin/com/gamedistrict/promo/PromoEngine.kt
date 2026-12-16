package com.gamedistrict.promo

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
import com.gamedistrict.promo.domain.VariantAssigner
import com.gamedistrict.promo.model.HttpResult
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

/**
 * Spike engine: fetch → parse → sanitize → assign variant → pick item → publish state, with refresh,
 * backoff, watchdog and the cached answer of SRS FR-61. Main-queue only. Events, images and the
 * full-screen flow are later slices.
 */
internal class PromoEngine(
    private val config: EngineConfig,
    private val http: HttpClient,
    private val store: KeyValueStore,
    private val main: MainQueue,
    private val installedApps: InstalledApps,
    private val wallClock: () -> Long,
    private val random: () -> Double,
    private val log: (String) -> Unit,
) {
    var level = 0
        private set
    var state = PromoState.EMPTY
        private set
    var listener: ((PromoState) -> Unit)? = null
    lateinit var playerId: String
        private set

    private val assigner = VariantAssigner(store)
    private var settings: PromoSettings? = null
    private var settingsAt = 0L
    private var assignment = Assignment.NONE
    private var installed: Set<String> = emptySet()
    private var lastError: String? = null
    private var failures = 0
    private var generation = 0
    private var timer: Cancellable? = null
    private var watchdog: Cancellable? = null
    private var running = false

    fun start(playerIdOverride: String?) {
        if (running) return
        running = true
        playerId = playerIdOverride?.takeIf { it.isNotBlank() }?.also { store.setString(PLAYER_KEY, it) }
            ?: store.getString(PLAYER_KEY)
            ?: Uuid.random().toString().also { store.setString(PLAYER_KEY, it) }
        restoreCachedAnswer()
        fetch()
    }

    fun stop() {
        running = false
        generation++
        timer?.cancel(); watchdog?.cancel()
    }

    fun setLevel(value: Int) {
        level = maxOf(0, value)
        publish()
    }

    private fun fetch() {
        if (!running) return
        val gen = ++generation
        installed = installedApps.installed(config.games).toSet()
        val body = PromoRequestBody.build(config.appKey, playerId, installed.toList(), level, VERSION, config.platform, config.host)
        watchdog = main.postDelayed(WATCHDOG_MS) { if (gen == generation) onResult(gen, null) }
        http.postJson(config.serverUrl + "/v1/promo", body, PROMO_TIMEOUT_SECONDS, PromoResponseParser.MAX_BODY_BYTES) { onResult(gen, it) }
    }

    private fun onResult(gen: Int, result: HttpResult?) {
        if (gen != generation || !running) return // an answer the watchdog gave up on, or after stop()
        generation++
        watchdog?.cancel()
        val reason = ErrorReasons.forFetch(result)
        if (reason != null) return fail(reason, result)
        when (val parsed = PromoResponseParser.parse(result!!.body)) {
            is ParseResult.Rejected -> { log("answer rejected: ${parsed.error}"); fail(ErrorReasons.BAD_ANSWER, result) }
            is ParseResult.Ok -> {
                failures = 0
                lastError = null
                store.setString(CACHE_KEY, result.body!!)
                store.setString(CACHE_AT_KEY, wallClock().toString())
                apply(parsed.settings, wallClock())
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
        timer = main.postDelayed(delayMs) { fetch() }
    }

    private fun restoreCachedAnswer() {
        val at = store.getString(CACHE_AT_KEY)?.toLongOrNull() ?: return
        if (wallClock() - at > CACHE_MAX_AGE_MS) return
        val parsed = PromoResponseParser.parse(store.getString(CACHE_KEY)) as? ParseResult.Ok ?: return
        apply(parsed.settings, at)
    }

    private fun apply(newSettings: PromoSettings, at: Long) {
        settings = newSettings
        settingsAt = at
        // Kill switch (enabled = false) applies at once and drops the assignment.
        assignment = if (newSettings.enabled) assigner.resolve(newSettings.experiment, playerId) else Assignment.NONE
        publish()
    }

    private fun publish() {
        val s = settings
        val item = s?.takeIf { it.wantsPromo }?.items?.firstOrNull { it.storeId !in installed && it.storeId != config.ownPackage }
        val next = PromoState(
            iconVisible = item != null && level >= s!!.iconAfterLevel,
            item = item,
            iconPosition = assignment.iconPosition,
            experimentId = assignment.experimentId,
            variant = assignment.variantName,
            closeDelaySeconds = s?.closeDelaySeconds ?: 3f,
            lastError = lastError,
        )
        if (next == state) return
        state = next
        listener?.invoke(next)
    }

    companion object {
        const val VERSION = "0.1.0-spike"
        const val PLAYER_KEY = "gdpromo.player_id"
        const val CACHE_KEY = "gdpromo.answer"
        const val CACHE_AT_KEY = "gdpromo.answer_at"
        const val PROMO_TIMEOUT_SECONDS = 5
        const val WATCHDOG_MS = 30_000L
        const val DEFAULT_RETRY_SECONDS = 60
        const val MAX_RETRY_SECONDS = 900
        const val CACHE_MAX_AGE_MS = 7L * 24 * 3600 * 1000
    }
}
