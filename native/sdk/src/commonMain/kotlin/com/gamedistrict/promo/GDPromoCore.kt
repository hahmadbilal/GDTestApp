package com.gamedistrict.promo

import com.gamedistrict.promo.data.BridgeMessages
import com.gamedistrict.promo.data.PromotedGamesJson
import com.gamedistrict.promo.domain.HttpClient
import com.gamedistrict.promo.domain.InstalledApps
import com.gamedistrict.promo.domain.KeyValueStore
import com.gamedistrict.promo.domain.MainQueue
import com.gamedistrict.promo.domain.ServerUrl
import com.gamedistrict.promo.domain.StoreLauncher
import com.gamedistrict.promo.domain.FileStore
import com.gamedistrict.promo.domain.ImageDownloader
import com.gamedistrict.promo.domain.ImageProbe
import com.gamedistrict.promo.domain.WorkQueue
import com.gamedistrict.promo.model.PromoState
import kotlin.native.ObjCName
import kotlin.random.Random

/** Receives bridge messages (protocol v1 envelopes: state, opened, closed, identity, backend) on the main thread. */
@ObjCName("GDPListener", exact = true)
fun interface GDPromoListener {
    fun onMessage(messageJson: String)
}

/** Start options as plain properties, so adding one later is not a breaking change (design §3.3). */
@ObjCName("GDPOptions", exact = true)
class GDPromoOptions {
    var host: String = "native"
    var playerId: String? = null
    var experimentId: String? = null
    var variant: String? = null
    var promotedGamesJson: String? = null
    var legacyEventsPath: String? = null
}

/**
 * The SDK's own native container (Android Dialog, iOS view controller), not game code. The core decides
 * when to show and dismiss; the container reports back with promoShown / promoShowFailed / promoDismissed.
 */
@ObjCName("GDPRenderer", exact = true)
interface GDPromoRenderer {
    fun showPromo(promoJson: String)
    fun dismissPromo(reason: String)
}

/**
 * The one public entry point of the core (design §3.3). Strings and primitives only. Every method must be
 * called on the platform main thread, returns at once and never throws (SRS FR-02, FR-03).
 */
@ObjCName("GDPCore", exact = true)
class GDPromoCore internal constructor(
    private val platform: String,
    private val ownPackage: String,
    private val http: HttpClient,
    private val store: KeyValueStore,
    private val main: MainQueue,
    private val installedApps: InstalledApps,
    private val storeLauncher: StoreLauncher,
    private val work: WorkQueue,
    private val files: FileStore,
    private val downloader: ImageDownloader,
    private val probe: ImageProbe,
    private val wallClock: () -> Long,
) {
    private var engine: PromoEngine? = null
    private var startedWith: Pair<String, String>? = null
    private var listener: GDPromoListener? = null
    private var renderer: GDPromoRenderer? = null
    private var pendingLevel = 0
    var verboseLogging = false

    val level: Int get() = engine?.level ?: pendingLevel
    val playerId: String? get() = engine?.playerId
    val stateJson: String get() = BridgeMessages.state(engine?.state ?: PromoState.EMPTY)
    val promoShowing: Boolean get() = engine?.promoShowing ?: false
    internal val lastError: String? get() = engine?.lastError
    internal val holdout: Boolean get() = engine?.holdout ?: false

    /**
     * Starts the core. Returns false (and does nothing) for a blank app key or a server URL that is not
     * absolute http(s). The same key and URL again do nothing; a new key or URL restarts (SRS FR-05).
     */
    fun start(appKey: String, serverUrl: String, options: GDPromoOptions): Boolean = guard(false) {
        val url = ServerUrl.normalize(serverUrl)
        val key = appKey.trim()
        if (key.isEmpty() || url == null) { log("start refused: bad app key or server URL"); return@guard false }
        if (startedWith == key to url) return@guard true
        engine?.stop()
        val config = EngineConfig(key, url, platform, options.host, ownPackage, PromotedGamesJson.parse(options.promotedGamesJson))
        val e = PromoEngine(config, http, store, main, installedApps, storeLauncher, work, files, downloader, probe, wallClock,
            { Random.nextDouble() }, ::log, Output())
        e.setLevel(pendingLevel)
        e.legacyEventsPath = options.legacyEventsPath
        engine = e
        startedWith = key to url
        e.start(options.playerId, options.experimentId, options.variant)
        true
    }

    fun setLevel(level: Int) {
        guard(Unit) {
            pendingLevel = maxOf(0, level)
            engine?.setLevel(level)
        }
    }

    fun setListener(listener: GDPromoListener?) { this.listener = listener }

    fun setRenderer(renderer: GDPromoRenderer?) { this.renderer = renderer }

    /** The player tapped the icon. Returns whether the renderer was asked to show the promo (SRS FR-34). */
    fun iconTapped(): Boolean = guard(false) { engine?.iconTapped() ?: false }

    /** Container: the promo is on screen. Raises `opened` once (SRS FR-07). */
    fun promoShown() { guard(Unit) { engine?.promoShown() } }

    /** Container: the promo could not be presented (SRS FR-39). */
    fun promoShowFailed(reason: String) { guard(Unit) { engine?.promoShowFailed(reason) } }

    /** Container: Close or back was pressed (`close`, `back`). Ignored during the countdown (SRS FR-43). */
    fun closeRequested(source: String) { guard(Unit) { engine?.closeRequested(source) } }

    /** Container: Install was pressed (SRS FR-50). */
    fun installTapped() { guard(Unit) { engine?.installTapped() } }

    /** Container: the promo is gone, whatever the cause. Raises `closed` once (SRS FR-07). */
    fun promoDismissed() { guard(Unit) { engine?.promoDismissed() } }

    /** Shell: the app went to background (SRS FR-45, FR-55). */
    fun onBackground() { guard(Unit) { engine?.onBackground() } }

    /** Shell: the app came back to foreground (SRS FR-55). */
    fun onForeground() { guard(Unit) { engine?.onForeground() } }

    fun stop() { guard(Unit) { engine?.stop(); engine = null; startedWith = null } }

    private inline fun <T> guard(fallback: T, block: () -> T): T =
        try { block() } catch (e: Throwable) { log("internal error: ${e::class.simpleName}: ${e.message}"); fallback }

    private fun log(message: String) { if (verboseLogging) println("[GDPromo] $message") }

    private inner class Output : EngineOutput {
        override fun message(json: String) {
            try { listener?.onMessage(json) } catch (e: Throwable) { log("listener threw: ${e::class.simpleName}") }
        }
        override fun showPromo(promoJson: String): Boolean {
            val r = renderer ?: return false
            try { r.showPromo(promoJson) } catch (e: Throwable) { log("renderer threw: ${e::class.simpleName}"); return false }
            return true
        }
        override fun dismissPromo(reason: String) {
            try { renderer?.dismissPromo(reason) } catch (e: Throwable) { log("renderer threw: ${e::class.simpleName}") }
        }
    }

    companion object {
        const val VERSION = PromoEngine.VERSION

        /** True when [start] would accept this key and URL; for hosts that start the core asynchronously. */
        fun canStart(appKey: String, serverUrl: String): Boolean = appKey.isNotBlank() && ServerUrl.normalize(serverUrl) != null
    }
}
