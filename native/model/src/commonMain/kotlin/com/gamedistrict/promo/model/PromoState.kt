package com.gamedistrict.promo.model

/** What the host should render now. Sent across the Unity bridge as JSON (see PromoStateJson). */
data class PromoState(
    val iconVisible: Boolean,
    val item: PromoItem?,
    val iconPosition: IconPosition,
    val experimentId: String,
    val variant: String,
    val closeDelaySeconds: Float,
    val lastError: String?,
) {
    companion object {
        val EMPTY = PromoState(false, null, IconPosition.TopRight, "", "", 3f, null)
    }
}
