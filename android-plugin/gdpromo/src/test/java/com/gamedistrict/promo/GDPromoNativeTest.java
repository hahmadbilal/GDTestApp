package com.gamedistrict.promo;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

public class GDPromoNativeTest {

    @Test
    public void acceptsNormalPackageNames() {
        assertTrue(GDPromoNative.isValidPackageName("com.example.game2"));
        assertTrue(GDPromoNative.isValidPackageName("com.Example_1.game"));
    }

    @Test
    public void rejectsBadPackageNames() {
        assertFalse(GDPromoNative.isValidPackageName(null));
        assertFalse(GDPromoNative.isValidPackageName(""));
        assertFalse(GDPromoNative.isValidPackageName("game"));
        assertFalse(GDPromoNative.isValidPackageName("com..game"));
        assertFalse(GDPromoNative.isValidPackageName("com.1game"));
        assertFalse(GDPromoNative.isValidPackageName("com.game&x=1"));
        assertFalse(GDPromoNative.isValidPackageName("com.game/../x"));
    }

    @Test
    public void webUrlOnlyTrustsPlayStoreHttps() {
        assertEquals("https://play.google.com/store/apps/details?id=com.example.game2",
                GDPromoNative.webStoreUrl("com.example.game2", "https://play.google.com/store/apps/details?id=com.example.game2"));
        assertEquals("https://play.google.com/store/apps/details?id=com.example.game2",
                GDPromoNative.webStoreUrl("com.example.game2", "http://evil.example/x"));
        assertEquals("https://play.google.com/store/apps/details?id=com.example.game2",
                GDPromoNative.webStoreUrl("com.example.game2", null));
    }

    @Test
    public void installedCheckWithoutContextIsEmpty() {
        assertEquals(0, GDPromoNative.getInstalledPackages(null, new String[] {"com.example.game1"}).length);
        assertEquals(0, GDPromoNative.getInstalledPackages(null, null).length);
    }

    @Test
    public void openStoreWithoutActivityFails() {
        assertFalse(GDPromoNative.openStore(null, "com.example.game2", null));
        assertFalse(GDPromoNative.openStore(null, "not a package", null));
    }
}
