package com.wesely.sudoku

import com.wesely.sudoku.core.Attempts
import com.wesely.sudoku.core.Daily
import com.wesely.sudoku.core.Difficulty
import com.wesely.sudoku.core.GameState
import com.wesely.sudoku.core.Grid
import com.wesely.sudoku.core.Puzzle
import com.wesely.sudoku.core.Stars
import com.wesely.sudoku.core.Version
import com.wesely.sudoku.core.formatTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class CoreTest {
    private fun pack(d: Difficulty): List<Puzzle> =
        File("src/main/assets/puzzles/${d.id}.txt").readLines().filter { it.isNotBlank() }.map(Puzzle::parse)

    @Test
    fun packsHaveThousandValidUniquePuzzlesEach() {
        val seen = HashSet<String>()
        for (d in Difficulty.entries) {
            val puzzles = pack(d)
            assertEquals(1000, puzzles.size)
            for (p in puzzles) {
                assertTrue(Grid.isValidSolution(p.solution))
                for (i in 0 until 81) {
                    if (p.givens[i] != 0) assertEquals(p.solution[i], p.givens[i])
                }
                assertTrue(seen.add(p.givens.joinToString("")))
            }
        }
    }

    @Test
    fun dailyIsDeterministicAndValid() {
        val date = LocalDate.of(2026, 12, 12)
        val p = pack(Daily.difficultyFor(date))
        val a = Daily.puzzleFor(date, p)
        val b = Daily.puzzleFor(date, p)
        assertEquals(a.givens.toList(), b.givens.toList())
        assertTrue(Grid.isValidSolution(a.solution))
        for (i in 0 until 81) if (a.givens[i] != 0) assertEquals(a.solution[i], a.givens[i])
        val next = Daily.puzzleFor(date.plusDays(7), p)
        assertNotEquals(a.givens.toList(), next.givens.toList())
    }

    @Test
    fun gameplayFlow() {
        val p = pack(Difficulty.EASY).first()
        val empty = (0 until 81).first { p.givens[it] == 0 }
        var g = GameState(p).select(empty)
        val wrong = (1..9).first { it != p.solution[empty] }
        g = g.input(wrong)
        assertEquals(1, g.mistakes)
        assertTrue(g.isWrong(empty))
        g = g.undo()
        assertEquals(0, g.values[empty])
        assertEquals(1, g.mistakes)
        g = g.toggleNotesMode().input(3).input(5)
        assertTrue(g.hasNote(empty, 3) && g.hasNote(empty, 5))
        g = g.toggleNotesMode().input(p.solution[empty])
        assertEquals(0, g.notes[empty])
        // Solve the rest with hints.
        while (!g.isSolved) g = g.hint()
        assertTrue(g.isSolved)
        assertFalse(g.isLocked(empty))
    }

    @Test
    fun givensCannotBeChanged() {
        val p = pack(Difficulty.EASY).first()
        val given = (0 until 81).first { p.givens[it] != 0 }
        val g = GameState(p).select(given)
        assertEquals(g.values, g.input(if (p.givens[given] == 1) 2 else 1).values)
    }

    @Test
    fun versions() {
        assertTrue(Version.isNewer("v1.0.12", "1.0.9"))
        assertTrue(Version.isNewer("1.1.0", "1.0.99-dev"))
        assertFalse(Version.isNewer("v1.0.9", "1.0.9"))
        assertFalse(Version.isNewer("1.0.8", "1.0.9"))
        assertEquals("03:07", formatTime(187_000))
        assertEquals("1:00:05", formatTime(3_605_000))
    }

    @Test
    fun starsBuildOnEachOther() {
        val fast = 4 * 60_000L
        val slow = 12 * 60_000L
        assertEquals(4, Stars.forResult(fast, hints = 0, mistakes = 0))
        assertEquals(3, Stars.forResult(slow, hints = 0, mistakes = 0))
        assertEquals(3, Stars.forResult(Stars.FAST_MS, hints = 0, mistakes = 0))
        assertEquals(2, Stars.forResult(fast, hints = 0, mistakes = 1))
        assertEquals(1, Stars.forResult(fast, hints = 1, mistakes = 0))
        assertEquals(1, Stars.forResult(slow, hints = 2, mistakes = 3))
    }

    @Test
    fun levelsLockForAWeekAfterAnAttempt() {
        val start = LocalDate.of(2026, 12, 13)
        assertNull(Attempts.availableFrom(null, start))
        assertEquals(start.plusDays(7), Attempts.availableFrom(start, start))
        assertEquals(start.plusDays(7), Attempts.availableFrom(start, start.plusDays(6)))
        assertNull(Attempts.availableFrom(start, start.plusDays(7)))
    }

    @Test
    fun mistakesCountEvenWhenHidden() {
        val p = pack(Difficulty.EASY).first()
        val empty = (0 until 81).first { p.givens[it] == 0 }
        val wrong = (1..9).first { it != p.solution[empty] }
        val g = GameState(p, revealMistakes = false).select(empty).input(wrong)
        assertEquals(1, g.mistakes)
    }
}
