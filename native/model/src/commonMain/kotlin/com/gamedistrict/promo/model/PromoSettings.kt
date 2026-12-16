package com.gamedistrict.promo.model

/** Sanitized promo answer. Mirrors PromoSettings.cs. */
data class PromoItem(
    val id: Long,
    val name: String,
    val storeId: String,
    /** Kept only when it is a https://play.google.com/ link (SRS FR-24). */
    val storeUrl: String?,
    /** 0 when missing or not positive. */
    val appStoreId: Long,
    val iconUrl: String,
    val creativeUrl: String,
)

data class PromoSettings(
    val show: Boolean,
    val enabled: Boolean,
    val refreshSeconds: Int,
    val retrySeconds: Int,
    val iconAfterLevel: Int,
    val closeDelaySeconds: Float,
    val maxFullscreenPerSession: Int,
    val experiment: Experiment?,
    val items: List<PromoItem>,
    /** Variant the server chose for this player, used when it names an existing variant (SRS FR-32). */
    val decisionVariant: String? = null,
    /** Server holds this player out: no promo (SRS FR-82). */
    val holdout: Boolean = false,
    /** Server asks the next launch to use the C# backend (SRS FR-74). */
    val legacyBackend: Boolean = false,
) {
    /** `show: true` with `enabled: false` means off (SRS FR-27). */
    val wantsPromo: Boolean get() = enabled && show && !holdout && items.isNotEmpty()
}
