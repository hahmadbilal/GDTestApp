package com.gamedistrict.promo.domain

import com.gamedistrict.promo.model.ConfigDto
import com.gamedistrict.promo.model.CreativeDto
import com.gamedistrict.promo.model.Experiment
import com.gamedistrict.promo.model.ExperimentDto
import com.gamedistrict.promo.model.IconPosition
import com.gamedistrict.promo.model.ItemDto
import com.gamedistrict.promo.model.PromoItem
import com.gamedistrict.promo.model.PromoResponseDto
import com.gamedistrict.promo.model.PromoSettings
import com.gamedistrict.promo.model.Variant

/** Port of ResponseParser.Sanitize (C#): same defaults, clamps and item rules. SRS FR-22–FR-28. */
object Sanitizer {
    const val DEFAULT_REFRESH_SECONDS = 300
    const val DEFAULT_RETRY_SECONDS = 60
    const val DEFAULT_CLOSE_DELAY_SECONDS = 3f
    const val DEFAULT_MAX_FULLSCREEN_PER_SESSION = 1
    const val MAX_ITEMS = 20
    /** The only item format this client renders (SRS FR-84; design §5). */
    const val FORMAT_ICON_FULLSCREEN = "icon_fullscreen"
    private const val MAX_URL_LENGTH = 2048
    private const val PLAY_WEB_PREFIX = "https://play.google.com/"

    fun sanitize(dto: PromoResponseDto): PromoSettings {
        val config = dto.config ?: ConfigDto()
        val items = ArrayList<PromoItem>()
        for (item in dto.items.orEmpty()) {
            val valid = sanitizeItem(item) ?: continue
            items += valid
            if (items.size >= MAX_ITEMS) break
        }
        return PromoSettings(
            show = dto.show,
            enabled = config.enabled,
            refreshSeconds = if (dto.refreshSeconds < 0) DEFAULT_REFRESH_SECONDS else dto.refreshSeconds.coerceIn(30, 86_400).toInt(),
            retrySeconds = if (dto.retrySeconds < 0) DEFAULT_RETRY_SECONDS else dto.retrySeconds.coerceIn(10, 3_600).toInt(),
            iconAfterLevel = config.iconAfterLevel.coerceIn(0, Int.MAX_VALUE.toLong()).toInt(),
            closeDelaySeconds = if (config.closeDelaySeconds < 0 || config.closeDelaySeconds.isNaN()) DEFAULT_CLOSE_DELAY_SECONDS
                else minOf(config.closeDelaySeconds, 30.0).toFloat(),
            maxFullscreenPerSession = if (config.maxFullscreenPerSession < 0) DEFAULT_MAX_FULLSCREEN_PER_SESSION
                else minOf(config.maxFullscreenPerSession, 100L).toInt(),
            experiment = sanitizeExperiment(config.experiment),
            items = items,
            decisionVariant = dto.decision?.variant?.takeIf { it.isNotEmpty() },
            holdout = dto.decision?.holdout ?: false,
            legacyBackend = dto.legacyBackend,
        )
    }

    private fun sanitizeExperiment(dto: ExperimentDto?): Experiment? {
        val id = dto?.id
        val dtoVariants = dto?.variants
        if (id.isNullOrEmpty() || dtoVariants == null) return null
        val names = HashSet<String>()
        val variants = dtoVariants.mapNotNull { v ->
            val name = v?.name
            if (v == null || name.isNullOrEmpty() || v.weight <= 0 || !names.add(name)) null
            else Variant(name, v.weight.coerceAtMost(Int.MAX_VALUE.toLong()).toInt(), parsePosition(v.iconPosition))
        }
        return if (variants.isEmpty()) null else Experiment(id, variants)
    }

    private fun sanitizeItem(dto: ItemDto?): PromoItem? {
        if (dto == null || !PackageNames.isValid(dto.storeId) || !isHttpUrl(dto.iconUrl)) return null
        if (dto.format != null && dto.format != FORMAT_ICON_FULLSCREEN) return null
        val creative = dto.creatives.orEmpty().firstOrNull { it.isUsableStill() } ?: return null
        return PromoItem(
            id = dto.id,
            name = dto.name ?: "",
            storeId = dto.storeId!!,
            storeUrl = dto.storeUrl?.takeIf { it.startsWith(PLAY_WEB_PREFIX) },
            appStoreId = if (dto.appStoreId > 0) dto.appStoreId else 0,
            iconUrl = dto.iconUrl!!,
            creativeUrl = creative.url!!,
        )
    }

    private fun CreativeDto?.isUsableStill(): Boolean =
        this != null && isHttpUrl(url) && (kind.isNullOrEmpty() || kind.equals("still", ignoreCase = true))

    fun parsePosition(value: String?): IconPosition = when ((value ?: "").trim().lowercase()) {
        "top_left" -> IconPosition.TopLeft
        "bottom_right" -> IconPosition.BottomRight
        "bottom_left" -> IconPosition.BottomLeft
        else -> IconPosition.TopRight
    }

    /**
     * Absolute http(s) URL with a host, at most 2048 chars. Matches what C#'s
     * Uri.TryCreate(Absolute) + scheme check accepts for the URLs the server sends.
     */
    fun isHttpUrl(url: String?): Boolean {
        if (url.isNullOrEmpty() || url.length > MAX_URL_LENGTH) return false
        val rest = when {
            url.startsWith("https://", ignoreCase = true) -> url.substring(8)
            url.startsWith("http://", ignoreCase = true) -> url.substring(7)
            else -> return false
        }
        if (url.any { it.isWhitespace() || it.code < 0x20 }) return false
        val host = rest.substringBefore('/').substringBefore('?').substringBefore('#').substringAfterLast('@').substringBefore(':')
        return host.isNotEmpty()
    }
}
