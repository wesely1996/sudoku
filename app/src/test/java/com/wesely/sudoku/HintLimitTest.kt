package com.wesely.sudoku

import com.wesely.sudoku.core.Difficulty
import com.wesely.sudoku.core.GameState
import com.wesely.sudoku.core.Hints
import com.wesely.sudoku.core.Puzzle
import com.wesely.sudoku.core.Variant
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class HintLimitTest {
    @Test
    fun hintsStopAtTheLimit() {
        val p = Puzzle.parse(Variant.CLASSIC, File("src/main/assets/puzzles/classic/${Difficulty.EASY.id}.txt").readLines().first())
        assertEquals(listOf(7, 5, 3, 1), Difficulty.entries.map { Hints.perGame(it) })
        val limit = Hints.perGame(Difficulty.HARD)
        var g = GameState(p, hintLimit = limit)
        repeat(limit) { g = g.hint() }
        assertEquals(limit, g.hints)
        assertEquals(0, g.hintsLeft)
        val filled = g.values.count { it != 0 }
        g = g.hint()
        assertEquals(limit, g.hints)
        assertEquals(filled, g.values.count { it != 0 })
    }
}
