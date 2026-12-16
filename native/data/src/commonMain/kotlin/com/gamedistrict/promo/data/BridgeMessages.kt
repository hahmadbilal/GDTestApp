package com.gamedistrict.promo.data

import com.gamedistrict.promo.domain.PromotedGame
import com.gamedistrict.promo.model.IconPosition
import com.gamedistrict.promo.model.PromoItem
import com.gamedistrict.promo.model.PromoState

/**
 * Bridge messages, protocol v1 (ADR-0005; schema in contracts/schemas/bridge-message.schema.json).
 * Keys are snake_case like the server contract.
 */
object BridgeMessages {
    const val PROTOCOL_VERSION = 1L

    private fun envelope(type: String) = JsonWriter().beginObject().field("v", PROTOCOL_VERSION).field("type", type)

    fun state(s: PromoState): String {
        val w = envelope("state")
            .field("icon_visible", s.iconVisible)
            .field("icon_position", s.iconPosition.wireName())
            .field("icon_path", if (s.iconVisible) s.iconPath else null)
        val item = s.item?.takeIf { s.iconVisible }
        if (item != null) w.field("item_id", item.id) else w.field("item_id", null as String?)
        return w.field("experiment_id", s.experimentId).field("variant", s.variant).endObject().toString()
    }

    fun opened(itemId: Long) = envelope("opened").field("item_id", itemId).endObject().toString()

    fun closed(itemId: Long, reason: String) = envelope("closed").field("item_id", itemId).field("reason", reason).endObject().toString()

    fun identity(player: String, experimentId: String, variant: String) =
        envelope("identity").field("player", player).field("experiment_id", experimentId).field("variant", variant).endObject().toString()

    fun backend(nextLaunch: String) = envelope("backend").field("next_launch", nextLaunch).endObject().toString()

    /** What the native container needs to draw the full-screen promo (renderer payload, not sent to Unity). */
    fun promo(item: PromoItem, closeDelaySeconds: Float, creativePath: String? = null): String =
        JsonWriter().beginObject().field("v", PROTOCOL_VERSION)
            .field("item_id", item.id).field("name", item.name).field("store_id", item.storeId)
            .field("store_url", item.storeUrl).field("app_store_id", item.appStoreId)
            .field("creative_url", item.creativeUrl).field("creative_path", creativePath)
            .field("close_delay_ms", (closeDelaySeconds * 1000).toLong())
            .endObject().toString()

    private fun IconPosition.wireName() = when (this) {
        IconPosition.TopRight -> "top_right"; IconPosition.TopLeft -> "top_left"
        IconPosition.BottomRight -> "bottom_right"; IconPosition.BottomLeft -> "bottom_left"
    }
}

/** Reads the host's promoted-game list: `[{"package":"com.x.y","ios_scheme":"gdgame1"}, ...]`. Bad entries are skipped. */
object PromotedGamesJson {
    fun parse(json: String?): List<PromotedGame> {
        if (json.isNullOrBlank()) return emptyList()
        val arr = try { JsonReader.parse(json) as? JsonValue.Arr } catch (_: JsonException) { null } ?: return emptyList()
        return arr.items.mapNotNull { v ->
            val o = v as? JsonValue.Obj ?: return@mapNotNull null
            val pkg = o.str("package") ?: return@mapNotNull null
            PromotedGame(pkg, o.str("ios_scheme") ?: "")
        }
    }
}

/** The last good answer on disk (`answer.json`, design §4): raw body, re-sanitized on load. */
object JsonCache {
    class Cached(val savedAt: Long, val source: String, val body: String)

    fun answer(savedAtMillis: Long, source: String, body: String): String =
        JsonWriter().beginObject().field("v", 1L).field("saved_at_ms", savedAtMillis).field("source", source).field("body", body).endObject().toString()

    fun read(text: String?): Cached? {
        val o = try { text?.let { JsonReader.parse(it, maxDepth = 4) as? JsonValue.Obj } } catch (_: JsonException) { null } ?: return null
        return Cached(o.long("saved_at_ms", 0), o.str("source") ?: return null, o.str("body") ?: return null)
    }
}

/** The `options` message C# passes to `start` (design §3.5). Null for another major version or type. */
object OptionsMessage {
    class Parsed(
        val host: String, val verbose: Boolean, val player: String?, val experimentId: String?, val variant: String?,
        val legacyEventsPath: String?, val promotedGamesJson: String?,
    )

    fun parse(json: String?): Parsed? {
        val o = try { json?.let { JsonReader.parse(it, maxDepth = 8) as? JsonValue.Obj } } catch (_: JsonException) { null } ?: return null
        if (o.long("v", 0) != 1L || o.str("type") != "options") return null
        val games = o.arr("promoted_games")?.let { list ->
            val w = JsonWriter().beginArray()
            for (g in list) {
                val go = g as? JsonValue.Obj ?: continue
                val pkg = go.str("package") ?: continue
                w.beginObject().field("package", pkg)
                go.str("ios_scheme")?.let { w.field("ios_scheme", it) }
                w.endObject()
            }
            w.endArray().toString()
        }
        return Parsed(o.str("host") ?: "unity", o.bool("verbose", false), o.str("player"), o.str("experiment_id"),
            o.str("variant"), o.str("legacy_events_path"), games)
    }
}
