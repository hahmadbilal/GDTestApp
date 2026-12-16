package com.gamedistrict.promo.model

/** Outcome of one HTTP call. Mirrors HttpResult.cs. [status] is 0 when no HTTP answer arrived. */
data class HttpResult(val ok: Boolean, val status: Int, val body: String? = null, val error: String? = null) {
    /** A 4xx other than 408/429 fails the same way on every retry (SRS FR-17). */
    val isPermanentFailure: Boolean get() = status in 400..499 && status != 408 && status != 429
}
