package com.gamedistrict.promo.data

import com.gamedistrict.promo.domain.Sanitizer
import com.gamedistrict.promo.model.ConfigDto
import com.gamedistrict.promo.model.CreativeDto
import com.gamedistrict.promo.model.DecisionDto
import com.gamedistrict.promo.model.ExperimentDto
import com.gamedistrict.promo.model.ItemDto
import com.gamedistrict.promo.model.PromoResponseDto
import com.gamedistrict.promo.model.PromoSettings
import com.gamedistrict.promo.model.VariantDto

/** Result of reading a /v1/promo body. Error text is for logs only; the error event reason is `bad_answer`. */
sealed class ParseResult {
    data class Ok(val settings: PromoSettings) : ParseResult()
    data class Rejected(val error: String) : ParseResult()
}

/** Port of ResponseParser.TryParse (C#). SRS FR-15, FR-20, FR-21. */
object PromoResponseParser {
    const val MAX_BODY_BYTES = 256 * 1024
    const val SCHEMA_VERSION = 1L

    fun parse(body: String?): ParseResult {
        if (body.isNullOrEmpty() || body.trimStart().firstOrNull() != '{') return ParseResult.Rejected("body is not a JSON object")
        if (body.encodeToByteArray().size > MAX_BODY_BYTES) return ParseResult.Rejected("body larger than $MAX_BODY_BYTES bytes")
        val root = try {
            JsonReader.parse(body.trimStart()) as? JsonValue.Obj ?: return ParseResult.Rejected("body is not a JSON object")
        } catch (e: JsonException) {
            return ParseResult.Rejected("invalid JSON: ${e.message}")
        }
        val dto = toDto(root)
        // SRS FR-81: a higher major schema version is not understood by this client.
        if (dto.schemaVersion > SCHEMA_VERSION) return ParseResult.Rejected("schema_version ${dto.schemaVersion} is newer than $SCHEMA_VERSION")
        return ParseResult.Ok(Sanitizer.sanitize(dto))
    }

    internal fun toDto(o: JsonValue.Obj) = PromoResponseDto(
        schemaVersion = o.long("schema_version", 1),
        show = o.bool("show", false),
        decision = o.obj("decision")?.let { DecisionDto(it.str("variant"), it.bool("holdout", false)) },
        legacyBackend = o.obj("client")?.bool("legacy_backend", false) ?: false,
        refreshSeconds = o.long("refresh_seconds", -1),
        retrySeconds = o.long("retry_seconds", -1),
        config = o.obj("config")?.let { c ->
            ConfigDto(
                enabled = c.bool("enabled", true),
                iconAfterLevel = c.long("icon_after_level", 0),
                closeDelaySeconds = c.double("close_delay_seconds", -1.0),
                maxFullscreenPerSession = c.long("max_fullscreen_per_session", -1),
                experiment = c.obj("experiment")?.let { e ->
                    ExperimentDto(
                        id = e.str("id"),
                        variants = e.arr("variants")?.map { v ->
                            (v as? JsonValue.Obj)?.let { VariantDto(it.str("name"), it.long("weight", 0), it.str("icon_position")) }
                        },
                    )
                },
            )
        },
        items = o.arr("items")?.map { item ->
            (item as? JsonValue.Obj)?.let { it ->
                ItemDto(
                    id = it.long("id", 0),
                    name = it.str("name"),
                    storeId = it.str("store_id"),
                    storeUrl = it.str("store_url"),
                    appStoreId = it.long("app_store_id", 0),
                    iconUrl = it.str("icon_url"),
                    format = it.str("format"),
                    creatives = it.arr("creatives")?.map { c -> (c as? JsonValue.Obj)?.let { CreativeDto(it.str("url"), it.str("kind")) } },
                )
            }
        },
    )
}
