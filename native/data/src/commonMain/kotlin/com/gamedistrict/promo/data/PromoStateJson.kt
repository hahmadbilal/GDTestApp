package com.gamedistrict.promo.data

import com.gamedistrict.promo.domain.PromotedGame
import com.gamedistrict.promo.model.IconPosition
import com.gamedistrict.promo.model.PromoState

/** Bridge payload, protocol version 1 (ADR-0005 to confirm). Keys are snake_case like the server contract. */
object PromoStateJson {
    const val PROTOCOL_VERSION = 1L

    fun encode(s: PromoState): String {
        val w = JsonWriter().beginObject()
            .field("v", PROTOCOL_VERSION)
            .field("icon_visible", s.iconVisible)
            .field("icon_position", s.iconPosition.wireName())
            .field("experiment_id", s.experimentId)
            .field("variant", s.variant)
            .field("close_delay_ms", (s.closeDelaySeconds * 1000).toLong())
            .field("last_error", s.lastError)
        s.item?.let {
            w.field("item_id", it.id).field("store_id", it.storeId).field("store_url", it.storeUrl)
                .field("app_store_id", it.appStoreId).field("icon_url", it.iconUrl).field("creative_url", it.creativeUrl).field("name", it.name)
        }
        return w.endObject().toString()
    }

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
