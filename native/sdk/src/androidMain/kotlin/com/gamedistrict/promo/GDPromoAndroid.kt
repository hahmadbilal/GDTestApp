package com.gamedistrict.promo

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.gamedistrict.promo.data.AndroidMainQueue
import com.gamedistrict.promo.data.BitmapProbe
import com.gamedistrict.promo.data.ExecutorWorkQueue
import com.gamedistrict.promo.data.JavaFileStore
import com.gamedistrict.promo.data.PackageManagerInstalledApps
import com.gamedistrict.promo.data.SharedPrefsStore
import com.gamedistrict.promo.data.UrlConnectionDownloader
import com.gamedistrict.promo.data.UrlConnectionHttp
import com.gamedistrict.promo.data.currentTimeMillis

/**
 * Android factory for native hosts (and the MAX adapter later). Call on the main thread.
 * The core comes with the SDK's own shell attached: full-screen container, Play store launcher and
 * foreground/background tracking. Hosts only listen for messages and draw the icon.
 */
object GDPromoAndroid {
    @JvmStatic
    fun create(context: Context): GDPromoCore {
        val app = context.applicationContext
        val main = AndroidMainQueue()
        val files = JavaFileStore(java.io.File(app.filesDir, "gdpromo"))
        val core = GDPromoCore("android", app.packageName, UrlConnectionHttp(main), SharedPrefsStore(app), main,
            PackageManagerInstalledApps(app), PlayStoreLauncher(app),
            ExecutorWorkQueue(main), files, UrlConnectionDownloader(main, files), BitmapProbe(files), ::currentTimeMillis)
        core.setRenderer(PromoContainer(core))
        ActivityTracker.attach(app, core, context as? Activity)
        return core
    }
}

/**
 * Unity entry point (bridge protocol v1, design §3.5; ADR-0005), called by name from C# through
 * AndroidJavaClass. Calls arrive on the Unity thread and are posted to the Android main thread,
 * where the core lives. Messages go back as UnitySendMessage(callbackObject, "OnCoreMessage", json).
 */
object UnityBridge {
    private const val TAG = "GDPromo"
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var core: GDPromoCore? = null
    private var callbackObject = ""
    @Volatile private var lastState: String = ""
    private var level = 0 // kept when C# sets the level before start
    private var verbose = false

    /** Returns false at once for a bad options message, a blank app key or a server URL that is not http(s). */
    @JvmStatic
    fun start(activity: Activity, appKey: String, serverUrl: String, optionsJson: String?, callbackObject: String): Boolean {
        val parsed = BridgeOptions.parse(optionsJson) ?: run { Log.w(TAG, "bridge_version_mismatch: bad options"); return false }
        // Checked here, not on the main thread, so C# can fall back to its own backend at once (as on iOS).
        if (!GDPromoCore.canStart(appKey, serverUrl)) { Log.w(TAG, "start refused: check app key and server URL"); return false }
        main.post {
            this.callbackObject = callbackObject
            val c = core ?: GDPromoAndroid.create(activity).also { created ->
                created.setListener { publish(it) }
                created.setLevel(level)
                core = created
            }
            c.verboseLogging = parsed.verbose || verbose
            if (!c.start(appKey, serverUrl, parsed.options)) Log.w(TAG, "start refused: check app key and server URL")
            else publish(c.stateJson)
        }
        return true
    }

    @JvmStatic fun setLevel(level: Int) { main.post { this.level = level; core?.setLevel(level) } }

    @JvmStatic fun setVerbose(verbose: Boolean) { main.post { this.verbose = verbose; core?.verboseLogging = verbose } }

    /**
     * True when the tap was accepted (core running, icon shown in the last state). Whether the promo
     * opens comes back as an `opened` message; the tap itself runs on the main thread.
     */
    @JvmStatic fun iconTapped(): Boolean {
        val accepted = core != null && lastState.contains("\"icon_visible\":true")
        if (accepted) main.post { core?.iconTapped() }
        return accepted
    }

    /** The last `state` message; safe from any thread. */
    @JvmStatic fun stateJson(): String = lastState

    @JvmStatic fun stop() { main.post { core?.stop() } }

    @JvmStatic fun version(): String = GDPromoCore.VERSION

    private fun publish(json: String) {
        if (json.contains("\"type\":\"state\"")) lastState = json
        sendToUnity(callbackObject, "OnCoreMessage", json)
    }

    /** Reflection keeps Unity's classes.jar out of the build; it is always present in a Unity player. */
    private fun sendToUnity(obj: String, method: String, message: String) {
        if (obj.isEmpty()) return
        try {
            Class.forName("com.unity3d.player.UnityPlayer")
                .getMethod("UnitySendMessage", String::class.java, String::class.java, String::class.java)
                .invoke(null, obj, method, message)
        } catch (e: ReflectiveOperationException) {
            Log.w(TAG, "UnitySendMessage unavailable: ${e.javaClass.simpleName}")
        }
    }
}
