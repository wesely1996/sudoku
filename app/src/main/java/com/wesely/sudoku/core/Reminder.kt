package com.wesely.sudoku.core

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** The daily challenge reminder: when it fires and what it says. Pure logic, see reminder/ for Android. */
object Reminder {
    /** Default time of day, in minutes after midnight (9:00). */
    const val DEFAULT_MINUTE = 9 * 60

    fun timeOf(minuteOfDay: Int): LocalTime = LocalTime.of(minuteOfDay / 60 % 24, minuteOfDay % 60)

    /** The next time the reminder fires after [now]: today at [minuteOfDay], or tomorrow if that has passed. */
    fun next(now: LocalDateTime, minuteOfDay: Int): LocalDateTime {
        val today = now.toLocalDate().atTime(timeOf(minuteOfDay))
        return if (today.isAfter(now)) today else today.plusDays(1)
    }

    /** "09:00" for Settings. */
    fun label(minuteOfDay: Int): String = "%02d:%02d".format(minuteOfDay / 60 % 24, minuteOfDay % 60)

    /** Notification text, or null when today's daily is already solved (no reminder then). */
    fun message(today: LocalDate, pick: Daily.Pick, solvedToday: Boolean, streak: Int): String? {
        if (solvedToday) return null
        val what = "${pick.variant.displayName} · ${pick.difficulty.label}"
        return if (streak > 0) {
            "Today's puzzle: $what. Keep your $streak-day streak going!"
        } else {
            "Today's puzzle: $what. A new one every day."
        }
    }
}
