package com.gamedistrict.promo.domain

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Slice S4/S5: store link order (SRS FR-51–FR-53, FR-83; TC-JV-03, TC-JV-05). */
class StoreLinksTest {
    private fun t(id: String = "com.example.game2", url: String? = null, appId: Long = 0) = StoreTarget(id, url, appId)

    @Test fun playAppFirstThenTheItemsPlayPage() {
        val url = "https://play.google.com/store/apps/details?id=com.example.game2&referrer=utm_source%3Dgd"
        assertEquals(listOf("market://details?id=com.example.game2", url), StoreLinks.android(t(url = url)))
    }

    @Test fun standardPlayPageWhenTheItemHasNone() {
        assertEquals(listOf("market://details?id=com.example.game2", "https://play.google.com/store/apps/details?id=com.example.game2"),
            StoreLinks.android(t()))
    }

    @Test fun nonPlayStoreUrlIsNotOpened() {
        assertEquals("https://play.google.com/store/apps/details?id=com.example.game2",
            StoreLinks.android(t(url = "https://evil.example.com/x")).last())
        assertEquals(2, StoreLinks.android(t(url = "http://play.google.com/store/apps/details?id=a.b")).size)
    }

    @Test fun invalidPackageOpensNothing() {
        assertTrue(StoreLinks.android(t(id = "not a package")).isEmpty())
        assertTrue(StoreLinks.android(t(id = "a.b&x=1")).isEmpty())
    }

    @Test fun iosSheetNeedsAnAppId() {
        assertEquals(1000000412L, StoreLinks.iosSheetId(t(appId = 1000000412)))
        assertNull(StoreLinks.iosSheetId(t(appId = 0)))
    }

    @Test fun iosUrlFromIdThenFromTheItem() {
        assertEquals("https://apps.apple.com/app/id1000000412", StoreLinks.iosUrl(t(appId = 1000000412)))
        assertEquals("https://apps.apple.com/us/app/bubble/id9", StoreLinks.iosUrl(t(url = "https://apps.apple.com/us/app/bubble/id9")))
        assertNull(StoreLinks.iosUrl(t(url = "https://play.google.com/store/apps/details?id=a.b")))
        assertNull(StoreLinks.iosUrl(t()))
    }
}
