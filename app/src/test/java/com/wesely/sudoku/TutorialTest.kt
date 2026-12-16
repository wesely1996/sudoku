package com.wesely.sudoku

import com.wesely.sudoku.core.Difficulty
import com.wesely.sudoku.core.GameState
import com.wesely.sudoku.core.Puzzle
import com.wesely.sudoku.core.PuzzleSource
import com.wesely.sudoku.core.Task
import com.wesely.sudoku.core.Tutorials
import com.wesely.sudoku.core.Variant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class TutorialTest {
    private val source = PuzzleSource { v, d ->
        File("src/main/assets/puzzles/${v.id}/${d.id}.txt").readLines().filter { it.isNotBlank() }.map { Puzzle.parse(v, it) }
    }

    private fun candidates(g: GameState, i: Int): Set<Int> {
        val used = g.puzzle.peers[i].map { g.values[it] }.toSet()
        return (1..g.puzzle.size).filter { it !in used }.toSet()
    }

    @Test
    fun everyLessonOfEveryVariantIsSound() {
        for (v in Variant.entries) {
            val lessons = Tutorials.lessons(v, source)
            assertTrue("$v has lessons", lessons.size >= 4)
            for (lesson in lessons) {
                assertTrue("$v ${lesson.title} has steps", lesson.steps.isNotEmpty())
                for (step in lesson.steps) {
                    assertTrue(step.text.isNotBlank())
                    val g = step.board
                    when (val task = step.task) {
                        is Task.Fill -> {
                            g!!
                            assertEquals("$v ${lesson.title}: cell must be empty", 0, g.values[task.cell])
                            assertEquals("$v ${lesson.title}: answer", g.puzzle.solution[task.cell], task.digit)
                            val cands = candidates(g, task.cell)
                            assertTrue("$v ${lesson.title}: answer is a candidate", task.digit in cands)
                            // Deducible: single candidate, the only place in a unit, or (killer) a cage/45 rule.
                            val onlyPlace = g.puzzle.units.any { u ->
                                task.cell in u && u.filter { g.values[it] == 0 && task.digit in candidates(g, it) } == listOf(task.cell)
                            }
                            assertTrue("$v ${lesson.title}: deducible", cands.size == 1 || onlyPlace || v == Variant.KILLER)
                        }
                        is Task.Tap -> {
                            assertTrue(task.cells.isNotEmpty())
                            if (g != null) assertTrue(task.cells.all { it in 0 until g.puzzle.cells })
                        }
                        null -> Unit
                    }
                }
            }
        }
    }

    @Test
    fun leftoversReallyHoldTheSameNumbers() {
        val lesson = Tutorials.lessons(Variant.JIGSAW, source).first { it.title == "The law of leftovers" }
        val tap = lesson.steps.last()
        val task = tap.task as Task.Tap
        val solution = tap.board!!.puzzle.solution
        val inside = tap.highlight.map { solution[it] }.sorted()
        val outside = task.cells.map { solution[it] }.sorted()
        assertEquals(inside, outside)
    }

    @Test
    fun the45RuleAddsUp() {
        val lesson = Tutorials.lessons(Variant.KILLER, source).first { it.title == "The 45 rule" }
        val step = lesson.steps.last()
        val task = step.task as Task.Fill
        val p = step.board!!.puzzle
        val box = (0 until 81).filter { p.regions[it] == p.regions[task.cell] }
        val inside = p.cages.filter { c -> c.cells.all { it in box } }
        assertEquals(45 - inside.sumOf { it.sum }, task.digit)
        assertTrue(inside.none { task.cell in it.cells })
    }
}
