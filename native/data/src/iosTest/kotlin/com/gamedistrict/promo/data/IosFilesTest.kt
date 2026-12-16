package com.gamedistrict.promo.data

import com.gamedistrict.promo.model.PromoEvent
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.create
import platform.Foundation.writeToFile
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Real disk and ImageIO on the iOS simulator (S2, S3). */
class IosFilesTest {
    private val files = IosFileStore()

    @Test fun atomicWriteAndAppend() {
        files.delete("t/a.txt")
        files.writeTextAtomic("t/a.txt", "one")
        files.appendText("t/a.txt", "-two")
        assertEquals("one-two", files.readText("t/a.txt"))
        assertEquals(7L, files.sizeOf("t/a.txt"))
        files.delete("t/a.txt")
        assertNull(files.readText("t/a.txt"))
    }

    @Test fun appendCreatesTheFileAndFolder() {
        files.delete("t2/log.txt")
        files.appendText("t2/log.txt", "x")
        assertTrue(files.exists("t2/log.txt"))
    }

    @Test fun eventLogRoundTrip() {
        files.delete(EventLog.FILE)
        EventLog(files).add(PromoEvent("seen", "icon", 1, "", "", "e1", 1, null))
        assertEquals(listOf("e1"), EventLog(files).load().map { it.eventId })
        files.delete(EventLog.FILE)
    }

    @OptIn(ExperimentalEncodingApi::class)
    @Test fun probeReadsThePixelSize() {
        val png = Base64.decode("iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAIAAACQkWg2AAAAF0lEQVR4nGP4z8BAEiJN9aiGUQ1DSgMAkPn/Afnh+ngAAAAASUVORK5CYII=")
        files.writeTextAtomic("images/p.img", "") // folder
        writeBytes(files.pathOf("images/p.img"), png)
        assertEquals(16 to 16, ImageIoProbe(files).size("images/p.img"))
        files.writeTextAtomic("images/bad.img", "not an image")
        assertNull(ImageIoProbe(files).size("images/bad.img"))
    }

    // Review finding 3: write errors return false instead of raising.
    @Test fun writeErrorsReturnFalse() {
        assertTrue(files.writeTextAtomic("test-blocker", "a file where a folder is needed"))
        assertFalse(files.appendText("test-blocker/events.log", "x\n"))
        assertFalse(files.writeTextAtomic("test-blocker/answer.json", "{}"))
        assertTrue(files.appendText("test-append.log", "a\n"))
        assertTrue(files.appendText("test-append.log", "b\n"))
        assertEquals("a\nb\n", files.readText("test-append.log"))
        files.delete("test-blocker"); files.delete("test-append.log")
    }
}

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private fun writeBytes(path: String, bytes: ByteArray) {
    val data = bytes.usePinned { NSData.create(bytes = it.addressOf(0), length = bytes.size.toULong()) }
    data.writeToFile(path, atomically = true)
}
