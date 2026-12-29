package com.wesely.sudoku

import com.wesely.sudoku.core.Daily
import com.wesely.sudoku.core.Difficulty
import com.wesely.sudoku.core.Puzzle
import com.wesely.sudoku.core.Stars
import com.wesely.sudoku.core.Tutorials
import com.wesely.sudoku.core.Variant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class MiniTest {
    private fun pack(d: Difficulty) =
        File("src/main/assets/puzzles/mini/${d.id}.txt").readLines().map { Puzzle.parse(Variant.MINI, it) }

    @Test
    fun miniIsSixBySixWithTwoByThreeBoxes() {
        val p = pack(Difficulty.EASY).first()
        assertEquals(6, p.size)
        // Box of the top-left cell: rows 1-2, columns 1-3.
        val box = (0 until 36).filter { p.regions[it] == p.regions[0] }
        assertEquals(listOf(0, 1, 2, 6, 7, 8), box)
        assertTrue(p.isValidSolution())
    }

    @Test
    fun difficultiesGetFewerClues() {
        fun clues(d: Difficulty) = pack(d).map { p -> p.givens.count { it != 0 } }
        assertTrue(clues(Difficulty.EASY).all { it in 18..20 })
        assertTrue(clues(Difficulty.MEDIUM).all { it in 14..16 })
        assertTrue(clues(Difficulty.HARD).average() < 14)
        assertTrue(clues(Difficulty.EXPERT).average() < 14)
        for (d in Difficulty.entries) assertEquals(1000, pack(d).map { it.givens.toList() }.toSet().size)
    }

    @Test
    fun miniHasLessonsStarsAndADailyShare() {
        val lessons = Tutorials.lessons(Variant.MINI) { v, d ->
            File("src/main/assets/puzzles/${v.id}/${d.id}.txt").readLines().map { Puzzle.parse(v, it) }
        }
        assertEquals(5, lessons.size)
        assertEquals(listOf(2, 3, 4, 5), Difficulty.entries.map { Stars.fastMinutes(Variant.MINI, it) })
        // New players can get a Mini daily (Easy or Medium only).
        val w = Daily.weights(emptyMap())
        assertTrue(w.getValue(Daily.Pick(Variant.MINI, Difficulty.EASY)) > 0)
        assertEquals(0.0, w.getValue(Daily.Pick(Variant.MINI, Difficulty.HARD)), 0.0)
        // Days before stored picks keep their 1.2.0 pick, which never was Mini.
        val start = LocalDate.of(2026, 1, 1)
        repeat(400) { assertNotEquals(Variant.MINI, Daily.uniformPick(start.plusDays(it.toLong())).variant) }
        // A Mini daily stays a valid 6×6 puzzle after its rotation and relabelling.
        val daily = Daily.puzzleFor(start, pack(Difficulty.EASY), Variant.MINI)
        assertTrue(daily.isValidSolution())
        assertTrue(daily.givens.indices.all { daily.givens[it] == 0 || daily.givens[it] == daily.solution[it] })
    }
}
