package com.gamedistrict.promo

import com.gamedistrict.promo.data.EventJson
import com.gamedistrict.promo.data.EventLog
import com.gamedistrict.promo.domain.Cancellable
import com.gamedistrict.promo.domain.FileStore
import com.gamedistrict.promo.domain.HttpClient
import com.gamedistrict.promo.domain.KeyValueStore
import com.gamedistrict.promo.domain.MainQueue
import com.gamedistrict.promo.domain.WorkQueue
import com.gamedistrict.promo.model.PromoEvent

/**
 * Durable queue and sender for `/v1/events` (SRS FR-65–FR-69a, FR-71; design §4, §8). Events are
 * written to the append-only log on the work queue, then sent one at a time from the main thread.
 * Removed only after a 2xx; a permanent 4xx drops the event; anything else retries with 5–600 s
 * backoff and the same `event_id`.
 */
internal class EventPipeline(
    private val http: HttpClient,
    private val main: MainQueue,
    private val work: WorkQueue,
    files: FileStore,
    private val store: KeyValueStore,
    private val endpoint: String,
    private val platform: String,
    private val log: (String) -> Unit,
) {
    private val eventLog = EventLog(files)
    private val fileStore = files
    private val pending = ArrayList<PromoEvent>()
    private val early = ArrayList<PromoEvent>()
    private var loaded = false
    private var sending = false
    private var running = true
    private var failures = 0
    private var retry: Cancellable? = null

    /** True while the kill switch is on (SRS FR-48): events are kept, not sent. */
    var paused = false
        set(value) { field = value; if (!value) kick() }

    /** Loads the log and imports the v0.1 C# queue once (SRS FR-71). */
    fun load(legacyPath: String?) {
        work.submit({
            if (!legacyPath.isNullOrEmpty()) importLegacy(legacyPath)
            eventLog.load()
        }) { stored ->
            loaded = true
            pending.addAll(stored.filter { s -> early.none { it.eventId == s.eventId } })
            pending.addAll(early); early.clear()
            kick()
        }
    }

    fun add(event: PromoEvent) {
        if (!running) return
        if (loaded) pending += event else early += event
        while (pending.size > EventLog.MAX_EVENTS) pending.removeAt(0)
        work.submit({ eventLog.add(event) }) { kick() }
    }

    fun stop() { running = false; retry?.cancel(); retry = null }

    private fun kick() {
        if (!running || !loaded || sending || paused || retry != null) return
        val event = pending.firstOrNull() ?: return
        sending = true
        http.postJson(endpoint, EventJson.encode(event, PromoEngine.VERSION, platform), TIMEOUT_SECONDS, MAX_ANSWER_BYTES) { result ->
            sending = false
            if (!running) return@postJson
            val permanent = result.status in 400..499 && result.status != 408 && result.status != 429
            if (result.ok || permanent) {
                if (permanent) log("event ${event.type} dropped: HTTP ${result.status}")
                failures = 0
                pending.remove(event)
                work.submit({ eventLog.ack(event.eventId) }) {}
                kick()
            } else {
                failures++
                val delaySeconds = minOf(MIN_RETRY_SECONDS shl minOf(failures - 1, 10), MAX_RETRY_SECONDS)
                retry = main.postDelayed(delaySeconds * 1000L) { retry = null; kick() }
            }
        }
    }

    // Runs on the work queue.
    private fun importLegacy(path: String) {
        val events = EventJson.readLegacy(fileStore.readText(path)) + EventJson.readLegacy(fileStore.readText("$path.tmp"))
        val imported = (store.getString(LEGACY_IDS_KEY) ?: "").split('\n').filter { it.isNotEmpty() }.toMutableList()
        for (e in events) {
            if (e.eventId in imported || eventLog.contains(e.eventId)) continue
            eventLog.add(e)
            imported += e.eventId
        }
        store.setString(LEGACY_IDS_KEY, imported.takeLast(EventLog.MAX_EVENTS).joinToString("\n"))
        fileStore.delete(path); fileStore.delete("$path.tmp")
    }

    companion object {
        const val LEGACY_IDS_KEY = "gdpromo.core.legacy_event_ids"
        private const val TIMEOUT_SECONDS = 10
        private const val MAX_ANSWER_BYTES = 64 * 1024
        private const val MIN_RETRY_SECONDS = 5
        private const val MAX_RETRY_SECONDS = 600
    }
}
