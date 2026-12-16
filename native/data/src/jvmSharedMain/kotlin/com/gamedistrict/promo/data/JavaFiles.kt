package com.gamedistrict.promo.data

import com.gamedistrict.promo.domain.FileStore
import com.gamedistrict.promo.domain.ImageDownloader
import com.gamedistrict.promo.domain.MainQueue
import com.gamedistrict.promo.domain.WorkQueue
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/** Files under [root] (the app's private files folder + `gdpromo/` on Android). A leading `/` means absolute. */
class JavaFileStore(private val root: File) : FileStore {
    private fun file(name: String) = if (name.startsWith("/")) File(name) else File(root, name)
    override fun readText(name: String): String? = try { file(name).takeIf { it.isFile }?.readText() } catch (_: Exception) { null }
    override fun writeTextAtomic(name: String, text: String): Boolean = try {
        val target = file(name); target.parentFile?.mkdirs()
        val tmp = File(target.path + ".tmp")
        FileOutputStream(tmp).use { it.write(text.toByteArray()); it.fd.sync() }
        tmp.renameTo(target) || (target.delete() && tmp.renameTo(target))
    } catch (_: Exception) { false } // disk full or no permission: never thrown on the disk thread
    override fun appendText(name: String, text: String): Boolean = try {
        val target = file(name); target.parentFile?.mkdirs()
        FileOutputStream(target, true).use { it.write(text.toByteArray()); it.fd.sync() }
        true
    } catch (_: Exception) { false }
    override fun delete(name: String) { file(name).delete() }
    override fun exists(name: String) = file(name).isFile
    override fun sizeOf(name: String) = file(name).takeIf { it.isFile }?.length() ?: 0L
    override fun pathOf(name: String): String = file(name).absolutePath
}

/** One background thread for disk work (design §7); results go back through [main]. */
class ExecutorWorkQueue(private val main: MainQueue) : WorkQueue {
    private val worker = Executors.newSingleThreadExecutor { r -> Thread(r, "gdpromo-disk").apply { isDaemon = true } }
    override fun <T> submit(task: () -> T, onMain: (T) -> Unit) {
        worker.execute {
            // A task never takes the game down; one that fails has no result to deliver.
            val result = try { task() } catch (_: Throwable) { return@execute }
            main.post { onMain(result) }
        }
    }
}

/** GET into a temp file, capped at maxBytes, then rename (SRS FR-64). HTTPS and HTTP image hosts both allowed. */
class UrlConnectionDownloader(private val main: MainQueue, private val files: JavaFileStore) : ImageDownloader {
    private val worker = Executors.newFixedThreadPool(2) { r -> Thread(r, "gdpromo-image").apply { isDaemon = true } }

    override fun download(url: String, name: String, timeoutSeconds: Int, maxBytes: Long, done: (Boolean) -> Unit) {
        worker.execute {
            val ok = fetch(url, File(files.pathOf(name)), timeoutSeconds, maxBytes)
            main.post { done(ok) }
        }
    }

    internal fun fetch(url: String, target: File, timeoutSeconds: Int, maxBytes: Long): Boolean {
        val tmp = File(target.path + ".part")
        var connection: HttpURLConnection? = null
        return try {
            target.parentFile?.mkdirs()
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = timeoutSeconds * 1000; readTimeout = timeoutSeconds * 1000; useCaches = false
            }
            if (connection.responseCode !in 200..299 || connection.contentLengthLong > maxBytes) return false
            var total = 0L
            connection.inputStream.use { input ->
                FileOutputStream(tmp).use { out ->
                    val buf = ByteArray(16 * 1024)
                    while (true) {
                        val n = input.read(buf); if (n < 0) break
                        total += n
                        if (total > maxBytes) return false
                        out.write(buf, 0, n)
                    }
                }
            }
            total > 0 && (tmp.renameTo(target) || (target.delete() && tmp.renameTo(target)))
        } catch (_: Exception) {
            false
        } finally {
            connection?.disconnect()
            tmp.delete()
        }
    }
}
