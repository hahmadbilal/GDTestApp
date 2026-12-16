package com.gamedistrict.promo.data

import com.gamedistrict.promo.domain.KeyValueStore
import com.gamedistrict.promo.domain.Cancellable
import com.gamedistrict.promo.domain.MainQueue
import com.gamedistrict.promo.domain.InstalledApps
import com.gamedistrict.promo.domain.PromotedGame
import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock

class AndroidMainQueue : MainQueue {
    private val handler = Handler(Looper.getMainLooper())
    override fun post(block: () -> Unit) { handler.post(block) }
    override fun postDelayed(delayMillis: Long, block: () -> Unit): Cancellable {
        val r = Runnable(block)
        handler.postDelayed(r, delayMillis)
        return Cancellable { handler.removeCallbacks(r) }
    }
    override fun nowMillis(): Long = SystemClock.elapsedRealtime()
}

/** SharedPreferences file "gdpromo". Uses apply(): writes are async, reads see them at once. */
class SharedPrefsStore(context: Context) : KeyValueStore {
    private val prefs = context.applicationContext.getSharedPreferences("gdpromo", Context.MODE_PRIVATE)
    override fun getString(key: String): String? = prefs.getString(key, null)
    override fun setString(key: String, value: String) { prefs.edit().putString(key, value).apply() }
}

/** Needs each package in the AAR manifest's <queries> block on Android 11+. */
class PackageManagerInstalledApps(context: Context) : InstalledApps {
    private val pm = context.applicationContext.packageManager
    override fun installed(candidates: List<PromotedGame>): List<String> = candidates.mapNotNull { game ->
        try { pm.getPackageInfo(game.packageName, 0); game.packageName } catch (_: PackageManager.NameNotFoundException) { null }
    }
}

/** Reads the header only (inJustDecodeBounds): no pixels are decoded (SRS FR-63). */
class BitmapProbe(private val files: JavaFileStore) : com.gamedistrict.promo.domain.ImageProbe {
    override fun size(name: String): Pair<Int, Int>? {
        val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(files.pathOf(name), o)
        return if (o.outWidth > 0 && o.outHeight > 0) o.outWidth to o.outHeight else null
    }
}
