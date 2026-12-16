package com.gamedistrict.promo

import com.gamedistrict.promo.data.EventLog
import com.gamedistrict.promo.domain.InstalledApps
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Regression tests for the Phase 5 code review findings (STATUS decision log 2026-12-16). */
class ReviewFixesTest {
    private val store = MemoryStore()
    private val queue = ManualQueue()
    private val http = FakeHttp()
    private val shop = FakeStore()
    private val rec = Recorder()
    private val files = MemoryFiles()
    private val downloader = FakeDownloader(files)
    private val probe = FakeProbe(files)
    private val wall = 1_800_000_000_000L

    private fun core() = GDPromoCore("android", "com.example.self", http, store, queue,
        InstalledApps { emptyList() }, shop, InlineWork(), files, downloader, probe, { wall })
        .also { it.setListener(rec); it.setRenderer(rec) }

    private fun opts() = GDPromoOptions().apply { host = "unity"; playerId = PLAYER; promotedGamesJson = GAMES }

    private fun ready(body: String = answer()) =
        core().also { it.setLevel(3); it.start("app-key", "https://promo.example.com", opts()); http.replyOk(body) }

    private fun GDPromoCore.open() { assertTrue(iconTapped()); promoShown() }

    // Finding 1: stop or a restart must take the open container down (SRS X-7, FR-07).
    @Test fun stopWithPromoOpenDismissesTheContainer() {
        val c = ready(); c.open()
        c.stop()
        assertEquals(1, rec.dismissed.size)
    }

    @Test fun restartWithPromoShowingDismissesTheContainer() {
        val c = ready(); assertTrue(c.iconTapped()) // creative still loading in the shell
        c.start("other-key", "https://promo.example.com", opts())
        assertEquals(1, rec.dismissed.size)
    }

    // Finding 2: a stopped engine's late image callbacks change nothing.
    @Test fun stoppedEngineIgnoresLateImages() {
        downloader.held += "https://cdn.example.com/i1.png"
        val c = ready()
        c.stop()
        val messages = rec.messages.size; val events = files.files[EventLog.FILE]
        downloader.release()
        assertEquals(messages, rec.messages.size, "no state after stop")
        assertEquals(events, files.files[EventLog.FILE], "no event after stop")
    }

    // Finding 3: a full disk is not fatal; the session still shows the promo and sends events.
    @Test fun diskFullKeepsTheSessionWorking() {
        files.failWrites = true
        val c = ready()
        assertTrue(rec.lastState.contains("\"icon_visible\":true"))
        assertTrue(http.eventsOfType("seen").isNotEmpty(), "events sent from memory")
        c.open(); assertEquals(1, rec.ofType("opened").size)
    }

    // Finding 4: images that failed are tried again after the next good answer.
    @Test fun failedImagesAreRetriedOnTheNextAnswer() {
        downloader.failing += listOf("https://cdn.example.com/i1.png", "https://cdn.example.com/i2.png")
        ready()
        assertTrue(rec.ofType("state").none { it.contains("\"icon_visible\":true") })
        downloader.failing.clear()
        queue.advance(300_000); http.replyOk(answer())
        assertTrue(rec.lastState.contains("\"icon_visible\":true"), "network back: icon shows")
    }

    // Finding 7: a torn last line does not swallow the next record.
    @Test fun tornLineDoesNotJoinTheNextRecord() {
        http.holdEvents = true // keep events in the log
        val c = ready(); c.stop()
        val before = EventLog(files).load().size
        files.files[EventLog.FILE] = files.files[EventLog.FILE]!! + "{\"op\":\"add\",\"e\":{\"type\":\"se"
        val c2 = ready(); c2.open()
        val after = EventLog(files).load()
        assertTrue(after.any { it.placement == "fullscreen" }, "event after the torn line survives: $after")
        assertEquals(before + 2, after.size, "icon and full-screen seen of the second launch both kept")
    }

    // Finding 9: background while the shell is still preparing the promo cancels it.
    @Test fun backgroundBeforeShownCancelsThePromo() {
        val c = ready(); assertTrue(c.iconTapped())
        c.onBackground()
        c.promoShown()
        assertEquals(listOf(PromoEngine.REASON_BACKGROUND), rec.dismissed)
        c.promoDismissed()
        assertTrue(rec.ofType("opened").isEmpty())
        assertTrue(rec.ofType("closed").isEmpty())
        assertTrue(http.eventsOfType("seen").none { it.contains("fullscreen") })
    }

    // Finding 11: hosts can check the key and URL before starting asynchronously.
    @Test fun canStartChecksKeyAndUrl() {
        assertTrue(GDPromoCore.canStart("app-key", "https://promo.example.com"))
        assertFalse(GDPromoCore.canStart("  ", "https://promo.example.com"))
        assertFalse(GDPromoCore.canStart("app-key", "promo.example.com/x y"))
    }
}
