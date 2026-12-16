package com.gamedistrict.promo

import com.gamedistrict.promo.data.IosMainQueue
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
        return GDPromoCore("ios", NSBundle.mainBundle.bundleIdentifier ?: "", UrlSessionHttp(main), UserDefaultsStore(), main,
            SchemeInstalledApps(), { _, done -> done(false) } /* S5: iOS store sheet */, ::currentTimeMillis)
    }
}
