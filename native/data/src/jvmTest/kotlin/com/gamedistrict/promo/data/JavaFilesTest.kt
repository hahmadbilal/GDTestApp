package com.gamedistrict.promo.data

import com.gamedistrict.promo.domain.Cancellable
import com.gamedistrict.promo.domain.MainQueue
import com.gamedistrict.promo.model.PromoEvent
import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Real disk and sockets for the shared JVM/Android file store and image downloader (S2, S3). */
class JavaFilesTest {
    private lateinit var dir: File
    private lateinit var server: HttpServer
    private val base get() = "http://127.0.0.1:${server.address.port}"
    private val immediate = object : MainQueue {
        override fun post(block: () -> Unit) = block()
        override fun postDelayed(delayMillis: Long, block: () -> Unit) = Cancellable {}
        override fun nowMillis() = 0L
    }

    @BeforeTest fun setUp() {
        dir = Files.createTempDirectory("gdpromo").toFile()
        server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        fun route(path: String, status: Int, size: Int, chunked: Boolean = false) = server.createContext(path) { ex ->
            ex.sendResponseHeaders(status, if (chunked) 0 else size.toLong())
            ex.responseBody.use { it.write(ByteArray(size) { 7 }) }
        }
        route("/img", 200, 1000)
        route("/huge", 200, 6000)
        route("/huge-chunked", 200, 6000, chunked = true)
        route("/gone", 404, 10)
        server.start()
    }

    @AfterTest fun tearDown() { server.stop(0); dir.deleteRecursively() }

    @Test fun atomicWriteReplacesAndLeavesNoTempFile() {
        val files = JavaFileStore(dir)
        files.writeTextAtomic("a/b.json", "one"); files.writeTextAtomic("a/b.json", "two")
        assertEquals("two", files.readText("a/b.json"))
        assertEquals(listOf("b.json"), File(dir, "a").list()!!.toList())
    }

    @Test fun eventLogSurvivesATornLastLineOnRealDisk() {
        val files = JavaFileStore(dir)
        val log = EventLog(files)
        log.add(PromoEvent("seen", "icon", 1, "", "", "e1", 1, null))
        files.appendText(EventLog.FILE, "{\"op\":\"add\",\"e\":{\"type\":\"tap") // crash mid-write
        assertEquals(listOf("e1"), EventLog(files).load().map { it.eventId })
    }

    @Test fun downloadsIntoTheTargetFile() {
        val files = JavaFileStore(dir)
        val d = UrlConnectionDownloader(immediate, files)
        assertTrue(d.fetch("$base/img", File(files.pathOf("images/x.img")), 5, 5000))
        assertEquals(1000L, files.sizeOf("images/x.img"))
    }

    @Test fun refusesImagesAboveTheCapAndLeavesNothing() {
        val files = JavaFileStore(dir)
        val d = UrlConnectionDownloader(immediate, files)
        assertFalse(d.fetch("$base/huge", File(files.pathOf("images/h.img")), 5, 5000))
        assertFalse(d.fetch("$base/huge-chunked", File(files.pathOf("images/c.img")), 5, 5000))
        assertFalse(d.fetch("$base/gone", File(files.pathOf("images/g.img")), 5, 5000))
        assertNull(File(dir, "images").list()?.firstOrNull())
    }

    // Review finding 3: write errors return false instead of throwing on the disk thread.
    @Test fun writeErrorsReturnFalse() {
        File(dir, "blocker").writeText("a file where a folder is needed")
        val files = JavaFileStore(dir)
        assertFalse(files.appendText("blocker/events.log", "x\n"))
        assertFalse(files.writeTextAtomic("blocker/answer.json", "{}"))
        assertTrue(files.appendText("ok.log", "x\n"))
    }

    @Test fun throwingTaskDoesNotStopTheWorkQueue() {
        val work = ExecutorWorkQueue(immediate)
        val done = java.util.concurrent.CountDownLatch(1)
        work.submit<Int>({ throw IllegalStateException("disk") }) { }
        work.submit({ 1 }) { done.countDown() }
        assertTrue(done.await(5, java.util.concurrent.TimeUnit.SECONDS))
    }
}
