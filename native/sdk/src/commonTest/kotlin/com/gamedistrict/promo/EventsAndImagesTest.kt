package com.gamedistrict.promo

import com.gamedistrict.promo.data.EventLog
import com.gamedistrict.promo.data.ImageStore
import com.gamedistrict.promo.domain.InstalledApps
import com.gamedistrict.promo.model.PromoEvent
import com.gamedistrict.promo.model.HttpResult
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Slices S2 (events) and S3 (images): 04-test-plan.md §4. */
class EventsAndImagesTest {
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

    private fun core() = GDPromoCore("android", "com.example.self", http, store, queue,
        InstalledApps { c -> c.map { it.packageName }.filter { it in installed } }, shop, InlineWork(), files, downloader, probe, { wall })
        .also { it.setListener(rec); it.setRenderer(rec) }

    private fun opts(legacy: String? = null) = GDPromoOptions().apply {
        host = "unity"; playerId = PLAYER; promotedGamesJson = GAMES; legacyEventsPath = legacy
    }

    private fun ready(level: Int = 3, body: String = answer(), o: GDPromoOptions = opts()) =
        core().also { it.setLevel(level); it.start("app-key", "https://promo.example.com", o); http.replyOk(body) }

    private fun GDPromoCore.open() { assertTrue(iconTapped()); promoShown() }
    private fun GDPromoCore.close() { queue.advance(3_000); closeRequested("close"); promoDismissed() }
    private fun id(json: String) = Regex("\"event_id\":\"([^\"]+)\"").find(json)!!.groupValues[1]

    // --- S2 events (FR-50, FR-65–FR-69a, FR-71, FR-82, FR-48) ---

    @Test fun eventsCarryEveryContractField() {
        ready()
        val seen = http.eventsOfType("seen").single()
        for (part in listOf("\"app_key\":\"app-key\"", "\"player\":\"$PLAYER\"", "\"placement\":\"icon\"", "\"target_id\":1",
            "\"experiment_id\":\"icon_position_test\"", "\"variant\":", "\"ts\":${wall / 1000}", "\"sdk_version\":\"${GDPromoCore.VERSION}\"",
            "\"platform\":\"android\"", "\"backend\":\"kmp\""))
            assertTrue(seen.contains(part), "$part in $seen")
        assertEquals(36, id(seen).length)
    }

    @Test fun iconSeenOncePerAppearance() {
        val c = ready(body = answer(cap = 2))
        queue.advance(300_000); http.replyOk(answer(cap = 2)) // refresh keeps the icon
        assertEquals(1, http.eventsOfType("seen").count { it.contains("\"placement\":\"icon\"") })
        c.open(); c.close()
        assertEquals(2, http.eventsOfType("seen").count { it.contains("\"placement\":\"icon\"") }, "icon back after the close")
    }

    @Test fun fullScreenSeenTappedAndClosed() {
        val c = ready(); c.open()
        assertEquals(1, http.eventsOfType("seen").count { it.contains("\"placement\":\"fullscreen\"") })
        c.installTapped()
        assertEquals(1, http.eventsOfType("tapped").size, "tapped is recorded before the store opens")
        shop.finish(true); c.promoDismissed()
        assertTrue(http.eventsOfType("closed").single().contains("\"placement\":\"fullscreen\""))
    }

    @Test fun errorIsSentOncePerReasonPerSession() {
        val c = core(); c.start("app-key", "https://promo.example.com", opts())
        http.reply(HttpResult(false, 503)); queue.advance(queue.pendingDelays().first())
        http.reply(HttpResult(false, 503))
        assertEquals(1, http.eventsOfType("error").size)
        assertTrue(http.eventsOfType("error").single().contains("\"reason\":\"http_503\""))
        queue.advance(queue.pendingDelays().first()); queue.advance(5_000) // timeout
        assertEquals(2, http.eventsOfType("error").size)
        c.onBackground(); queue.advance(31 * 60_000L); c.onForeground(); http.replyLatest(HttpResult(false, 503))
        assertEquals(3, http.eventsOfType("error").size, "new session reports again")
    }

    @Test fun holdoutIsRecordedOncePerSession() {
        val c = ready(body = answer(extra = "\"decision\":{\"holdout\":true},"))
        queue.advance(300_000); http.replyOk(answer(extra = "\"decision\":{\"holdout\":true},"))
        assertEquals(1, http.eventsOfType("holdout").size)
        assertTrue(http.eventsOfType("holdout").single().contains("\"target_id\":0"))
        c.onBackground(); queue.advance(31 * 60_000L); c.onForeground(); http.replyOk(answer(extra = "\"decision\":{\"holdout\":true},"))
        assertEquals(2, http.eventsOfType("holdout").size)
    }

    @Test fun eventsWaitUntilAcceptedAndKeepTheirIdOnRetry() {
        http.eventStatus = 503
        ready()
        val first = http.events.single()
        queue.advance(4_999); assertEquals(1, http.events.size)
        queue.advance(1); assertEquals(2, http.events.size, "retried after 5 s")
        assertEquals(id(first), id(http.events[1]))
        http.eventStatus = 200
        queue.advance(10_000); assertEquals(3, http.events.size, "second retry after 10 s")
        queue.advance(100_000); assertEquals(3, http.events.size, "accepted: removed")
    }

    @Test fun permanentRejectionDropsTheEvent() {
        http.eventStatus = 400
        ready(); queue.advance(100_000)
        assertEquals(1, http.events.size)
    }

    @Test fun throttledEventsAreRetried() {
        http.eventStatus = 429
        ready(); queue.advance(5_000)
        assertEquals(2, http.events.size)
    }

    @Test fun eventsSurviveARestartWithTheSameId() {
        http.holdEvents = true
        ready().stop()
        val sent = id(http.events.single())
        http.holdEvents = false
        core().start("app-key", "https://promo.example.com", opts())
        assertTrue(http.events.drop(1).any { id(it) == sent }, http.events.toString())
    }

    @Test fun aCrashWhileWritingLosesOnlyThatEvent() {
        http.holdEvents = true
        val c = ready(body = answer(cap = 2)); c.open()             // seen icon, seen fullscreen stored
        files.failNextAppend = true
        c.installTapped()                                            // tapped: torn line
        c.stop()
        http.holdEvents = false; http.events.clear()
        core().start("app-key", "https://promo.example.com", opts())
        assertEquals(2, http.eventsOfType("seen").size)
        assertTrue(http.eventsOfType("tapped").isEmpty())
    }

    @Test fun killSwitchPausesSending() {
        http.holdEvents = true
        val c = ready()
        queue.advance(300_000); http.replyOk(answer(enabled = false))   // next refresh at 600 s
        http.releaseEvents(503); http.holdEvents = false
        val before = http.events.size
        queue.advance(100_000)
        assertEquals(before, http.events.size, "nothing sent while switched off")
        queue.advance(200_000); http.replyOk(answer())                  // refresh: switched on again
        queue.advance(5_000)
        assertTrue(http.events.size > before, "sending resumes")
        c.stop()
    }

    @Test fun legacyEventsAreImportedOnceWithTheirIds() {
        val legacy = """{"events":[{"app_key":"app-key","player":"$PLAYER","type":"seen","target_id":7,"experiment_id":"","variant":"","event_id":"legacy-1","ts":1797000000,"placement":"icon","reason":""},
            {"app_key":"app-key","player":"$PLAYER","type":"tapped","target_id":7,"experiment_id":"","variant":"","event_id":"legacy-2","ts":1797000001,"placement":"fullscreen","reason":""}]}"""
        files.files["/legacy/events.json"] = legacy
        core().start("app-key", "https://promo.example.com", opts(legacy = "/legacy/events.json"))
        assertEquals(listOf("legacy-1", "legacy-2"), http.events.map { id(it) }.filter { it.startsWith("legacy") })
        assertFalse(files.exists("/legacy/events.json"), "file removed after the import")
        files.files["/legacy/events.json"] = legacy // C# wrote the same ids again: never sent twice
        core().start("app-key", "https://promo.example.com", opts(legacy = "/legacy/events.json"))
        assertEquals(2, http.events.count { id(it).startsWith("legacy") })
    }

    @Test fun eventLogIsAppendOnly() {
        http.holdEvents = true
        val c = ready(body = answer(cap = 2)); c.open(); c.installTapped()
        assertEquals(3, files.files["events.log"]!!.lines().count { it.contains("\"op\":\"add\"") })
    }

    @Test fun eventLogKeepsTheNewest500() {
        val log = EventLog(files)
        repeat(505) { log.add(PromoEvent("seen", "icon", it.toLong(), "", "", "e$it", 0, null)) }
        val loaded = EventLog(files).load()
        assertEquals(500, loaded.size)
        assertEquals("e5", loaded.first().eventId)
    }

    // --- S3 images (FR-30, FR-33, FR-63, FR-64, FR-83, NFR-06) ---

    @Test fun iconWaitsForItsImagesAndGivesTheHostAFile() {
        downloader.held += "https://cdn.example.com/i1.png"
        val c = ready()
        assertTrue(c.stateJson.contains("\"icon_visible\":false"), "images not loaded yet")
        downloader.release()
        assertTrue(rec.lastState.contains("\"icon_visible\":true"), rec.lastState)
        assertTrue(Regex("\"icon_path\":\"/sdk/images/[0-9a-f]+\\.img\"").containsMatchIn(rec.lastState), rec.lastState)
    }

    @Test fun promoPayloadHasTheCreativeFile() {
        val c = ready(); c.open()
        assertTrue(Regex("\"creative_path\":\"/sdk/images/[0-9a-f]+\\.img\"").containsMatchIn(rec.shown.single()), rec.shown.single())
    }

    @Test fun missingImagesSkipTheItemAndAreReportedOnce() {
        downloader.failing += "https://cdn.example.com/c1.jpg"
        ready()
        assertTrue(rec.lastState.contains("\"item_id\":2"), rec.lastState)
        val err = http.eventsOfType("error").single()
        assertTrue(err.contains("\"reason\":\"missing_images\"") && err.contains("\"target_id\":1"), err)
    }

    @Test fun imagesOutsideTheSizeRulesCountAsMissing() {
        probe.sizes["i1.png"] = 8 to 8
        probe.sizes["c2.jpg"] = 5000 to 100
        ready(body = answer(items = item(1, "com.example.game1") + "," + item(2, "com.example.game2") + "," + item(3, "com.example.game3")))
        assertTrue(rec.lastState.contains("\"item_id\":3"), rec.lastState)
    }

    @Test fun onlyTheFirstTwoShowableItemsArePrefetched() {
        installed = listOf("com.example.game1")
        ready(body = answer(items = (1..4).joinToString(",") { item(it, "com.example.game$it") }))
        assertEquals(setOf("i2.png", "c2.jpg", "i3.png", "c3.jpg"), downloader.urls.map { it.substringAfterLast('/') }.toSet())
    }

    @Test fun cachedImagesAreNotDownloadedAgain() {
        ready().stop()
        val count = downloader.urls.size
        ready()
        assertEquals(count, downloader.urls.size)
    }

    @Test fun aCorruptCachedImageIsDownloadedAgain() {
        ready().stop()
        val name = files.files.keys.first { it.startsWith("images/") && it.endsWith(".img") }
        files.files[name] = "garbage"
        val count = downloader.urls.size
        ready()
        assertEquals(count + 1, downloader.urls.size)
    }

    @Test fun imageCacheEvictsTheLeastRecentlyUsedAbove20MB() {
        downloader.bytes = 8 * 1024 * 1024
        val images = ImageStore(files, downloader, probe, { wall })
        var paths = ArrayList<String?>()
        for (u in listOf("https://x/a.png", "https://x/b.png", "https://x/c.png")) { images.ensure(u) { paths += it }; wall += 1 }
        assertEquals(3, paths.count { it != null })
        images.trim(pinned = setOf("https://x/c.png"))
        assertNull(images.cachedPath("https://x/a.png"), "oldest evicted")
        assertTrue(images.cachedPath("https://x/b.png") != null && images.cachedPath("https://x/c.png") != null)
    }

    @Test fun pinnedImagesAreEvictedLast() {
        downloader.bytes = 8 * 1024 * 1024
        val images = ImageStore(files, downloader, probe, { wall })
        for (u in listOf("https://x/a.png", "https://x/b.png", "https://x/c.png")) { images.ensure(u) { }; wall += 1 }
        images.trim(pinned = setOf("https://x/a.png"))
        assertTrue(images.cachedPath("https://x/a.png") != null, "pinned kept although oldest")
        assertNull(images.cachedPath("https://x/b.png"))
    }
}
