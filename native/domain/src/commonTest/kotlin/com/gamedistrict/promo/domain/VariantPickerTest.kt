package com.gamedistrict.promo.domain

import com.gamedistrict.promo.model.Experiment
import com.gamedistrict.promo.model.IconPosition
import com.gamedistrict.promo.model.Variant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Golden values computed with a Python port of VariantAssigner.Fnv1a (UTF-8 bytes, 64-bit FNV-1a).
 * "a" matches the published FNV-1a 64 test vector 0xaf63dc4c8601ec8c.
 * Cross-check against the C# code itself is a separate spike step (criterion 8).
 */
class VariantPickerTest {
    @Test
    fun fnv1aMatchesGoldenValues() {
        val golden = mapOf(
            "" to 14695981039346656037UL,
            "a" to 12638187200555641996UL,
            "player-1:icon_position_test" to 6484537796456222990UL,
            "3f2b8c1e-6a4d-4c1e-9b7a-0d2f5e8a1c34:icon_position_test" to 8347431334495429160UL,
            "joueur-é:exp" to 14757257990048914899UL,
            "玩家:实验" to 4706800652041205976UL,
            "🙂:x" to 7814769925846024961UL,
        )
        golden.forEach { (input, expected) -> assertEquals(expected, VariantPicker.fnv1a(input), "fnv1a(\"$input\")") }
        assertEquals(VariantPicker.fnv1a(""), VariantPicker.fnv1a(null))
    }

    @Test
    fun pickMatchesGoldenAssignments() {
        val even = Experiment("icon_position_test", listOf(
            Variant("control", 50, IconPosition.TopRight), Variant("left", 50, IconPosition.TopLeft)))
        mapOf("player-1" to "left", "player-2" to "left", "player-3" to "control",
            "3f2b8c1e-6a4d-4c1e-9b7a-0d2f5e8a1c34" to "left")
            .forEach { (p, v) -> assertEquals(v, VariantPicker.pick(even, p).name, p) }

        val oneToThree = Experiment("w13", listOf(
            Variant("a", 1, IconPosition.TopRight), Variant("b", 3, IconPosition.TopLeft)))
        mapOf("p1" to "b", "p2" to "a", "p3" to "b", "p4" to "b")
            .forEach { (p, v) -> assertEquals(v, VariantPicker.pick(oneToThree, p).name, p) }
    }

    @Test
    fun splitFollowsRelativeWeightsWithinTwoPercent() {
        val cases = listOf(listOf(50, 50), listOf(30, 30), listOf(1, 3), listOf(90, 10))
        for (weights in cases) {
            val exp = Experiment("split", weights.mapIndexed { i, w -> Variant("v$i", w, IconPosition.TopRight) })
            val counts = IntArray(weights.size)
            repeat(20_000) { i -> counts[VariantPicker.pick(exp, "player-$i").name.drop(1).toInt()]++ }
            val total = weights.sum().toDouble()
            weights.forEachIndexed { i, w ->
                val share = counts[i] / 20_000.0
                assertTrue(kotlin.math.abs(share - w / total) <= 0.02, "weights $weights variant $i share $share")
            }
        }
    }
}
