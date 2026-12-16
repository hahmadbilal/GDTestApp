package com.gamedistrict.promo

import com.gamedistrict.promo.domain.Cancellable
import com.gamedistrict.promo.domain.HttpClient
import com.gamedistrict.promo.domain.KeyValueStore
import com.gamedistrict.promo.domain.MainQueue
import com.gamedistrict.promo.domain.StoreLauncher
import com.gamedistrict.promo.domain.StoreTarget
import com.gamedistrict.promo.model.HttpResult

internal class MemoryStore : KeyValueStore {
    val values = HashMap<String, String>()
    override fun getString(key: String) = values[key]
    override fun setString(key: String, value: String) { values[key] = value }
}

/** Virtual time: nothing runs until [advance]. */
internal class ManualQueue : MainQueue {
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

/** Promo requests wait for a reply; event posts are answered with [eventStatus] at once unless [holdEvents]. */
internal class FakeHttp : HttpClient {
    val requests = ArrayList<Pair<String, String>>()
    val events = ArrayList<String>()
    var eventStatus = 200
    var holdEvents = false
    private val waiting = ArrayList<(HttpResult) -> Unit>()
    private val eventWaiting = ArrayList<(HttpResult) -> Unit>()
    override fun postJson(url: String, json: String, timeoutSeconds: Int, maxBodyBytes: Int, done: (HttpResult) -> Unit) {
        if (url.endsWith("/v1/events")) {
            events += json
            if (holdEvents) eventWaiting += done else done(HttpResult(eventStatus in 200..299, eventStatus, "{}"))
            return
        }
        requests += url to json; waiting += done
    }
    fun releaseEvents(status: Int = 200) { val w = ArrayList(eventWaiting); eventWaiting.clear(); w.forEach { it(HttpResult(status in 200..299, status, "{}")) } }
    fun eventsOfType(type: String) = events.filter { it.contains("\"type\":\"$type\"") }
    fun reply(result: HttpResult) = waiting.removeAt(0)(result)
    /** Answers the newest promo request (older ones may have timed out already). */
    fun replyLatest(result: HttpResult) = waiting.removeAt(waiting.lastIndex)(result)
    fun replyOk(body: String) = reply(HttpResult(true, 200, body))
    val pending get() = waiting.size
}

internal class FakeStore : StoreLauncher {
    val opened = ArrayList<StoreTarget>()
    private val waiting = ArrayList<(Boolean) -> Unit>()
    override fun open(target: StoreTarget, done: (Boolean) -> Unit) { opened += target; waiting += done }
    fun finish(ok: Boolean) = waiting.removeAt(0)(ok)
}

internal class Recorder : GDPromoListener, GDPromoRenderer {
    val messages = ArrayList<String>()
    val shown = ArrayList<String>()
    val dismissed = ArrayList<String>()
    override fun onMessage(messageJson: String) { messages += messageJson }
    override fun showPromo(promoJson: String) { shown += promoJson }
    override fun dismissPromo(reason: String) { dismissed += reason }
    fun ofType(type: String) = messages.filter { it.contains("\"type\":\"$type\"") }
    val lastState get() = ofType("state").last()
}

internal const val PLAYER = "6f1c2b7e-1a2b-4c3d-8e9f-0123456789ab"
internal const val GAMES = """[{"package":"com.example.game1","ios_scheme":"gdgame1"},{"package":"com.example.game2","ios_scheme":"gdgame2"}]"""

internal fun item(id: Int, pkg: String, format: String? = null, kind: String = "still") =
    """{"id":$id,"store_id":"$pkg",${format?.let { "\"format\":\"$it\"," } ?: ""}"icon_url":"https://cdn.example.com/i$id.png","creatives":[{"url":"https://cdn.example.com/c$id.jpg","kind":"$kind"}]}"""

internal fun answer(
    enabled: Boolean = true, iconAfter: Int = 3, refresh: Int = 300, cap: Int = 1, closeDelay: Double = 3.0,
    items: String = item(1, "com.example.game1") + "," + item(2, "com.example.game2"),
    extra: String = "",
) = """{"show":true,"refresh_seconds":$refresh,"retry_seconds":60,$extra"config":{"enabled":$enabled,"icon_after_level":$iconAfter,
       "close_delay_seconds":$closeDelay,"max_fullscreen_per_session":$cap,
       "experiment":{"id":"icon_position_test","variants":[{"name":"control","weight":50,"icon_position":"top_right"},{"name":"left","weight":50,"icon_position":"top_left"}]}},
       "items":[$items]}"""

/** Runs tasks inline: disk work is synchronous in tests. */
internal class InlineWork : com.gamedistrict.promo.domain.WorkQueue {
    override fun <T> submit(task: () -> T, onMain: (T) -> Unit) = onMain(task())
}

/** In-memory files. [failNextAppend] simulates a crash while appending: the line is cut in half. */
internal class MemoryFiles : com.gamedistrict.promo.domain.FileStore {
    val files = LinkedHashMap<String, String>()
    var failNextAppend = false
    /** Disk full: every write fails and changes nothing. */
    var failWrites = false
    override fun readText(name: String) = files[name]
    override fun writeTextAtomic(name: String, text: String): Boolean { if (failWrites) return false; files[name] = text; return true }
    override fun appendText(name: String, text: String): Boolean {
        if (failWrites) return false
        val t = if (failNextAppend) { failNextAppend = false; text.substring(0, text.length / 2) } else text
        files[name] = (files[name] ?: "") + t
        return true
    }
    override fun delete(name: String) { files.remove(name) }
    override fun exists(name: String) = name in files
    override fun sizeOf(name: String) = (files[name]?.length ?: 0).toLong()
    override fun pathOf(name: String) = "/sdk/$name"
}

/** Downloads succeed at once with [bytes] unless the URL is in [failing]; [held] URLs wait for [release]. */
internal class FakeDownloader(private val files: MemoryFiles) : com.gamedistrict.promo.domain.ImageDownloader {
    val urls = ArrayList<String>()
    val failing = HashSet<String>()
    val held = HashSet<String>()
    var bytes = 1000
    private val waiting = ArrayList<() -> Unit>()
    override fun download(url: String, name: String, timeoutSeconds: Int, maxBytes: Long, done: (Boolean) -> Unit) {
        urls += url
        val finish = { if (url in failing) done(false) else { files.files[name] = url + "|" + "x".repeat(bytes); done(true) } }
        if (url in held) waiting += finish else finish()
    }
    fun release() { val w = ArrayList(waiting); waiting.clear(); w.forEach { it() } }
}

/** Decides by the URL the fake downloader wrote into the file; 100×100 unless listed in [sizes] (by URL suffix). */
internal class FakeProbe(private val files: MemoryFiles) : com.gamedistrict.promo.domain.ImageProbe {
    val sizes = HashMap<String, Pair<Int, Int>?>()
    override fun size(name: String): Pair<Int, Int>? {
        val content = files.files[name] ?: return null
        if (!content.contains('|')) return null // not an image the fake downloader wrote
        val url = content.substringBefore('|')
        val hit = sizes.entries.firstOrNull { url.endsWith(it.key) } ?: return 100 to 100
        return hit.value
    }
}
