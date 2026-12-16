package com.gamedistrict.promo

import com.gamedistrict.promo.domain.Cancellable
import com.gamedistrict.promo.domain.HttpClient
import com.gamedistrict.promo.domain.InstalledApps
import com.gamedistrict.promo.domain.KeyValueStore
import com.gamedistrict.promo.domain.MainQueue
import com.gamedistrict.promo.domain.VariantAssigner
import com.gamedistrict.promo.model.Experiment
import com.gamedistrict.promo.model.HttpResult
import com.gamedistrict.promo.model.IconPosition
import com.gamedistrict.promo.model.Variant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

private class MemoryStore : KeyValueStore {
    val values = HashMap<String, String>()
    override fun getString(key: String) = values[key]
    override fun setString(key: String, value: String) { values[key] = value }
}

/** Virtual time: nothing runs until [advance]. */
private class ManualQueue : MainQueue {
    var now = 0L
    private val tasks = ArrayList<Triple<Long, Int, () -> Unit>>()
    private var seq = 0
    override fun post(block: () -> Unit) { postDelayed(0, block) }
    override fun postDelayed(delayMillis: Long, block: () -> Unit): Cancellable {
        val t = Triple(now + delayMillis, seq++, block); tasks += t
        return Cancellable { tasks.remove(t) }
    }
    override fun nowMillis() = now
    fun advance(ms: Long) {
        val end = now + ms
        while (true) {
            val next = tasks.filter { it.first <= end }.minWithOrNull(compareBy({ it.first }, { it.second })) ?: break
            tasks.remove(next); now = next.first; next.third()
        }
        now = end
    }
    fun pendingDelays() = tasks.map { it.first - now }.sorted()
}

private class FakeHttp : HttpClient {
    val requests = ArrayList<Pair<String, String>>()
    private val waiting = ArrayList<(HttpResult) -> Unit>()
    override fun postJson(url: String, json: String, timeoutSeconds: Int, maxBodyBytes: Int, done: (HttpResult) -> Unit) {
        requests += url to json; waiting += done
    }
    fun reply(result: HttpResult) = waiting.removeAt(0)(result)
    fun replyOk(body: String) = reply(HttpResult(true, 200, body))
    val pending get() = waiting.size
}

private fun item(id: Int, pkg: String) =
    """{"id":$id,"store_id":"$pkg","icon_url":"https://cdn.example.com/i$id.png","creatives":[{"url":"https://cdn.example.com/c$id.jpg","kind":"still"}]}"""

private fun answer(enabled: Boolean = true, iconAfter: Int = 3, refresh: Int = 300, items: String = item(1, "com.example.game1") + "," + item(2, "com.example.game2")) =
    """{"show":true,"refresh_seconds":$refresh,"retry_seconds":60,"config":{"enabled":$enabled,"icon_after_level":$iconAfter,
       "experiment":{"id":"icon_position_test","variants":[{"name":"control","weight":50,"icon_position":"top_right"},{"name":"left","weight":50,"icon_position":"top_left"}]}},
       "items":[$items]}"""

class PromoEngineTest {
    private val store = MemoryStore()
    private val queue = ManualQueue()
    private val http = FakeHttp()
    private var wall = 1_800_000_000_000L
    private var installed = listOf<String>()
    private val states = ArrayList<String>()
    private val games = """[{"package":"com.example.game1","ios_scheme":"gdgame1"},{"package":"com.example.game2","ios_scheme":"gdgame2"}]"""

    private fun core() = GDPromoCore("android", "com.example.self", http, store, queue,
        InstalledApps { c -> c.map { it.packageName }.filter { it in installed } }, { wall })
        .also { it.setListener(object : GDPromoListener { override fun onStateChanged(stateJson: String) { states += stateJson } }) }

    private fun GDPromoCore.go(player: String? = "player-1") = start("app-key", "https://promo.example.com/", player, "unity", games)

    @Test fun refusesBadConfig() {
        val c = core()
        assertFalse(c.start("app-key", "ftp://x", null, "unity", games))
        assertFalse(c.start("  ", "https://promo.example.com", null, "unity", games))
        assertEquals(0, http.requests.size)
    }

    @Test fun fetchesAndShowsIconFromTheLevel() {
        val c = core(); c.go()
        assertEquals("https://promo.example.com/v1/promo", http.requests[0].first)
        val body = http.requests[0].second
        assertTrue(body.contains("\"player\":\"player-1\"") && body.contains("\"host\":\"unity\"") && body.contains("\"platform\":\"android\""), body)
        http.replyOk(answer())
        assertTrue(c.stateJson.contains("\"icon_visible\":false"), "level 0 < icon_after_level 3")
        c.setLevel(3)
        assertTrue(c.stateJson.contains("\"icon_visible\":true"))
        assertTrue(c.stateJson.contains("\"store_id\":\"com.example.game1\""))
        assertTrue(states.last().contains("\"icon_visible\":true"))
        assertEquals(listOf(300_000L, ), queue.pendingDelays(), "next refresh only")
    }

    @Test fun levelSetBeforeStartIsUsed() {
        val c = core(); c.setLevel(5); assertEquals(5, c.level)
        c.go(); assertTrue(http.requests[0].second.contains("\"level\":5"))
        http.replyOk(answer()); assertTrue(c.stateJson.contains("\"icon_visible\":true"))
    }

    @Test fun skipsInstalledGamesAndSelf() {
        installed = listOf("com.example.game1")
        val c = core(); c.setLevel(9); c.go()
        assertTrue(http.requests[0].second.contains("\"installed\":[\"com.example.game1\"]"))
        http.replyOk(answer(items = item(1, "com.example.game1") + "," + item(3, "com.example.self") + "," + item(2, "com.example.game2")))
        assertTrue(c.stateJson.contains("\"store_id\":\"com.example.game2\""), c.stateJson)
    }

    @Test fun failureKeepsTheCachedAnswerAndBacksOff() {
        val c = core(); c.setLevel(9); c.go()
        http.replyOk(answer())
        queue.advance(300_000)
        http.reply(HttpResult(false, 503, error = "HTTP 503"))
        assertTrue(c.stateJson.contains("\"icon_visible\":true") && c.stateJson.contains("\"last_error\":\"http_503\""), c.stateJson)
        val retry = queue.pendingDelays().single()
        assertTrue(retry in 48_000L..72_000L, "$retry")
    }

    @Test fun permanentFailureWaitsTheMaximum() {
        val c = core(); c.go()
        http.reply(HttpResult(false, 404, error = "HTTP 404"))
        assertEquals(listOf(900_000L), queue.pendingDelays())
    }

    @Test fun killSwitchHidesAtOnce() {
        val c = core(); c.setLevel(9); c.go(); http.replyOk(answer())
        queue.advance(300_000); http.replyOk(answer(enabled = false))
        assertTrue(c.stateJson.contains("\"icon_visible\":false") && c.stateJson.contains("\"variant\":\"\""), c.stateJson)
    }

    @Test fun cachedAnswerIsUsedOfflineForSevenDays() {
        core().apply { go(); http.replyOk(answer()); stop() }
        wall += 6L * 24 * 3600 * 1000
        val c = core(); c.setLevel(9); c.go()
        assertTrue(c.stateJson.contains("\"icon_visible\":true"), "shown from cache before the network answers")
        http.reply(HttpResult(false, 0, error = "offline"))
        assertTrue(c.stateJson.contains("\"icon_visible\":true"))
        c.stop()
        wall += 2L * 24 * 3600 * 1000
        val old = core(); old.setLevel(9); old.go()
        assertTrue(old.stateJson.contains("\"icon_visible\":false"), "older than 7 days is not used")
    }

    @Test fun watchdogRetriesAndIgnoresTheLateAnswer() {
        val c = core(); c.setLevel(9); c.go()
        queue.advance(30_000)
        assertTrue(c.stateJson.contains("\"last_error\":\"no_request\""), c.stateJson)
        http.replyOk(answer()) // late answer of the first request
        assertTrue(c.stateJson.contains("\"icon_visible\":false"))
        queue.advance(75_000) // retry lands at 78–102 s; its own watchdog would fire at 108 s or later
        assertEquals(2, http.requests.size)
        http.replyOk(answer())
        assertTrue(c.stateJson.contains("\"icon_visible\":true"))
    }

    @Test fun refreshesAfterRefreshSeconds() {
        core().go(); http.replyOk(answer(refresh = 45))
        queue.advance(44_999); assertEquals(1, http.requests.size)
        queue.advance(1); assertEquals(2, http.requests.size)
    }

    @Test fun playerIdIsKeptAcrossStarts() { // SRS FR-72
        core().apply { go(player = null); stop() }
        val generated = store.values[PromoEngine.PLAYER_KEY]!!
        assertEquals(36, generated.length)
        val c = core(); c.go(player = null); assertEquals(generated, c.playerId)
        c.stop()
        val unity = core(); unity.go(player = "from-unity"); assertEquals("from-unity", unity.playerId)
        assertEquals("from-unity", store.values[PromoEngine.PLAYER_KEY])
    }

    @Test fun stopCancelsEverything() {
        val c = core(); c.go(); c.stop()
        http.replyOk(answer())
        assertEquals("""{"v":1,"icon_visible":false,"icon_position":"top_right","experiment_id":"","variant":"","close_delay_ms":3000,"last_error":null}""", c.stateJson)
        queue.advance(3_600_000); assertEquals(1, http.requests.size)
    }

    @Test fun storedVariantWinsAndRemovedVariantPlacesAgain() {
        val exp = Experiment("exp", listOf(Variant("control", 1, IconPosition.TopRight), Variant("left", 1, IconPosition.TopLeft)))
        store.values[VariantAssigner.EXPERIMENT_KEY] = "exp"; store.values[VariantAssigner.VARIANT_KEY] = "left"
        assertEquals("left", VariantAssigner(store).resolve(exp, "player-3").variantName)
        val onlyControl = Experiment("exp", listOf(Variant("control", 1, IconPosition.TopRight)))
        assertEquals("control", VariantAssigner(store).resolve(onlyControl, "player-1").variantName)
        assertEquals("control", store.values[VariantAssigner.VARIANT_KEY])
        assertNotEquals("left", store.values[VariantAssigner.VARIANT_KEY])
    }

    private class RecordingRenderer : GDPromoRenderer {
        val shown = ArrayList<String>()
        override fun showPromo(stateJson: String) { shown += stateJson }
    }

    @Test fun iconTapShowsPromoOnceUntilClosed() {
        val r = RecordingRenderer()
        val c = core(); c.setRenderer(r); c.setLevel(3); c.go(); http.replyOk(answer())
        assertTrue(c.iconTapped())
        assertTrue(c.promoShowing)
        assertTrue(r.shown.single().contains("\"store_id\":\"com.example.game1\""))
        assertFalse(c.iconTapped(), "already showing")
        c.promoClosed()
        assertFalse(c.promoShowing)
        assertTrue(c.iconTapped())
        assertEquals(2, r.shown.size)
    }

    @Test fun iconTapIgnoredWithoutVisibleIconOrRenderer() {
        val r = RecordingRenderer()
        val c = core(); c.go(); http.replyOk(answer())
        assertFalse(c.iconTapped(), "no renderer")
        c.setRenderer(r)
        assertFalse(c.iconTapped(), "level 0 < icon_after_level 3")
        c.setLevel(3)
        assertTrue(c.iconTapped())
        c.stop()
        assertFalse(c.promoShowing)
        assertFalse(c.iconTapped(), "stopped")
        assertEquals(1, r.shown.size)
    }
}
