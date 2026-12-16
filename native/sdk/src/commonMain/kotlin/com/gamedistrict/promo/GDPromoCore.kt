package com.gamedistrict.promo

import com.gamedistrict.promo.data.PromoStateJson
import com.gamedistrict.promo.data.PromotedGamesJson
import com.gamedistrict.promo.domain.HttpClient
import com.gamedistrict.promo.domain.InstalledApps
import com.gamedistrict.promo.domain.KeyValueStore
import com.gamedistrict.promo.domain.MainQueue
import com.gamedistrict.promo.domain.ServerUrl
import com.gamedistrict.promo.domain.StoreLauncher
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
 * Draws the full-screen promo for the host (native container). The core decides when; the host only
 * renders the item in [stateJson] and calls [GDPromoCore.promoClosed] when the player closes it.
 */
@ObjCName("GDPRenderer", exact = true)
interface GDPromoRenderer {
    fun showPromo(promoJson: String)
    fun dismissPromo(reason: String)
}

/**
 * The one public entry point of the core. Strings and primitives only, so the iOS header and the
 * Java/Unity surface stay small and stable. Every method must be called on the platform main thread.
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
    private val wallClock: () -> Long,
) {
    private var engine: PromoEngine? = null
    private var listener: GDPromoListener? = null
    private var renderer: GDPromoRenderer? = null
    private var pendingLevel = 0
    var verboseLogging = false

    /** True between a promo shown by [iconTapped] and [promoClosed]. */
    var promoShowing = false
        private set

    val level: Int get() = engine?.level ?: pendingLevel
    val playerId: String? get() = engine?.playerId
    val stateJson: String get() = PromoStateJson.encode(engine?.state ?: com.gamedistrict.promo.model.PromoState.EMPTY)

    /** Returns false (and does nothing) for a blank app key or a server URL that is not absolute http(s). */
    fun start(appKey: String, serverUrl: String, options: GDPromoOptions): Boolean = TODO("S1")

    internal val lastError: String? get() = TODO("S1")
    internal val holdout: Boolean get() = TODO("S1")
    fun promoShown(): Unit = TODO("S1")
    fun promoShowFailed(reason: String): Unit = TODO("S1")
    fun closeRequested(source: String): Unit = TODO("S1")
    fun installTapped(): Unit = TODO("S1")
    fun promoDismissed(): Unit = TODO("S1")
    fun onForeground(): Unit = TODO("S1")
    fun onBackground(): Unit = TODO("S1")

    private fun startOld(appKey: String, serverUrl: String, playerId: String?, host: String, promotedGamesJson: String?): Boolean {
        if (engine != null) return true
        val url = ServerUrl.normalize(serverUrl)
        if (appKey.isBlank() || url == null) { log("start refused: bad app key or server URL"); return false }
        val config = EngineConfig(appKey.trim(), url, platform, host, ownPackage, PromotedGamesJson.parse(promotedGamesJson))
        val e = PromoEngine(config, http, store, main, installedApps, wallClock, { Random.nextDouble() }, ::log)
        e.listener = { listener?.onMessage(PromoStateJson.encode(it)) }
        e.setLevel(pendingLevel)
        engine = e
        e.start(playerId)
        return true
    }

    fun setLevel(level: Int) {
        pendingLevel = maxOf(0, level)
        engine?.setLevel(level)
    }

    fun setListener(listener: GDPromoListener?) { this.listener = listener }

    fun setRenderer(renderer: GDPromoRenderer?) { this.renderer = renderer }

    /**
     * The player tapped the icon. Shows the promo through the renderer when the icon is visible, an item
     * is chosen and no promo is already showing; returns whether it did.
     */
    fun iconTapped(): Boolean {
        val state = engine?.state ?: return false
        val r = renderer
        if (promoShowing || !state.iconVisible || state.item == null || r == null) {
            log("icon tap ignored: showing=$promoShowing visible=${state.iconVisible} renderer=${r != null}")
            return false
        }
        promoShowing = true
        r.showPromo(PromoStateJson.encode(state))
        return true
    }

    /** The host closed the promo. */
    fun promoClosed() { promoShowing = false }

    fun stop() { engine?.stop(); engine = null; promoShowing = false }

    private fun log(message: String) { if (verboseLogging) println("[GDPromo] $message") }

    companion object {
        const val VERSION = PromoEngine.VERSION
        internal const val WATCHDOG_MS = PromoEngine.WATCHDOG_MS
    }
}
