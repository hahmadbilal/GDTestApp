package com.gamedistrict.promo.domain

/** Port of GDPromoRunner.NormalizeUrl: trims spaces and trailing slashes; only absolute http(s) URLs. */
object ServerUrl {
    fun normalize(url: String?): String? {
        if (url.isNullOrEmpty()) return null
        val trimmed = url.trim().trimEnd('/')
        return if (Sanitizer.isHttpUrl(trimmed)) trimmed else null
    }
}
