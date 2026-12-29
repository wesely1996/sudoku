package com.wesely.sudoku.core

import java.time.LocalDate

/**
 * Star rating of a solved puzzle. Each star needs the ones before it:
 * 1 star  - solved,
 * 2 stars - no hints,
 * 3 stars - no hints and no mistakes,
 * 4 stars - no hints, no mistakes and under 5 minutes.
 */
object Stars {
    const val MAX = 4
    const val FAST_MS = 5 * 60_000L

    fun forResult(timeMs: Long, hints: Int, mistakes: Int): Int = when {
        hints > 0 -> 1
        mistakes > 0 -> 2
        timeMs >= FAST_MS -> 3
        else -> 4
    }
}

/** Each level can only be attempted (started) once per week. */
object Attempts {
    const val LOCK_DAYS = 7L

    /** The first day the level can be started again, or null when it is available today. */
    fun availableFrom(lastAttempt: LocalDate?, today: LocalDate): LocalDate? {
        val next = lastAttempt?.plusDays(LOCK_DAYS) ?: return null
        return if (today.isBefore(next)) next else null
    }
}

/** "03:07", or "1:00:05" from an hour on. */
fun formatTime(ms: Long): String {
    val total = ms / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%02d:%02d".format(m, s)
}
