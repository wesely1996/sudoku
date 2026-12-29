package com.wesely.sudoku

import com.wesely.sudoku.core.Difficulty
import com.wesely.sudoku.core.GameState
import com.wesely.sudoku.core.Puzzle
import com.wesely.sudoku.core.Variant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Mistakes are moves that break a rule; a wrong number that breaks none stays hidden. */
class ConflictTest {
    private fun first(v: Variant, d: Difficulty = Difficulty.EASY) =
        Puzzle.parse(v, File("src/main/assets/puzzles/${v.id}/${d.id}.txt").readLines().first())

    /** An empty cell with a digit that breaks no rule but isn't the solution. */
    private fun quietWrong(p: Puzzle): Pair<Int, Int> {
        for (i in 0 until p.cells) {
            if (p.givens[i] != 0) continue
            val used = p.peers[i].map { p.givens[it] }.toSet()
            val d = (1..p.size).firstOrNull { it !in used && it != p.solution[i] } ?: continue
            return i to d
        }
        error("no such cell")
    }

    @Test
    fun aWrongNumberThatBreaksNoRuleIsNotAMistake() {
        val p = first(Variant.CLASSIC)
        val (cell, d) = quietWrong(p)
        val g = GameState(p).select(cell).input(d)
        assertTrue(g.isWrong(cell))
        assertFalse(g.isConflict(cell))
        assertEquals(0, g.mistakes)
        // The number pad doesn't give it away either: the placed number counts as placed.
        assertEquals(GameState(p).remaining(d) - 1, g.remaining(d))
    }

    @Test
    fun aRepeatInARowColumnOrBoxIsAMistakeAndMarksBothCells() {
        val p = first(Variant.CLASSIC)
        val cell = (0 until p.cells).first { p.givens[it] == 0 }
        val clash = p.peers[cell].first { p.givens[it] != 0 }
        val g = GameState(p).select(cell).input(p.givens[clash])
        assertEquals(1, g.mistakes)
        assertTrue(g.isConflict(cell))
        assertTrue(g.isConflict(clash))
        // Fixing it clears the conflict; the mistake stays counted.
        val fixed = g.input(p.solution[cell])
        assertFalse(fixed.isConflict(cell) || fixed.isConflict(clash))
        assertEquals(1, fixed.mistakes)
    }

    @Test
    fun diagonalsCountAsUnits() {
        // The top-left and bottom-right corners share only the diagonal.
        val empty = IntArray(81)
        fun corners(diagonals: Boolean) =
            GameState(Puzzle(9, empty, empty.copyOf(), diagonals = diagonals)).select(0).input(5).select(80).input(5)
        assertTrue(corners(diagonals = true).isConflict(80))
        assertFalse(corners(diagonals = false).isConflict(80))
    }

    @Test
    fun killerCagesRejectRepeatsAndImpossibleSums() {
        val p = first(Variant.KILLER, Difficulty.EXPERT) // no givens
        val cage = p.cages.first { it.cells.size >= 2 }
        val (a, b) = cage.cells.take(2)
        // Two equal digits in one cage: a mistake even when the cells don't share a row/column/box.
        var g = GameState(p).select(a).input(1).select(b).input(1)
        assertTrue(g.isConflict(b))
        assertEquals(1, g.mistakes)
        // A digit bigger than the whole cage sum can never fit.
        val tooBig = (1..9).firstOrNull { it > cage.sum - (cage.cells.size - 1) }
        if (tooBig != null) {
            g = GameState(p).select(a).input(tooBig)
            assertTrue(g.isConflict(a))
        }
        // The right digits break nothing.
        var ok = GameState(p)
        for (i in cage.cells) ok = ok.select(i).input(p.solution[i])
        assertTrue(cage.cells.none { ok.isConflict(it) })
        assertEquals(0, ok.mistakes)
    }
}
