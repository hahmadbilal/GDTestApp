package com.gamedistrict.promo.model

/**
 * One event for POST /v1/events (SRS FR-65; contracts/schemas/event.schema.json). [appKey] and [player]
 * are kept per event so events imported from the C# backend are sent exactly as they were recorded.
 */
data class PromoEvent(
    val type: String,
    val placement: String?,
    val targetId: Long,
    val experimentId: String,
    val variant: String,
    val eventId: String,
    val ts: Long,
    val reason: String?,
    val appKey: String = "",
    val player: String = "",
)
