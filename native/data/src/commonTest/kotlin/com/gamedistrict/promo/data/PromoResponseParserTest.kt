package com.gamedistrict.promo.data

import com.gamedistrict.promo.domain.Sanitizer
import com.gamedistrict.promo.model.IconPosition
import com.gamedistrict.promo.model.PromoSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.test.fail

/** One-to-one port of ResponseParserTests.cs and the parser cases of EdgeCaseTests.cs (TC-EM-01–TC-EM-12). */
class PromoResponseParserTest {
    private val sample = """{
  "show": true, "refresh_seconds": 300, "retry_seconds": 60,
  "config": { "enabled": true, "icon_after_level": 3, "close_delay_seconds": 3, "max_fullscreen_per_session": 2,
    "experiment": { "id": "icon_position_test", "variants": [
      { "name": "control", "weight": 50, "icon_position": "top_right" },
      { "name": "left", "weight": 50, "icon_position": "top_left" } ] } },
  "items": [ { "id": 412, "name": "Bubble Pop", "store_id": "com.example.game2",
    "store_url": "https://play.google.com/store/apps/details?id=com.example.game2",
    "icon_url": "https://cdn.example.com/icon.png",
    "creatives": [ { "url": "https://cdn.example.com/promo.jpg", "kind": "still" } ] } ]
}"""

    private fun ok(body: String): PromoSettings = when (val r = PromoResponseParser.parse(body)) {
        is ParseResult.Ok -> r.settings
        is ParseResult.Rejected -> fail("rejected: ${r.error}")
    }

    private fun item(id: Int) = """{"id": $id, "store_id": "com.example.game$id", "icon_url": "https://cdn.example.com/i$id.png", "creatives": [{"url": "https://cdn.example.com/c$id.jpg", "kind": "still"}]}"""

    @Test fun parsesTheBriefSample() { // TC-EM-01
        val s = ok(sample)
        assertTrue(s.wantsPromo)
        assertEquals(300, s.refreshSeconds); assertEquals(60, s.retrySeconds)
        assertEquals(3, s.iconAfterLevel); assertEquals(3f, s.closeDelaySeconds); assertEquals(2, s.maxFullscreenPerSession)
        assertEquals("icon_position_test", s.experiment!!.id)
        assertEquals(IconPosition.TopLeft, s.experiment!!.variants[1].iconPosition)
        assertEquals(412L, s.items[0].id)
        assertEquals("https://cdn.example.com/promo.jpg", s.items[0].creativeUrl)
    }

    @Test fun appStoreIdIsOptional() = assertEquals(0L, ok(sample).items[0].appStoreId) // TC-EM-12

    @Test fun readsAppStoreId() { // TC-EM-12
        mapOf("1234567890" to 1234567890L, "0" to 0L, "-5" to 0L).forEach { (value, expected) ->
            val json = sample.replace("\"store_id\": \"com.example.game2\",", "\"store_id\": \"com.example.game2\", \"app_store_id\": $value,")
            assertEquals(expected, ok(json).items[0].appStoreId, value)
        }
    }

    @Test fun ignoresUnknownFields() { // TC-EM-02
        val json = sample.replace("\"show\": true,", "\"show\": true, \"new_field\": {\"a\": [1,2]}, \"other\": \"x\",")
        assertTrue(ok(json).wantsPromo)
    }

    @Test fun rejectsBrokenBodies() { // TC-EM-03
        listOf("", "not json", "<html>502 Bad Gateway</html>", "{\"show\": true, \"items\": [", "[1,2,3]").forEach {
            assertIs<ParseResult.Rejected>(PromoResponseParser.parse(it), it)
        }
        assertIs<ParseResult.Rejected>(PromoResponseParser.parse(null))
    }

    @Test fun showTrueButDisabledMeansOff() = assertFalse(ok(sample.replace("\"enabled\": true", "\"enabled\": false")).wantsPromo) // TC-EM-04

    @Test fun missingValuesFallBackToDefaults() { // TC-EM-05
        val s = ok("{\"show\": true}")
        assertTrue(s.enabled)
        assertEquals(Sanitizer.DEFAULT_REFRESH_SECONDS, s.refreshSeconds)
        assertEquals(Sanitizer.DEFAULT_RETRY_SECONDS, s.retrySeconds)
        assertEquals(Sanitizer.DEFAULT_CLOSE_DELAY_SECONDS, s.closeDelaySeconds)
        assertEquals(Sanitizer.DEFAULT_MAX_FULLSCREEN_PER_SESSION, s.maxFullscreenPerSession)
        assertNull(s.experiment)
        assertFalse(s.wantsPromo)
    }

    @Test fun clampsOutOfRangeValues() { // TC-EM-06
        val s = ok("{\"show\": true, \"refresh_seconds\": 1, \"retry_seconds\": 999999, \"config\": {\"close_delay_seconds\": 500, \"icon_after_level\": -4}}")
        assertEquals(30, s.refreshSeconds); assertEquals(3600, s.retrySeconds)
        assertEquals(30f, s.closeDelaySeconds); assertEquals(0, s.iconAfterLevel)
    }

    @Test fun dropsItemsThatCannotBeShown() { // TC-EM-07
        val s = ok("""{"show": true, "items": [
  { "id": 1, "store_id": "bad id", "icon_url": "https://x/i.png", "creatives": [ { "url": "https://x/p.jpg" } ] },
  { "id": 2, "store_id": "com.example.game3", "icon_url": "ftp://x/i.png", "creatives": [ { "url": "https://x/p.jpg" } ] },
  { "id": 3, "store_id": "com.example.game3", "icon_url": "https://x/i.png", "creatives": [ { "url": "https://x/v.mp4", "kind": "video" } ] },
  { "id": 4, "store_id": "com.example.game4", "icon_url": "https://x/i.png", "store_url": "http://evil/x",
    "creatives": [ { "url": "https://x/v.mp4", "kind": "video" }, { "url": "https://x/p.jpg", "kind": "still" } ] }
]}""")
        assertEquals(1, s.items.size)
        assertEquals(4L, s.items[0].id)
        assertEquals("https://x/p.jpg", s.items[0].creativeUrl)
        assertNull(s.items[0].storeUrl)
    }

    @Test fun keepsAtMostTwentyItems() { // TC-EM-08
        val json = "{\"show\": true, \"config\": {\"enabled\": true}, \"items\": [" + (1..25).joinToString(",") { item(it) } + "]}"
        val s = ok(json)
        assertEquals(Sanitizer.MAX_ITEMS, s.items.size)
        assertEquals(1L, s.items[0].id); assertEquals(20L, s.items[19].id)
    }

    @Test fun experimentWithoutUsableVariantsIsNoExperiment() = // TC-EM-09
        assertNull(ok("{\"show\": true, \"config\": {\"experiment\": {\"id\": \"x\", \"variants\": [{\"name\": \"a\", \"weight\": 0}, {\"name\": \"\", \"weight\": 5}, {\"name\": \"b\", \"weight\": -3}]}}}").experiment)

    @Test fun duplicateVariantNamesKeepTheFirst() { // TC-EM-10
        val s = ok("{\"show\": true, \"config\": {\"enabled\": true, \"experiment\": {\"id\": \"x\", \"variants\": [" +
            "{\"name\": \"control\", \"weight\": 50, \"icon_position\": \"top_right\"}," +
            "{\"name\": \"control\", \"weight\": 50, \"icon_position\": \"top_left\"}]}}, \"items\": [" + item(1) + "]}")
        assertEquals(1, s.experiment!!.variants.size)
        assertEquals(IconPosition.TopRight, s.experiment!!.variants[0].iconPosition)
    }

    @Test fun unknownIconPositionFallsBackToTopRight() { // TC-EM-11
        assertEquals(IconPosition.TopRight, Sanitizer.parsePosition("middle"))
        assertEquals(IconPosition.TopRight, Sanitizer.parsePosition(null))
        assertEquals(IconPosition.BottomLeft, Sanitizer.parsePosition(" BOTTOM_LEFT "))
    }
}
