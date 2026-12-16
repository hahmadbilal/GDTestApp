package com.gamedistrict.promo.domain

/**
 * SRS FR-55: a new session starts at launch and on return to foreground after more than [gapMs] in
 * background. Uses the monotonic clock of [MainQueue], so wall-clock changes never start one.
 */
class SessionTracker(private val gapMs: Long = 30L * 60 * 1000) {
    private var backgroundAt: Long? = null

    fun onBackground(nowMillis: Long) { if (backgroundAt == null) backgroundAt = nowMillis }

    /** True when this return to foreground starts a new session. */
    fun onForeground(nowMillis: Long): Boolean {
        val at = backgroundAt ?: return false
        backgroundAt = null
        return nowMillis - at > gapMs
    }

    val inBackground: Boolean get() = backgroundAt != null
}
