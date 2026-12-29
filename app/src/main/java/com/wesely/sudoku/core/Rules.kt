package com.wesely.sudoku.core

import java.time.LocalDate

/**
 * Star rating of a solved puzzle. Each star needs the ones before it:
 * 1 star  - solved,
 * 2 stars - no hints,
 * 3 stars - no hints and no mistakes,
 * 4 stars - no hints, no mistakes and under the variant and difficulty's time ([fastMs]).
 */
object Stars {
    const val MAX = 4

    /**
     * Time limit in minutes for the 4th star, per variant (rows) and difficulty (Easy, Medium,
     * Hard, Expert), set near the fastest quarter of published solve times.
     */
    private val FAST_MINUTES = mapOf(
        Variant.CLASSIC to intArrayOf(5, 7, 10, 15),
        Variant.DIAGONAL to intArrayOf(6, 8, 12, 17),
        Variant.KILLER to intArrayOf(12, 15, 20, 30),
        Variant.JIGSAW to intArrayOf(12, 16, 22, 30),
        Variant.MINI to intArrayOf(2, 3, 4, 5),
    )

    fun fastMinutes(v: Variant, d: Difficulty): Int = FAST_MINUTES.getValue(v)[d.ordinal]

    /** The 4th star needs a time below this. */
    fun fastMs(v: Variant, d: Difficulty): Long = fastMinutes(v, d) * 60_000L

    fun forResult(timeMs: Long, hints: Int, mistakes: Int, v: Variant, d: Difficulty): Int = when {
        hints > 0 -> 1
        mistakes > 0 -> 2
        timeMs >= fastMs(v, d) -> 3
        else -> 4
    }
}

/** Hints are limited per game, fewer on harder difficulties: Easy 7, Medium 5, Hard 3, Expert 1. */
object Hints {
    fun perGame(d: Difficulty): Int = when (d) {
        Difficulty.EASY -> 7
        Difficulty.MEDIUM -> 5
        Difficulty.HARD -> 3
        Difficulty.EXPERT -> 1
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

/** The rules of each variant, shown by the info button during a game. */
object VariantRules {
    /** What every row, column and box (or region) of [v] must hold. */
    fun rules(v: Variant): List<String> = when (v) {
        Variant.CLASSIC -> listOf(
            "Fill every row, column and 3×3 box with the numbers 1–9.",
            "Each number appears exactly once in every row, column and box.",
        )
        Variant.MINI -> listOf(
            "Fill every row, column and box with the numbers 1–6.",
            "The boxes are 2 rows by 3 columns, outlined by the thick lines.",
            "Each number appears exactly once in every row, column and box.",
        )
        Variant.JIGSAW -> listOf(
            "Fill every row, column and region of the 12×12 grid with the numbers 1–12.",
            "The regions are the irregular shapes outlined by the thick lines; each has 12 cells.",
            "Each number appears exactly once in every row, column and region.",
        )
        Variant.KILLER -> listOf(
            "Fill every row, column and 3×3 box with the numbers 1–9, each exactly once.",
            "The dashed cages show a sum in their corner: the numbers in a cage add up to it.",
            "A number can't repeat inside a cage.",
        )
        Variant.DIAGONAL -> listOf(
            "Fill every row, column and 3×3 box with the numbers 1–9, each exactly once.",
            "Both shaded diagonals also hold 1–9 exactly once.",
        )
    }

    /** How mistakes and stars work, with the 4th-star time for [v] and [d]. */
    fun scoring(v: Variant, d: Difficulty): List<String> = listOf(
        "A mistake is a number that breaks a rule. It's marked in red if Show mistakes is on.",
        "You have ${Hints.perGame(d)} ${if (Hints.perGame(d) == 1) "hint" else "hints"} in this game " +
            "(Easy 7, Medium 5, Hard 3, Expert 1). A hint fills the selected cell, or the first wrong or empty one.",
        "Stars: 1 for solving, 2 without hints, 3 also without mistakes, " +
            "4 also in under ${Stars.fastMinutes(v, d)} minutes on ${v.displayName} ${d.label}.",
    )
}
