package com.gamedistrict.promo.data

import com.gamedistrict.promo.domain.FileStore
import com.gamedistrict.promo.domain.ImageDownloader
import com.gamedistrict.promo.domain.ImageProbe
import com.gamedistrict.promo.domain.MainQueue
import com.gamedistrict.promo.domain.WorkQueue
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.convert
import platform.CoreFoundation.CFDictionaryGetValue
import platform.CoreFoundation.CFDictionaryRef
import platform.CoreFoundation.CFNumberGetValue
import platform.CoreFoundation.CFNumberRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.kCFNumberIntType
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSData
import platform.Foundation.NSFileHandle
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileSize
import platform.Foundation.NSHTTPURLResponse
import platform.Foundation.NSNumber
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSString
import platform.Foundation.NSURL
import platform.Foundation.NSURLRequest
import platform.Foundation.NSURLRequestReloadIgnoringLocalCacheData
import platform.Foundation.NSURLSession
import platform.Foundation.NSURLSessionConfiguration
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.NSUserDomainMask
import platform.Foundation.closeFile
import platform.Foundation.create
import platform.Foundation.dataTaskWithRequest
import platform.Foundation.fileHandleForWritingAtPath
import platform.Foundation.seekToEndOfFile
import platform.Foundation.synchronizeFile
import platform.Foundation.writeData
import platform.Foundation.writeToFile
import platform.ImageIO.CGImageSourceCopyPropertiesAtIndex
import platform.ImageIO.CGImageSourceCreateWithURL
import platform.ImageIO.kCGImagePropertyPixelHeight
import platform.ImageIO.kCGImagePropertyPixelWidth
import platform.darwin.dispatch_async
import platform.darwin.dispatch_queue_create
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.CPointer
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain

/** Files under Application Support/gdpromo (not backed up to iCloud is not needed: small, rebuildable). */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
class IosFileStore : FileStore {
    private val fm = NSFileManager.defaultManager
    private val root: String = (NSSearchPathForDirectoriesInDomains(NSApplicationSupportDirectory, NSUserDomainMask, true).first() as String) + "/gdpromo"

    override fun pathOf(name: String) = if (name.startsWith("/")) name else "$root/$name"
    private fun ensureDir(path: String) = fm.createDirectoryAtPath(path.substringBeforeLast('/'), true, null, null)

    override fun readText(name: String): String? =
        NSData.create(contentsOfFile = pathOf(name))?.let { NSString.create(it, NSUTF8StringEncoding)?.toString() }

    override fun writeTextAtomic(name: String, text: String): Boolean {
        val path = pathOf(name); ensureDir(path)
        return text.encodeToByteArray().toData().writeToFile(path, atomically = true) // temp file + rename
    }

    override fun appendText(name: String, text: String): Boolean {
        val path = pathOf(name); ensureDir(path)
        // POSIX calls report errors by return value; NSFileHandle.writeData raises an NSException instead.
        val bytes = text.encodeToByteArray()
        val fd = platform.posix.open(path, platform.posix.O_WRONLY or platform.posix.O_CREAT or platform.posix.O_APPEND, 0x180) // 0600
        if (fd < 0) return false
        val written = if (bytes.isEmpty()) 0L else bytes.usePinned { platform.posix.write(fd, it.addressOf(0), bytes.size.convert()) }
        val ok = written == bytes.size.toLong() && platform.posix.fsync(fd) == 0
        platform.posix.close(fd)
        return ok
    }

    override fun delete(name: String) { fm.removeItemAtPath(pathOf(name), null) }
    override fun exists(name: String) = fm.fileExistsAtPath(pathOf(name))
    override fun sizeOf(name: String): Long =
        (fm.attributesOfItemAtPath(pathOf(name), null)?.get(NSFileSize) as? NSNumber)?.longLongValue ?: 0L
}

/** One serial GCD queue for disk work (design §7). */
class IosWorkQueue(private val main: MainQueue) : WorkQueue {
    private val queue = dispatch_queue_create("com.gamedistrict.promo.disk", null)
    override fun <T> submit(task: () -> T, onMain: (T) -> Unit) {
        dispatch_async(queue) {
            // A task never takes the game down; one that fails has no result to deliver.
            val r = try { task() } catch (_: Throwable) { return@dispatch_async }
            main.post { onMain(r) }
        }
    }
}

/** Ephemeral NSURLSession GET, size-capped, written atomically (SRS FR-64). */
@OptIn(ExperimentalForeignApi::class)
class UrlSessionDownloader(private val main: MainQueue, private val files: IosFileStore) : ImageDownloader {
    private val session = NSURLSession.sessionWithConfiguration(NSURLSessionConfiguration.ephemeralSessionConfiguration)

    override fun download(url: String, name: String, timeoutSeconds: Int, maxBytes: Long, done: (Boolean) -> Unit) {
        val nsUrl = NSURL.URLWithString(url) ?: return main.post { done(false) }
        val request = NSURLRequest.requestWithURL(nsUrl, NSURLRequestReloadIgnoringLocalCacheData, timeoutSeconds.toDouble())
        session.dataTaskWithRequest(request) { data, response, error ->
            val status = (response as? NSHTTPURLResponse)?.statusCode?.toInt() ?: 0
            val ok = error == null && status in 200..299 && data != null && data.length.toLong() in 1..maxBytes && run {
                val path = files.pathOf(name)
                NSFileManager.defaultManager.createDirectoryAtPath(path.substringBeforeLast('/'), true, null, null)
                data.writeToFile(path, atomically = true)
            }
            main.post { done(ok) }
        }.resume()
    }
}

/** Reads pixel size from the image header with ImageIO; no full decode (SRS FR-63). */
@OptIn(ExperimentalForeignApi::class)
class ImageIoProbe(private val files: IosFileStore) : ImageProbe {
    override fun size(name: String): Pair<Int, Int>? {
        val url = NSURL.fileURLWithPath(files.pathOf(name))
        val cfUrl = CFBridgingRetain(url) ?: return null
        try {
            val source = CGImageSourceCreateWithURL(cfUrl as platform.CoreFoundation.CFURLRef?, null) ?: return null
            try {
                val props = CGImageSourceCopyPropertiesAtIndex(source, 0u, null) ?: return null
                try {
                    val w = number(props, kCGImagePropertyPixelWidth); val h = number(props, kCGImagePropertyPixelHeight)
                    return if (w > 0 && h > 0) w to h else null
                } finally { CFRelease(props) }
            } finally { CFRelease(source) }
        } finally { CFRelease(cfUrl) }
    }

    private fun number(dict: CFDictionaryRef, key: platform.CoreFoundation.CFStringRef?): Int = memScoped {
        val value = CFDictionaryGetValue(dict, key) ?: return 0
        val out = alloc<IntVar>()
        if (CFNumberGetValue(value as CFNumberRef, kCFNumberIntType, out.ptr)) out.value else 0
    }
}

private fun ByteArray.toData(): NSData =
    if (isEmpty()) NSData() else usePinned { NSData.create(bytes = it.addressOf(0), length = size.toULong()) }
