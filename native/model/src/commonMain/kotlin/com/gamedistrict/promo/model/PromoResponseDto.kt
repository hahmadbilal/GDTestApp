package com.gamedistrict.promo.model

/**
 * Raw wire shape of the /v1/promo answer before sanitizing. Mirrors PromoResponseDto.cs:
 * the default values are the ones the C# field initializers give when a key is missing.
 */
data class PromoResponseDto(
    val schemaVersion: Long = 1,
    val show: Boolean = false,
    val refreshSeconds: Long = -1,
    val retrySeconds: Long = -1,
    val config: ConfigDto? = null,
    val items: List<ItemDto?>? = null,
    val decision: DecisionDto? = null,
    val legacyBackend: Boolean = false,
)

/** Server decision for this player (SRS FR-32, FR-82). */
data class DecisionDto(val variant: String? = null, val holdout: Boolean = false)

data class ConfigDto(
    val enabled: Boolean = true,
    val iconAfterLevel: Long = 0,
    val closeDelaySeconds: Double = -1.0,
    val maxFullscreenPerSession: Long = -1,
    val experiment: ExperimentDto? = null,
)

data class ExperimentDto(val id: String? = null, val variants: List<VariantDto?>? = null)

data class VariantDto(val name: String? = null, val weight: Long = 0, val iconPosition: String? = null)

data class ItemDto(
    val id: Long = 0,
    val name: String? = null,
    val storeId: String? = null,
    val storeUrl: String? = null,
    val appStoreId: Long = 0,
    val iconUrl: String? = null,
    val format: String? = null,
    val creatives: List<CreativeDto?>? = null,
)

data class CreativeDto(val url: String? = null, val kind: String? = null)
