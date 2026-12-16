package com.gamedistrict.promo

import com.gamedistrict.promo.data.IosMainQueue
import com.gamedistrict.promo.data.IosFileStore
import com.gamedistrict.promo.data.IosWorkQueue
import com.gamedistrict.promo.data.ImageIoProbe
import com.gamedistrict.promo.data.UrlSessionDownloader
import com.gamedistrict.promo.data.SchemeInstalledApps
import com.gamedistrict.promo.data.UrlSessionHttp
import com.gamedistrict.promo.data.UserDefaultsStore
import com.gamedistrict.promo.data.currentTimeMillis
import platform.Foundation.NSBundle
import kotlin.native.ObjCName

/** iOS factory. Swift: `GDPIos.shared.create()`. Call on the main thread. */
@ObjCName("GDPIos", exact = true)
object GDPromoIos {
    fun create(): GDPromoCore {
        val main = IosMainQueue()
        val files = IosFileStore()
        return GDPromoCore("ios", NSBundle.mainBundle.bundleIdentifier ?: "", UrlSessionHttp(main), UserDefaultsStore(), main,
            SchemeInstalledApps(), { _, done -> done(false) } /* S5: iOS store sheet */,
            IosWorkQueue(main), files, UrlSessionDownloader(main, files), ImageIoProbe(files), ::currentTimeMillis)
    }
}
