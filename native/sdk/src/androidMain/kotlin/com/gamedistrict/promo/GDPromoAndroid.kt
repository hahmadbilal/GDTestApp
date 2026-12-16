package com.gamedistrict.promo

import android.app.Activity
import android.content.Context
import android.util.Log
import com.gamedistrict.promo.data.AndroidMainQueue
import com.gamedistrict.promo.data.BitmapProbe
import com.gamedistrict.promo.data.ExecutorWorkQueue
import com.gamedistrict.promo.data.JavaFileStore
import com.gamedistrict.promo.data.UrlConnectionDownloader
import com.gamedistrict.promo.data.PackageManagerInstalledApps
import com.gamedistrict.promo.data.SharedPrefsStore
import com.gamedistrict.promo.data.UrlConnectionHttp
import com.gamedistrict.promo.data.currentTimeMillis

/** Android factory for native hosts (and the MAX adapter later). Call on the main thread. */
object GDPromoAndroid {
    @JvmStatic
    fun create(context: Context): GDPromoCore {
        val main = AndroidMainQueue()
        val files = JavaFileStore(java.io.File(context.applicationContext.filesDir, "gdpromo"))
        return GDPromoCore("android", context.packageName, UrlConnectionHttp(main), SharedPrefsStore(context), main,
            PackageManagerInstalledApps(context), { _, done -> done(false) } /* S4: Android store launcher */,
            ExecutorWorkQueue(main), files, UrlConnectionDownloader(main, files), BitmapProbe(files), ::currentTimeMillis)
    }
}

/**
 * Unity entry point, called by name from C# (AndroidJavaClass). Unity calls arrive on the Unity
 * thread, so each call is posted to the Android main thread where the core lives; state comes back
 * through UnitySendMessage(callbackObject, "OnCoreState", json). [stateJson] is safe from any thread.
 */
object UnityBridge {
    private val main = AndroidMainQueue()
    private var core: GDPromoCore? = null
    private var callbackObject = ""

    @Volatile @JvmStatic var stateJson: String = ""
        private set

    @JvmStatic
    fun start(activity: Activity, appKey: String, serverUrl: String, playerId: String?, gamesJson: String?, callbackObject: String, verbose: Boolean) {
        val context = activity.applicationContext
        main.post {
            if (core != null) return@post
            this.callbackObject = callbackObject
            val c = GDPromoAndroid.create(context).apply { verboseLogging = verbose }
            c.setListener { publish(it) }
            core = c
            val o = GDPromoOptions().apply { host = "unity"; this.playerId = playerId; promotedGamesJson = gamesJson }
            if (!c.start(appKey, serverUrl, o)) { core = null; Log.w("GDPromo", "start refused") }
            else publish(c.stateJson)
        }
    }

    @JvmStatic fun setLevel(level: Int) = main.post { core?.setLevel(level) }

    @JvmStatic fun stop() = main.post { core?.stop(); core = null }

    @JvmStatic fun version(): String = GDPromoCore.VERSION

    private fun publish(json: String) {
        stateJson = json
        sendToUnity(callbackObject, "OnCoreState", json)
    }

    /** Reflection keeps Unity's classes.jar out of the build; it is always present in a Unity player. */
    private fun sendToUnity(obj: String, method: String, message: String) {
        if (obj.isEmpty()) return
        try {
            Class.forName("com.unity3d.player.UnityPlayer")
                .getMethod("UnitySendMessage", String::class.java, String::class.java, String::class.java)
                .invoke(null, obj, method, message)
        } catch (e: ReflectiveOperationException) {
            Log.w("GDPromo", "UnitySendMessage unavailable: ${e.javaClass.simpleName}")
        }
    }
}
