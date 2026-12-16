package com.gamedistrict.promo

import com.gamedistrict.promo.domain.InstalledApps
import com.gamedistrict.promo.model.HttpResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Slice S1: the core's public behavior through GDPromoCore with fake ports (04-test-plan.md §4). */
class GDPromoCoreTest {
    private val store = MemoryStore()
    private val queue = ManualQueue()
    private val http = FakeHttp()
    private val shop = FakeStore()
    private val rec = Recorder()
    private val files = MemoryFiles()
    private val downloader = FakeDownloader(files)
    private val probe = FakeProbe(files)
    private var wall = 1_800_000_000_000L
    private var installed = listOf<String>()

    private fun core(platform: String = "android") = GDPromoCore(platform, "com.example.self", http, store, queue,
        InstalledApps { c -> c.map { it.packageName }.filter { it in installed } }, shop, InlineWork(), files, downloader, probe, { wall })
        .also { it.setListener(rec); it.setRenderer(rec) }

    private fun opts(player: String? = PLAYER, experiment: String? = null, variant: String? = null) = GDPromoOptions().apply {
        host = "unity"; playerId = player; experimentId = experiment; this.variant = variant; promotedGamesJson = GAMES
    }

    private fun GDPromoCore.go(o: GDPromoOptions = opts(), url: String = "https://promo.example.com/") = start("app-key", url, o)

    private fun ready(level: Int = 3, body: String = answer()) = core().also { it.setLevel(level); it.go(); http.replyOk(body) }

    private fun GDPromoCore.open(): Boolean = iconTapped().also { if (it) promoShown() }

    // --- start, level, identity (FR-04, FR-05, FR-06, FR-12, FR-70, FR-72) ---

    @Test fun refusesBadConfig() {
        val c = core()
        assertFalse(c.start("app-key", "ftp://x", opts()))
        assertFalse(c.start("  ", "https://promo.example.com", opts()))
        assertEquals(0, http.requests.size)
    }

    @Test fun sameStartAgainDoesNothing() {
        val c = core(); assertTrue(c.go()); assertTrue(c.go())
        assertEquals(1, http.requests.size)
    }

    @Test fun newServerUrlRestartsAndIgnoresTheOldAnswer() {
        val c = core(); c.setLevel(9); c.go()
        c.go(url = "https://other.example.com")
        assertEquals("https://other.example.com/v1/promo", http.requests[1].first)
        http.replyOk(answer()) // late answer from the first server
        assertTrue(rec.ofType("state").none { it.contains("\"icon_visible\":true") }, rec.messages.toString())
        http.replyOk(answer())
        assertTrue(rec.lastState.contains("\"icon_visible\":true"), rec.lastState)
    }

    @Test fun levelSetBeforeStartIsUsed() {
        val c = core(); c.setLevel(5); assertEquals(5, c.level)
        c.go(); assertTrue(http.requests[0].second.contains("\"level\":5"))
    }

    @Test fun requestCarriesTodayFieldsAndTheContractAdditions() {
        installed = listOf("com.example.game1")
        core().go()
        val body = http.requests[0].second
        for (part in listOf("\"app_key\":\"app-key\"", "\"player\":\"$PLAYER\"", "\"installed\":[\"com.example.game1\"]", "\"level\":0",
            "\"platform\":\"android\"", "\"host\":\"unity\"", "\"sdk_version\":", "\"capabilities\":{\"formats\":[\"icon_fullscreen\"],\"creatives\":[\"still\"]}"))
            assertTrue(body.contains(part), "$part in $body")
    }

    @Test fun playerIdFromOptionsMustBeAUuid() {
        val c = core(); c.go(opts(player = "android-id-123"))
        assertEquals(36, c.playerId!!.length)
        assertTrue(c.playerId != "android-id-123")
    }

    @Test fun playerIdIsKeptAcrossStartsAndReportedToTheHost() {
        core().apply { go(opts(player = null)); stop() }
        val first = rec.ofType("identity").last()
        val c = core(); c.go(opts(player = null))
        assertTrue(rec.ofType("identity").last().contains(c.playerId!!), "same id reported again")
        assertEquals(first, rec.ofType("identity").last())
        c.stop()
        val unity = core(); unity.go(opts(player = PLAYER)); assertEquals(PLAYER, unity.playerId)
    }

    @Test fun legacyAssignmentIsImportedAndMirrored() {
        val c = core(); c.setLevel(9); c.go(opts(experiment = "icon_position_test", variant = "left")); http.replyOk(answer())
        assertTrue(rec.lastState.contains("\"variant\":\"left\"") && rec.lastState.contains("\"icon_position\":\"top_left\""), rec.lastState)
        assertTrue(rec.ofType("identity").last().contains("\"variant\":\"left\""), rec.ofType("identity").toString())
    }

    @Test fun coreKeysArePrefixed() {
        ready(9)
        assertTrue(store.values.isNotEmpty())
        assertTrue(store.values.keys.all { it.startsWith("gdpromo.core.") }, store.values.keys.toString())
    }

    // --- answer handling (FR-10, FR-14, FR-16, FR-30, FR-31, FR-37, FR-48, FR-60–FR-62, FR-81, FR-82, FR-84, FR-32) ---

    @Test fun statesAreEnvelopesAndShowTheIconFromTheLevel() {
        val c = ready(level = 0)
        assertTrue(c.stateJson.startsWith("{\"v\":1,\"type\":\"state\""), c.stateJson)
        assertTrue(c.stateJson.contains("\"icon_visible\":false"))
        c.setLevel(3)
        assertTrue(rec.lastState.contains("\"icon_visible\":true") && rec.lastState.contains("\"item_id\":1"), rec.lastState)
        assertEquals(listOf(300_000L), queue.pendingDelays(), "next refresh only")
    }

    @Test fun skipsInstalledGamesAndSelf() {
        installed = listOf("com.example.game1")
        ready(9, answer(items = item(1, "com.example.game1") + "," + item(3, "com.example.self") + "," + item(2, "com.example.game2")))
        assertTrue(rec.lastState.contains("\"item_id\":2"), rec.lastState)
    }

    @Test fun promoRequestTimesOutAfterFiveSecondsMeasuredByTheCore() {
        val c = core(); c.setLevel(9); c.go()
        queue.advance(5_000)
        assertEquals("timeout", c.lastError)
        http.replyOk(answer()) // too late
        assertTrue(c.stateJson.contains("\"icon_visible\":false"))
    }

    @Test fun aStalledFetchNeverBlocksTheNextOne() { // FR-16: the core gives up long before the 30 s watchdog
        val c = core(); c.setLevel(9); c.go()
        queue.advance(5_000)
        val retry = queue.pendingDelays().single()
        queue.advance(retry)
        assertEquals(2, http.requests.size, "new fetch while the first never answered")
        http.replyOk(answer()) // the stalled first request finally answers: ignored
        assertTrue(c.stateJson.contains("\"icon_visible\":false"))
        http.replyOk(answer())
        assertTrue(c.stateJson.contains("\"icon_visible\":true"))
    }

    @Test fun failureKeepsTheCachedAnswerAndBacksOff() {
        val c = ready(9)
        queue.advance(300_000)
        http.reply(HttpResult(false, 503, error = "HTTP 503"))
        assertTrue(c.stateJson.contains("\"icon_visible\":true"))
        assertEquals("http_503", c.lastError)
        val retry = queue.pendingDelays().single()
        assertTrue(retry in 48_000L..72_000L, "$retry")
    }

    @Test fun permanentFailureWaitsTheMaximum() {
        core().go(); http.reply(HttpResult(false, 404, error = "HTTP 404"))
        assertEquals(listOf(900_000L), queue.pendingDelays())
    }

    @Test fun killSwitchHidesAtOnce() {
        val c = ready(9); queue.advance(300_000); http.replyOk(answer(enabled = false))
        assertTrue(c.stateJson.contains("\"icon_visible\":false") && c.stateJson.contains("\"variant\":\"\""), c.stateJson)
    }

    @Test fun cachedAnswerIsUsedOfflineForSevenDays() {
        ready(9).stop()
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

    @Test fun cacheFromAnotherServerIsNotUsed() {
        ready(9).stop()
        val c = core(); c.setLevel(9); c.go(url = "https://other.example.com")
        assertTrue(c.stateJson.contains("\"icon_visible\":false"))
    }

    @Test fun refreshesAfterRefreshSeconds() {
        core().go(); http.replyOk(answer(refresh = 45))
        queue.advance(44_999); assertEquals(1, http.requests.size)
        queue.advance(1); assertEquals(2, http.requests.size)
    }

    @Test fun higherSchemaVersionIsNoPromo() {
        val c = ready(9, answer(extra = "\"schema_version\":2,"))
        assertTrue(c.stateJson.contains("\"icon_visible\":false"))
        assertEquals("bad_answer", c.lastError)
    }

    @Test fun holdoutShowsNothing() {
        val c = ready(9, answer(extra = "\"decision\":{\"holdout\":true},"))
        assertTrue(c.stateJson.contains("\"icon_visible\":false"), c.stateJson)
        assertTrue(c.holdout)
    }

    @Test fun serverDecisionPicksTheVariant() {
        ready(9, answer(extra = "\"decision\":{\"variant\":\"left\"},"))
        assertTrue(rec.lastState.contains("\"variant\":\"left\""), rec.lastState)
        assertTrue(rec.ofType("identity").last().contains("\"variant\":\"left\""))
    }

    @Test fun unknownServerVariantIsIgnored() {
        ready(9, answer(extra = "\"decision\":{\"variant\":\"nope\"},"))
        assertFalse(rec.lastState.contains("\"variant\":\"nope\""))
    }

    @Test fun unknownFormatsAndCreativeKindsAreSkipped() {
        ready(9, answer(items = item(1, "com.example.game1", format = "playable") + "," + item(3, "com.example.game3", kind = "video") + "," + item(2, "com.example.game2")))
        assertTrue(rec.lastState.contains("\"item_id\":2"), rec.lastState)
    }

    @Test fun rollbackFlagTellsTheHostTheNextBackend() {
        ready(9, answer(extra = "\"client\":{\"legacy_backend\":true},"))
        assertEquals(1, rec.ofType("backend").size)
        assertTrue(rec.ofType("backend").last().contains("\"next_launch\":\"csharp\""))
        queue.advance(300_000); http.replyOk(answer(extra = "\"client\":{\"legacy_backend\":true},"))
        assertEquals(1, rec.ofType("backend").size, "unchanged flag is not sent again")
        queue.advance(300_000); http.replyOk(answer())
        assertTrue(rec.ofType("backend").last().contains("\"next_launch\":\"kmp\""))
    }

    // --- icon tap and full-screen (FR-07, FR-34, FR-36, FR-39, FR-43, FR-45, FR-47–FR-53, FR-55) ---

    @Test fun iconTapShowsThePromoAndRaisesOpenedOnce() {
        val c = ready()
        assertTrue(c.iconTapped())
        val promo = rec.shown.single()
        for (part in listOf("\"item_id\":1", "\"store_id\":\"com.example.game1\"", "\"creative_url\":\"https://cdn.example.com/c1.jpg\"", "\"close_delay_ms\":3000"))
            assertTrue(promo.contains(part), "$part in $promo")
        assertTrue(rec.ofType("opened").isEmpty(), "opened only once the container is on screen")
        c.promoShown()
        assertEquals(1, rec.ofType("opened").size)
        assertTrue(c.promoShowing)
        assertFalse(c.iconTapped(), "already showing")
    }

    @Test fun iconTapIsIgnoredWithoutVisibleIconOrRenderer() {
        val c = ready(level = 0)
        assertFalse(c.iconTapped(), "level below icon_after_level")
        c.setLevel(3); c.setRenderer(null)
        assertFalse(c.iconTapped(), "no renderer")
        assertTrue(rec.shown.isEmpty())
    }

    @Test fun iconTapRechecksInstalledAndMovesToTheNextItem() {
        val c = ready()
        installed = listOf("com.example.game1")
        assertFalse(c.iconTapped())
        assertTrue(rec.shown.isEmpty())
        assertTrue(rec.lastState.contains("\"item_id\":2"), rec.lastState)
    }

    @Test fun closeIsIgnoredBeforeTheDelay() {
        val c = ready(body = answer(closeDelay = 2.0)); c.open()
        queue.advance(1_000); c.closeRequested("close")
        assertTrue(rec.dismissed.isEmpty())
        queue.advance(1_000); c.closeRequested("back")
        assertEquals(listOf("user"), rec.dismissed)
    }

    @Test fun dismissRaisesClosedOnceAndCountsTowardTheCap() {
        val c = ready(); c.open()
        queue.advance(3_000); c.closeRequested("close"); c.promoDismissed(); c.promoDismissed()
        assertEquals(1, rec.ofType("closed").size)
        assertTrue(rec.ofType("closed").single().contains("\"reason\":\"user\""))
        assertFalse(c.promoShowing)
        assertTrue(c.stateJson.contains("\"icon_visible\":false"), "cap 1 reached")
        assertFalse(c.iconTapped())
    }

    @Test fun failedPresentationKeepsTheIconAndDoesNotCount() {
        val c = ready()
        assertTrue(c.iconTapped()); c.promoShowFailed("present_blocked")
        assertTrue(rec.ofType("opened").isEmpty())
        assertFalse(c.promoShowing)
        assertTrue(c.stateJson.contains("\"icon_visible\":true"))
        assertTrue(c.iconTapped())
    }

    @Test fun installOpensTheStoreThenDismisses() {
        val c = ready(); c.open()
        c.installTapped()
        assertEquals("com.example.game1", shop.opened.single().storeId)
        assertTrue(rec.dismissed.isEmpty(), "waits for the store result (iOS sheet stays open until Done)")
        shop.finish(true)
        assertEquals(listOf("install"), rec.dismissed)
    }

    @Test fun storeFailureClosesThePromo() {
        val c = ready(); c.open(); c.installTapped(); shop.finish(false)
        assertEquals(listOf("store_failed"), rec.dismissed)
    }

    @Test fun goingToBackgroundClosesTheOpenPromo() {
        val c = ready(); c.open()
        c.onBackground()
        assertEquals(listOf("background"), rec.dismissed)
        c.promoDismissed()
        assertTrue(rec.ofType("closed").single().contains("\"reason\":\"background\""))
    }

    @Test fun backgroundCausedByTheStoreLaunchDoesNotClose() {
        val c = ready(); c.open(); c.installTapped()
        c.onBackground()
        assertTrue(rec.dismissed.isEmpty())
        c.onForeground(); shop.finish(true)
        assertEquals(listOf("install"), rec.dismissed)
    }

    @Test fun killSwitchClosesTheOpenPromo() {
        val c = ready(); c.open()
        queue.advance(300_000); http.replyOk(answer(enabled = false))
        assertEquals(listOf("kill_switch"), rec.dismissed)
    }

    @Test fun otherSettingsWaitUntilThePromoCloses() {
        val c = ready(body = answer(cap = 5)); c.open()
        queue.advance(300_000); http.replyOk(answer(iconAfter = 9, cap = 5))
        assertTrue(rec.dismissed.isEmpty())
        assertTrue(c.stateJson.contains("\"icon_visible\":true"), "unchanged while open")
        queue.advance(3_000); c.closeRequested("close"); c.promoDismissed()
        assertTrue(c.stateJson.contains("\"icon_visible\":false"), "level 3 < 9 applied after close")
    }

    @Test fun newSessionAfterThirtyMinutesInBackgroundResetsTheCapAndFetches() {
        val c = ready(); c.open(); queue.advance(3_000); c.closeRequested("close"); c.promoDismissed()
        c.onBackground(); queue.advance(29 * 60_000L)
        assertEquals(0, http.pending, "no refresh while in background")
        c.onForeground()
        if (http.pending > 0) http.replyOk(answer()) // the refresh that fell due
        assertTrue(c.stateJson.contains("\"icon_visible\":false"), "same session: cap still reached")
        c.onBackground(); queue.advance(31 * 60_000L); c.onForeground()
        assertEquals(1, http.pending, "new session fetches")
        http.replyOk(answer())
        assertTrue(c.stateJson.contains("\"icon_visible\":true"), "cap reset")
    }

    // --- robustness (FR-03) ---

    @Test fun aThrowingListenerDoesNotBreakTheCore() {
        val c = core()
        c.setListener(object : GDPromoListener { override fun onMessage(messageJson: String) = throw IllegalStateException("game bug") })
        c.setLevel(9); c.go(); http.replyOk(answer())
        assertTrue(c.stateJson.contains("\"icon_visible\":true"))
    }

    @Test fun stopCancelsEverything() {
        val c = core(); c.go(); c.stop()
        http.replyOk(answer())
        assertTrue(c.stateJson.contains("\"icon_visible\":false"))
        assertNull(Regex("\"item_id\":(\\d+)").find(c.stateJson))
        queue.advance(3_600_000); assertEquals(1, http.requests.size)
    }
}
