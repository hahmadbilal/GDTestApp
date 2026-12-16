package com.gamedistrict.promo.domain

import com.gamedistrict.promo.model.HttpResult
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Ports of ErrorReasonTests.cs, the URL and permanent-failure cases of EdgeCaseTests.cs and BackoffGrowsAndIsCapped. */
class NetRulesTest {
    @Test fun rejectsBadServerUrls() {
        listOf(null, "", "   ", "ftp://example.com", "not a url", "example.com:8080").forEach { assertNull(ServerUrl.normalize(it), "$it") }
    }

    @Test fun normalizesServerUrls() {
        assertEquals("http://127.0.0.1:8080", ServerUrl.normalize("http://127.0.0.1:8080"))
        assertEquals("http://127.0.0.1:8080", ServerUrl.normalize("http://127.0.0.1:8080/"))
        assertEquals("https://promo.example.com", ServerUrl.normalize("  https://promo.example.com//  "))
    }

    @Test fun onlyClientErrorsArePermanent() {
        mapOf(400 to true, 404 to true, 422 to true, 0 to false, 408 to false, 429 to false, 500 to false, 503 to false)
            .forEach { (status, permanent) -> assertEquals(permanent, HttpResult(false, status).isPermanentFailure, "$status") }
    }

    @Test fun errorReasons() {
        assertNull(ErrorReasons.forFetch(HttpResult(true, 200, "{}")))
        assertEquals(ErrorReasons.NO_REQUEST, ErrorReasons.forFetch(null))
        listOf(500, 503, 404, 302).forEach { assertEquals("http_$it", ErrorReasons.forFetch(HttpResult(false, it, error = "HTTP/1.1 $it"))) }
        listOf("Request timeout", "Connection timed out").forEach { assertEquals(ErrorReasons.TIMEOUT, ErrorReasons.forFetch(HttpResult(false, 0, error = it))) }
        listOf("Cannot connect to destination host", "Cannot resolve destination host", null)
            .forEach { assertEquals(ErrorReasons.OFFLINE, ErrorReasons.forFetch(HttpResult(false, 0, error = it))) }
        assertEquals(ErrorReasons.BAD_ANSWER, ErrorReasons.forFetch(HttpResult(false, 200, error = "response too large")))
    }

    @Test fun backoffGrowsAndIsCapped() {
        val random = Random(1)
        val r = { random.nextDouble() }
        assertTrue(Backoff.delaySeconds(60.0, 1, 900.0, r) in 48.0..72.0)
        assertTrue(Backoff.delaySeconds(60.0, 2, 900.0, r) in 96.0..144.0)
        assertTrue(Backoff.delaySeconds(60.0, 3, 900.0, r) in 192.0..288.0)
        assertTrue(Backoff.delaySeconds(60.0, 50, 900.0, r) in 720.0..1080.0)
        assertEquals(1.0, Backoff.delaySeconds(0.1, 1, 900.0) { 0.0 })
    }
}
