package com.gamedistrict.promo.domain

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Mirrors TC-JV-01, TC-JV-02 and TC-EM-07's package rule (SRS FR-26). */
class PackageNamesTest {
    @Test
    fun acceptsNormalPackageNames() {
        listOf("com.example.game2", "com.Example.Game_2", "a.b").forEach { assertTrue(PackageNames.isValid(it), it) }
    }

    @Test
    fun rejectsBadPackageNames() {
        listOf(null, "", "com", "com..x", "1com.x", "com.1x", "com.ex-ample", "com.example.", ".com.example",
            "com.exämple", "a." + "b".repeat(254)).forEach { assertFalse(PackageNames.isValid(it), it.toString()) }
    }
}
