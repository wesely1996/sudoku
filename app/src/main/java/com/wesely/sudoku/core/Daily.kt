package com.wesely.sudoku.core

import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.random.Random

/**
 * The daily challenge is picked from the bundled packs and then scrambled with
 * Sudoku-preserving transformations (digit relabelling, row/column swaps inside
 * bands and stacks, band/stack swaps and transposition). Everything is seeded by
 * the date, so every player gets the same puzzle on the same day, fully offline,
 * and it never looks like one of the numbered levels.
 */
object Daily {
    fun difficultyFor(date: LocalDate): Difficulty = when (date.dayOfWeek) {
        DayOfWeek.MONDAY -> Difficulty.EASY
        DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY, DayOfWeek.SUNDAY -> Difficulty.MEDIUM
        DayOfWeek.THURSDAY, DayOfWeek.FRIDAY -> Difficulty.HARD
        DayOfWeek.SATURDAY -> Difficulty.EXPERT
        null -> Difficulty.MEDIUM
    }

    fun puzzleFor(date: LocalDate, pack: List<Puzzle>): Puzzle {
        val rng = Random(date.toEpochDay() * 7_919L + 104_729L)
        val base = pack[rng.nextInt(pack.size)]
        return transform(base, rng)
    }

    fun transform(p: Puzzle, rng: Random): Puzzle {
        val digits = (1..9).shuffled(rng)
        val rows = permutation(rng)
        val cols = permutation(rng)
        val transpose = rng.nextBoolean()
        fun map(src: IntArray) = IntArray(81) { i ->
            var r = rows[i / 9]
            var c = cols[i % 9]
            if (transpose) r = c.also { c = r }
            val v = src[r * 9 + c]
            if (v == 0) 0 else digits[v - 1]
        }
        return Puzzle(map(p.givens), map(p.solution))
    }

    /** Random permutation of 0..8 that keeps rows inside their bands. */
    private fun permutation(rng: Random): IntArray {
        val bands = (0..2).shuffled(rng)
        return bands.flatMap { b -> (0..2).shuffled(rng).map { b * 3 + it } }.toIntArray()
    }
}
