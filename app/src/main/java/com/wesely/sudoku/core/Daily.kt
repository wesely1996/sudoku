package com.wesely.sudoku.core

import java.time.LocalDate
import kotlin.random.Random

/**
 * One daily challenge for everyone: the date picks a random variant, difficulty and puzzle
 * from the bundled packs, then scrambles it with a rotation/reflection of the whole grid
 * (regions, cages and diagonals move along) and, except for killer, a relabelling of the
 * digits. Everything is seeded by the date, so every player gets the same puzzle, offline.
 */
object Daily {
    data class Pick(val variant: Variant, val difficulty: Difficulty)

    private fun rng(date: LocalDate) = Random(date.toEpochDay() * 7_919L + 104_729L)

    fun pick(date: LocalDate): Pick {
        val rng = rng(date)
        val variant = Variant.entries[rng.nextInt(Variant.entries.size)]
        val difficulty = Difficulty.entries[rng.nextInt(Difficulty.entries.size)]
        return Pick(variant, difficulty)
    }

    fun puzzleFor(date: LocalDate, pack: List<Puzzle>, variant: Variant): Puzzle {
        val rng = rng(date)
        rng.nextInt(); rng.nextInt() // the variant and difficulty draws of pick()
        val base = pack[rng.nextInt(pack.size)]
        return transform(base, rng, relabel = variant != Variant.KILLER)
    }

    /** Applies one of the 8 symmetries of the square and an optional digit relabelling. */
    fun transform(p: Puzzle, rng: Random, relabel: Boolean): Puzzle {
        val n = p.size
        val op = rng.nextInt(8)
        val digits = if (relabel) (1..n).shuffled(rng) else (1..n).toList()
        fun target(i: Int): Int {
            val r = i / n
            val c = i % n
            val (r2, c2) = when (op) {
                0 -> r to c
                1 -> c to n - 1 - r
                2 -> n - 1 - r to n - 1 - c
                3 -> n - 1 - c to r
                4 -> r to n - 1 - c
                5 -> n - 1 - r to c
                6 -> c to r
                else -> n - 1 - c to n - 1 - r
            }
            return r2 * n + c2
        }
        fun moveDigits(src: IntArray) = IntArray(p.cells).also { out ->
            for (i in 0 until p.cells) out[target(i)] = if (src[i] == 0) 0 else digits[src[i] - 1]
        }
        fun moveIds(src: IntArray) = IntArray(p.cells).also { out -> for (i in 0 until p.cells) out[target(i)] = src[i] }
        return p.copy(
            givens = moveDigits(p.givens),
            solution = moveDigits(p.solution),
            regions = moveIds(p.regions),
            cageOf = p.cageOf?.let(::moveIds),
        )
    }
}
