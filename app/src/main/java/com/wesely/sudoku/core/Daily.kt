package com.wesely.sudoku.core

import java.time.LocalDate
import kotlin.random.Random

/**
 * The daily challenge. The date seeds everything, so it works offline and stays the same all day.
 *
 * Which variant and difficulty it is follows the player's habits ([weights]): the more levels
 * someone starts in a variant and difficulty, the likelier the daily lands there, with the
 * neighbouring difficulties next. Variants they don't play only come up as Easy or Medium.
 * The puzzle itself is picked from the bundled pack and scrambled with a rotation/reflection of
 * the whole grid (regions, cages and diagonals move along) and, except for killer, a
 * relabelling of the digits.
 */
object Daily {
    data class Pick(val variant: Variant, val difficulty: Difficulty) {
        /** "classic:medium", used to store the pick. */
        val key: String get() = "${variant.id}:${difficulty.id}"

        companion object {
            fun fromKey(key: String): Pick? = runCatching {
                val (v, d) = key.split(':')
                Pick(Variant.entries.first { it.id == v }, Difficulty.fromId(d))
            }.getOrNull()
        }
    }

    /** All variant/difficulty combinations, in a fixed order for the weighted draw. */
    val allPicks: List<Pick> = Variant.entries.flatMap { v -> Difficulty.entries.map { Pick(v, it) } }

    /** How much a played difficulty adds to difficulties 0, 1, 2 and 3 steps away. */
    private val SPREAD = doubleArrayOf(1.0, 0.4, 0.1, 0.03)

    /** Share of all play given to each variant the player hasn't tried (split over Easy and Medium). */
    private const val UNPLAYED_SHARE = 0.05

    private fun rng(date: LocalDate) = Random(date.toEpochDay() * 7_919L + 104_729L)

    /**
     * Daily weights from how many levels the player started per variant and difficulty.
     * A brand-new player gets the same weight on Easy and Medium of every variant.
     * Variants outside [available] (locked premium variants) never come up.
     */
    fun weights(played: Map<Pick, Int>, available: Set<Variant> = Variant.entries.toSet()): Map<Pick, Double> {
        val total = played.filterKeys { it.variant in available }.values.sum().toDouble()
        val unplayed = maxOf(0.5, UNPLAYED_SHARE * total) / 2
        val weights = LinkedHashMap<Pick, Double>()
        for (v in Variant.entries) {
            val counts = Difficulty.entries.map { played[Pick(v, it)] ?: 0 }
            for (d in Difficulty.entries) {
                weights[Pick(v, d)] = if (v !in available) {
                    0.0
                } else if (counts.sum() > 0) {
                    Difficulty.entries.sumOf { other ->
                        counts[other.ordinal] * SPREAD[kotlin.math.abs(other.ordinal - d.ordinal)]
                    }
                } else if (d == Difficulty.EASY || d == Difficulty.MEDIUM) {
                    unplayed
                } else {
                    0.0
                }
            }
        }
        return weights
    }

    /** Draws the daily's variant and difficulty for [date] from [weights]; deterministic. */
    fun pick(date: LocalDate, weights: Map<Pick, Double>): Pick {
        val total = allPicks.sumOf { weights[it] ?: 0.0 }
        var r = rng(date).nextDouble() * total
        for (p in allPicks) {
            r -= weights[p] ?: 0.0
            if (r < 0) return p
        }
        return allPicks.last { (weights[it] ?: 0.0) > 0 }
    }

    /** The pick of version 1.2.0 (same for everyone); used for days before picks were stored. */
    fun uniformPick(date: LocalDate): Pick {
        val rng = rng(date)
        val variant = Variant.entries[rng.nextInt(Variant.entries.size)]
        val difficulty = Difficulty.entries[rng.nextInt(Difficulty.entries.size)]
        return Pick(variant, difficulty)
    }

    fun puzzleFor(date: LocalDate, pack: List<Puzzle>, variant: Variant): Puzzle {
        val rng = rng(date)
        rng.nextInt(); rng.nextInt() // kept so each day's puzzle stays the same as in 1.2.0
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
