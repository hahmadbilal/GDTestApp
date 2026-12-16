package com.gamedistrict.promo.data

import com.gamedistrict.promo.domain.FileStore
import com.gamedistrict.promo.domain.ImageDownloader
import com.gamedistrict.promo.domain.ImageProbe
import com.gamedistrict.promo.domain.WorkQueue

/**
 * Disk image cache (SRS FR-63, FR-64; design §4): `images/<hash>.img` plus `images/index.json`.
 * The index lives on the main thread; file reads, probes and writes run on the [work] queue.
 * File names come from a hash of the URL, never from server text.
 */
class ImageStore(
    private val files: FileStore,
    private val downloader: ImageDownloader,
    private val probe: ImageProbe,
    private val clock: () -> Long,
    private val work: WorkQueue = DirectWork,
) {
    private class Entry(val name: String, val bytes: Long, var lastUsed: Long)

    private val index = LinkedHashMap<String, Entry>()
    private var loaded = false
    private val waitingForIndex = ArrayList<() -> Unit>()
    private val inFlight = HashMap<String, MutableList<(String?) -> Unit>>()

    init {
        work.submit({ files.readText(INDEX) }) { text ->
            readIndex(text)
            loaded = true
            val w = ArrayList(waitingForIndex); waitingForIndex.clear(); w.forEach { it() }
        }
    }

    /** Gives the absolute path of a valid cached or freshly downloaded image, or null when it is missing. */
    fun ensure(url: String, done: (String?) -> Unit) {
        if (!loaded) { waitingForIndex += { ensure(url, done) }; return }
        inFlight[url]?.let { it += done; return }
        val waiters = mutableListOf(done)
        inFlight[url] = waiters
        val finish = { path: String? -> inFlight.remove(url); waiters.forEach { it(path) } }
        val cached = index[url]
        if (cached != null) {
            work.submit({ files.exists(cached.name) && files.sizeOf(cached.name) == cached.bytes && validSize(probe.size(cached.name)) }) { ok ->
                if (ok) { cached.lastUsed = clock(); finish(files.pathOf(cached.name)) }
                else { index.remove(url); download(url, finish) }
            }
        } else download(url, finish)
    }

    private fun download(url: String, finish: (String?) -> Unit) {
        val name = nameFor(url)
        downloader.download(url, name, TIMEOUT_SECONDS, MAX_DOWNLOAD_BYTES) { ok ->
            if (!ok) { work.submit({ files.delete(name) }) { finish(null) }; return@download }
            work.submit({
                val size = probe.size(name)
                if (validSize(size)) files.sizeOf(name) else { files.delete(name); -1L }
            }) { bytes ->
                if (bytes < 0) return@submit finish(null)
                index[url] = Entry(name, bytes, clock())
                saveIndex()
                finish(files.pathOf(name))
            }
        }
    }

    /** Path of a cached image without checking the file again. */
    fun cachedPath(url: String): String? = index[url]?.let { files.pathOf(it.name) }

    /** Evicts least recently used images above [MAX_BYTES]; [pinned] URLs (the cached answer's) go last. */
    fun trim(pinned: Set<String>) {
        var total = index.values.sumOf { it.bytes }
        if (total <= MAX_BYTES) return
        val order = index.entries.map { it.key to it.value }.sortedWith(compareBy({ it.first in pinned }, { it.second.lastUsed }))
        val removed = ArrayList<String>()
        for ((url, e) in order) {
            if (total <= MAX_BYTES) break
            index.remove(url); removed += e.name; total -= e.bytes
        }
        val snapshot = indexText()
        work.submit({ removed.forEach { files.delete(it) }; files.writeTextAtomic(INDEX, snapshot) }) {}
    }

    private fun saveIndex() {
        val snapshot = indexText()
        work.submit({ files.writeTextAtomic(INDEX, snapshot) }) {}
    }

    private fun indexText(): String {
        val w = JsonWriter().beginObject().field("v", 1L).beginArray("images")
        for ((url, e) in index) {
            w.beginObject().field("url", url).field("name", e.name).field("bytes", e.bytes).field("used", e.lastUsed).endObject()
        }
        return w.endArray().endObject().toString()
    }

    private fun readIndex(text: String?) {
        val root = try { text?.let { JsonReader.parse(it) as? JsonValue.Obj } } catch (_: JsonException) { null } ?: return
        root.arr("images")?.forEach { v ->
            val o = v as? JsonValue.Obj ?: return@forEach
            val url = o.str("url") ?: return@forEach
            val name = o.str("name")?.takeIf { it == nameFor(url) } ?: return@forEach // never trust a stored path
            index[url] = Entry(name, o.long("bytes", -1), o.long("used", 0))
        }
    }

    private fun validSize(size: Pair<Int, Int>?) =
        size != null && size.first > MIN_SIDE && size.second > MIN_SIDE && size.first <= MAX_SIDE && size.second <= MAX_SIDE

    companion object {
        const val INDEX = "images/index.json"
        const val TIMEOUT_SECONDS = 15
        const val MAX_DOWNLOAD_BYTES = 5L * 1024 * 1024
        const val MAX_BYTES = 20L * 1024 * 1024
        private const val MIN_SIDE = 8
        private const val MAX_SIDE = 4096

        /** `images/<64-bit FNV-1a of the URL, hex>.img`. */
        fun nameFor(url: String): String {
            var h = -0x340d631b7bdddcdbL // 14695981039346656037
            for (b in url.encodeToByteArray()) { h = h xor (b.toLong() and 0xff); h *= 0x100000001b3L }
            return "images/" + h.toULong().toString(16).padStart(16, '0') + ".img"
        }
    }
}

/** Runs tasks inline; for code that is already on a background thread, and for tests. */
object DirectWork : WorkQueue {
    override fun <T> submit(task: () -> T, onMain: (T) -> Unit) = onMain(task())
}
