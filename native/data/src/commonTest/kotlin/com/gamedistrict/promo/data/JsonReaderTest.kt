package com.gamedistrict.promo.data

import com.gamedistrict.promo.domain.Sanitizer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Cases the C# suite did not need because JsonUtility handled them. Behavior for wrong JSON types
 * (treated as missing) is this port's rule; it is not pinned by a C# test (spike follow-up).
 */
class JsonReaderTest {
    private fun obj(text: String) = JsonReader.parse(text) as JsonValue.Obj

    @Test fun readsAllValueKinds() {
        val o = obj("""{"s":"a\"b\\c\/\u00e9\ud83d\ude42\n","n":-12.5e2,"t":true,"f":false,"z":null,"a":[1,{"x":[]}],"o":{}}""")
        assertEquals("a\"b\\c/é🙂\n", o.str("s"))
        assertEquals(-1250.0, o.double("n", 0.0))
        assertTrue(o.bool("t", false)); assertFalse(o.bool("f", true))
        assertIs<JsonValue.Null>(o.fields["z"])
        assertEquals(2, o.arr("a")!!.size)
    }

    @Test fun rejectsMalformedJson() {
        listOf("{", "{\"a\":}", "{\"a\":1,}", "{a:1}", "{\"a\":01}", "{\"a\":1.}", "{\"a\":\"x}", "{\"a\":tru}",
            "{\"a\":1} extra", "{\"a\":\"\u0001\"}", "{\"a\":\"\\x\"}", "{\"a\":NaN}").forEach {
            assertFailsWith<JsonException>(it) { JsonReader.parse(it) }
        }
    }

    @Test fun rejectsDeepNesting() {
        assertFailsWith<JsonException> { JsonReader.parse("[".repeat(100) + "]".repeat(100)) }
        JsonReader.parse("[".repeat(60) + "]".repeat(60))
    }

    @Test fun wrongTypesFallBackToDefaults() {
        val r = PromoResponseParser.parse("""{"show":"yes","refresh_seconds":"60","config":{"enabled":"false","close_delay_seconds":"5"},"items":{}}""")
        val s = (r as ParseResult.Ok).settings
        assertFalse(s.show)
        assertEquals(Sanitizer.DEFAULT_REFRESH_SECONDS, s.refreshSeconds)
        assertTrue(s.enabled)
        assertEquals(Sanitizer.DEFAULT_CLOSE_DELAY_SECONDS, s.closeDelaySeconds)
        assertTrue(s.items.isEmpty())
    }

    @Test fun numbersAreTruncatedOrSaturatedThenClamped() {
        val s = (PromoResponseParser.parse("""{"refresh_seconds":60.9,"retry_seconds":1e30,"config":{"max_fullscreen_per_session":99999999999}}""") as ParseResult.Ok).settings
        assertEquals(60, s.refreshSeconds)
        assertEquals(3600, s.retrySeconds)
        assertEquals(100, s.maxFullscreenPerSession)
    }

    @Test fun rejectsOversizedBodies() { // SRS FR-15
        val big = "{\"pad\":\"" + "x".repeat(PromoResponseParser.MAX_BODY_BYTES) + "\"}"
        assertIs<ParseResult.Rejected>(PromoResponseParser.parse(big))
    }

    @Test fun acceptsLeadingWhitespace() { assertIs<ParseResult.Ok>(PromoResponseParser.parse("  \n {\"show\":true}")) }

    @Test fun httpUrlRule() {
        listOf("https://x/i.png", "http://cdn.example.com:8080/a?b=c", "HTTPS://X.COM").forEach { assertTrue(Sanitizer.isHttpUrl(it), it) }
        listOf(null, "", "https://", "ftp://x/i.png", "https:///path", "https://exa mple.com/i.png", "//x/i.png", "https://x/" + "a".repeat(2050))
            .forEach { assertFalse(Sanitizer.isHttpUrl(it), it.toString()) }
    }
}
