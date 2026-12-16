package com.gamedistrict.promo.data

import com.gamedistrict.promo.domain.FileStore
import com.gamedistrict.promo.model.PromoEvent

/**
 * Append-only durable event store (SRS FR-68, FR-69a; design §4). One JSON line per operation:
 * `{"op":"add","e":{…}}` or `{"op":"ack","id":"…"}`. A crash while appending tears only the last line,
 * which is skipped on load. Compacted (temp file + rename) when acks pile up. Call from the WorkQueue only.
 */
class EventLog(private val files: FileStore) {
    private var events: LinkedHashMap<String, PromoEvent>? = null
    private var acks = 0
    private var tornTail = false // the file ends without a newline: a crash cut the last line

    private fun append(line: String): Boolean {
        val ok = files.appendText(FILE, (if (tornTail) "\n" else "") + line + "\n")
        if (ok) tornTail = false
        return ok
    }

    fun add(event: PromoEvent) {
        val map = loaded()
        if (event.eventId in map) return
        if (!append(line(add = event))) return // disk full: the event stays in memory for this session only
        map[event.eventId] = event
        while (map.size > MAX_EVENTS) { // oldest dropped
            val oldest = map.keys.first()
            map.remove(oldest)
            append(line(ackId = oldest))
            acks++
        }
        compactIfNeeded()
    }

    fun ack(eventId: String) {
        val map = loaded()
        if (map.remove(eventId) == null) return
        append(line(ackId = eventId))
        acks++
        compactIfNeeded()
    }

    fun load(): List<PromoEvent> = loaded().values.toList()

    fun contains(eventId: String) = eventId in loaded()

    private fun loaded(): LinkedHashMap<String, PromoEvent> {
        events?.let { return it }
        val map = LinkedHashMap<String, PromoEvent>()
        val text = files.readText(FILE)
        tornTail = !text.isNullOrEmpty() && !text.endsWith("\n")
        text?.lineSequence()?.forEach { raw ->
            val o = try { JsonReader.parse(raw) as? JsonValue.Obj } catch (_: JsonException) { null } ?: return@forEach
            when (o.str("op")) {
                "add" -> o.obj("e")?.let { EventJson.read(it) }?.let { map[it.eventId] = it }
                "ack" -> { o.str("id")?.let { map.remove(it) }; acks++ }
            }
        }
        while (map.size > MAX_EVENTS) map.remove(map.keys.first())
        events = map
        return map
    }

    private fun compactIfNeeded() {
        if (acks <= MAX_ACKS && files.sizeOf(FILE) <= MAX_FILE_BYTES) return
        val text = loaded().values.joinToString("") { line(add = it) + "\n" }
        if (files.writeTextAtomic(FILE, text)) { acks = 0; tornTail = false }
    }

    private fun line(add: PromoEvent? = null, ackId: String? = null): String {
        val w = JsonWriter().beginObject()
        if (add != null) { w.field("op", "add"); w.beginObject("e"); EventJson.fields(w, add); w.endObject() }
        else w.field("op", "ack").field("id", ackId)
        return w.endObject().toString()
    }

    companion object {
        const val FILE = "events.log"
        const val MAX_EVENTS = 500
        private const val MAX_ACKS = 50
        private const val MAX_FILE_BYTES = 256L * 1024
    }
}

/** Event wire shape (SRS FR-65; contracts/schemas/event.schema.json). */
object EventJson {
    internal fun fields(w: JsonWriter, e: PromoEvent) {
        w.field("app_key", e.appKey).field("player", e.player).field("type", e.type)
        if (e.placement != null) w.field("placement", e.placement)
        w.field("target_id", e.targetId).field("experiment_id", e.experimentId).field("variant", e.variant)
            .field("event_id", e.eventId).field("ts", e.ts)
        if (e.type == "error" && !e.reason.isNullOrEmpty()) w.field("reason", e.reason)
    }

    /** Request body; adds the owner-approved optional fields for pilot dashboards (design §6). */
    fun encode(e: PromoEvent, sdkVersion: String, platform: String): String {
        val w = JsonWriter().beginObject()
        fields(w, e)
        return w.field("sdk_version", sdkVersion).field("platform", platform).field("backend", "kmp").endObject().toString()
    }

    internal fun read(o: JsonValue.Obj): PromoEvent? {
        val id = o.str("event_id")?.takeIf { it.isNotEmpty() } ?: return null
        val type = o.str("type")?.takeIf { it.isNotEmpty() } ?: return null
        return PromoEvent(
            type = type,
            placement = o.str("placement"),
            targetId = o.long("target_id", 0),
            experimentId = o.str("experiment_id") ?: "",
            variant = o.str("variant") ?: "",
            eventId = id,
            ts = o.long("ts", 0),
            reason = o.str("reason")?.takeIf { it.isNotEmpty() },
            appKey = o.str("app_key") ?: "",
            player = o.str("player") ?: "",
        )
    }

    /** Events of a v0.1 C# queue file `{"events":[…]}` (SRS FR-71). Bad entries are skipped. */
    fun readLegacy(text: String?): List<PromoEvent> {
        if (text.isNullOrBlank()) return emptyList()
        val root = try { JsonReader.parse(text) as? JsonValue.Obj } catch (_: JsonException) { null } ?: return emptyList()
        return root.arr("events")?.mapNotNull { (it as? JsonValue.Obj)?.let(::read) } ?: emptyList()
    }
}
