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
) {
    /** `show: true` with `enabled: false` means off (SRS FR-27). */
    val wantsPromo: Boolean get() = enabled && show && items.isNotEmpty()
}
