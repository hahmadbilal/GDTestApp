package com.gamedistrict.promo

import com.gamedistrict.promo.data.IosFileStore
import com.gamedistrict.promo.data.IosMainQueue
import com.gamedistrict.promo.data.IosWorkQueue
import com.gamedistrict.promo.data.ImageIoProbe
import com.gamedistrict.promo.data.SchemeInstalledApps
import com.gamedistrict.promo.data.UrlSessionDownloader
import com.gamedistrict.promo.data.UrlSessionHttp
import com.gamedistrict.promo.data.UserDefaultsStore
import com.gamedistrict.promo.data.currentTimeMillis
import com.gamedistrict.promo.domain.StoreLauncher
import com.gamedistrict.promo.domain.StoreLinks
import platform.Foundation.NSBundle
import platform.Foundation.NSURL
import platform.UIKit.UIApplication
import kotlin.native.ObjCName

/** Called once by the store opener when the store was shown (true) or could not be (false). */
@ObjCName("GDPStoreDone", exact = true)
interface GDPromoStoreDone {
    fun finished(opened: Boolean)
}

/**
 * Opens the store for an item (SRS FR-52). The ObjC shell shows the in-app App Store sheet for
 * [appStoreId] when it is > 0 and calls [done] after the player closes it; else, or when the sheet fails,
 * it opens [url]. Both may be missing for a bad item: then call done with false.
 */
@ObjCName("GDPStoreOpener", exact = true)
interface GDPromoStoreOpener {
    fun openStore(appStoreId: Long, url: String?, done: GDPromoStoreDone)
}

/** iOS factory. ObjC: `[[GDPIos shared] createWithOpener:opener]`. Call on the main thread. */
@ObjCName("GDPIos", exact = true)
object GDPromoIos {
    /** [opener] null: the App Store URL is opened (no in-app sheet). */
    fun create(opener: GDPromoStoreOpener?): GDPromoCore {
        val main = IosMainQueue()
        val files = IosFileStore()
        val launcher = StoreLauncher { target, done ->
            val sheet = StoreLinks.iosSheetId(target) ?: 0L
            val url = StoreLinks.iosUrl(target)
            if (sheet == 0L && url == null) return@StoreLauncher done(false)
            val o = opener ?: UrlOpener
            o.openStore(sheet, url, object : GDPromoStoreDone { override fun finished(opened: Boolean) = done(opened) })
        }
        return GDPromoCore("ios", NSBundle.mainBundle.bundleIdentifier ?: "", UrlSessionHttp(main), UserDefaultsStore(), main,
            SchemeInstalledApps(), launcher, IosWorkQueue(main), files, UrlSessionDownloader(main, files), ImageIoProbe(files),
            ::currentTimeMillis)
    }

    private object UrlOpener : GDPromoStoreOpener {
        override fun openStore(appStoreId: Long, url: String?, done: GDPromoStoreDone) {
            val nsUrl = url?.let { NSURL.URLWithString(it) } ?: return done.finished(false)
            UIApplication.sharedApplication.openURL(nsUrl, emptyMap<Any?, Any>()) { ok -> done.finished(ok) }
        }
    }
}
