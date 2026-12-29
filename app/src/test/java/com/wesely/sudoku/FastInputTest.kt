package com.wesely.sudoku

import com.wesely.sudoku.core.Difficulty
import com.wesely.sudoku.core.GameState
import com.wesely.sudoku.core.Puzzle
import com.wesely.sudoku.core.Variant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class FastInputTest {
    private val p = Puzzle.parse(
        Variant.CLASSIC,
        File("src/main/assets/puzzles/classic/${Difficulty.EASY.id}.txt").readLines().first(),
    )
    private val empties = (0 until p.cells).filter { p.givens[it] == 0 }
    private val given = (0 until p.cells).first { p.givens[it] != 0 }

    /** Empty cells whose answer is [d]. */
    private fun cellsFor(d: Int) = empties.filter { p.solution[it] == d }

    @Test
    fun offByDefaultDigitsFillTheSelectedCell() {
        val cell = empties.first()
        val g = GameState(p).tapCell(cell).tapDigit(p.solution[cell])
        assertEquals(p.solution[cell], g.values[cell])
        assertNull(g.activeDigit)
    }

    @Test
    fun theNumberStaysSelectedAndFillsEveryTappedCell() {
        val d = p.solution[empties.first()]
        val targets = cellsFor(d)
        var g = GameState(p, fastInput = true).tapDigit(d)
        assertEquals(d, g.activeDigit)
        for (cell in targets.dropLast(1)) {
            g = g.tapCell(cell)
            assertEquals(d, g.values[cell])
            assertEquals(d, g.activeDigit) // still selected
        }
        // Another number replaces it; tapping it again deselects.
        val other = (1..9).first { it != d }
        g = g.tapDigit(other)
        assertEquals(other, g.activeDigit)
        assertNull(g.tapDigit(other).activeDigit)
    }

    @Test
    fun tappingAFilledCellAgainClearsItAndGivensOnlySelect() {
        val cell = empties.first()
        val d = p.solution[cell]
        var g = GameState(p, fastInput = true).tapDigit(d).tapCell(cell)
        assertEquals(d, g.values[cell])
        g = g.tapCell(cell)
        assertEquals(0, g.values[cell])
        val atGiven = g.tapCell(given)
        assertEquals(p.givens[given], atGiven.values[given])
        assertEquals(given, atGiven.selected)
    }

    @Test
    fun notesModeTogglesNotes() {
        val cell = empties.first()
        var g = GameState(p, fastInput = true).toggleNotesMode().tapDigit(4).tapCell(cell)
        assertTrue(g.hasNote(cell, 4))
        assertEquals(0, g.values[cell])
        g = g.tapCell(cell)
        assertTrue(!g.hasNote(cell, 4))
    }

    @Test
    fun deselectedWhenAllOfTheNumberIsPlacedAndWhenTurnedOff() {
        val d = p.solution[empties.first()]
        var g = GameState(p, fastInput = true).tapDigit(d)
        for (cell in cellsFor(d)) g = g.tapCell(cell)
        assertEquals(0, g.remaining(d))
        assertNull(g.activeDigit)
        assertNull(GameState(p, fastInput = true).tapDigit(3).withFastInput(false).activeDigit)
        // The highlighted number follows the fast-input number.
        assertEquals(3, GameState(p, fastInput = true).tapDigit(3).tapCell(given).highlightedDigit)
    }

    @Test
    fun tappingTheActiveNumberAgainGoesBackToCellFirst() {
        val cell = empties.first()
        val other = empties[1]
        // Number first: 3 is active.
        var g = GameState(p, fastInput = true).tapDigit(3).tapCell(other)
        // Tap 3 again: nothing active and no cell selected.
        g = g.tapDigit(3)
        assertNull(g.activeDigit)
        assertNull(g.selected)
        // Now it works as without fast input: select a cell, then tap its number.
        g = g.tapCell(cell).tapDigit(p.solution[cell])
        assertEquals(p.solution[cell], g.values[cell])
        assertNull(g.activeDigit)
        assertEquals(cell, g.selected)
        // Tap the selected cell again to unselect it; the next number becomes active again.
        g = g.tapCell(cell)
        assertNull(g.selected)
        assertEquals(4, g.tapDigit(4).activeDigit)
    }
}
