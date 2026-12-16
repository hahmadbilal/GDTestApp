package com.gamedistrict.promo.domain

import kotlin.math.max
import kotlin.math.min

/** Port of Backoff.cs. Jitter 0.8–1.2 spreads retries so an outage does not end in every player retrying at once. */
object Backoff {
    fun delaySeconds(baseSeconds: Double, failures: Int, maxSeconds: Double, random: () -> Double): Double {
        val exponent = min(max(failures - 1, 0), 10)
        val delay = min(baseSeconds * (1 shl exponent), maxSeconds)
        return max(1.0, delay * (0.8 + 0.4 * random()))
    }
}
