package com.gamedistrict.promo.domain

import com.gamedistrict.promo.model.HttpResult

/** Port of ErrorReasons.cs: the `reason` of an error event for a failed fetch (SRS FR-55). */
object ErrorReasons {
    const val NO_REQUEST = "no_request"
    const val TIMEOUT = "timeout"
    const val OFFLINE = "offline"
    const val BAD_ANSWER = "bad_answer"
    const val MISSING_IMAGES = "missing_images"

    fun forFetch(result: HttpResult?): String? {
        if (result == null) return NO_REQUEST
        if (result.ok) return null
        if (result.status == 200) return BAD_ANSWER
        if (result.status > 0) return "http_${result.status}"
        val error = result.error ?: ""
        return if (error.contains("timeout", ignoreCase = true) || error.contains("timed out", ignoreCase = true)) TIMEOUT else OFFLINE
    }
}
