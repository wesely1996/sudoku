package com.wesely.sudoku

import com.wesely.sudoku.core.Daily
import com.wesely.sudoku.core.Difficulty
import com.wesely.sudoku.core.GameState
import com.wesely.sudoku.core.Puzzle
import com.wesely.sudoku.core.Variant
import com.wesely.sudoku.data.AppStore
import com.wesely.sudoku.data.TutorialProgress
import com.wesely.sudoku.ui.cellDescription
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.time.LocalDate

class ReviewFixesTest {
    private fun first(v: Variant, d: Difficulty = Difficulty.EASY) =
        Puzzle.parse(v, File("src/main/assets/puzzles/${v.id}/${d.id}.txt").readLines().first())

    @Test
    fun reviewingAnEarlierLessonKeepsTheContinuePoint() {
        // Up to lesson 4, step 1; lessons 0..3 done.
        var p = TutorialProgress(lesson = 4, step = 1, completed = setOf(0, 1, 2, 3))
        p = p.visit(1, 0).visit(1, 2) // review lesson 2 (index 1)
        assertEquals(TutorialProgress(4, 1, setOf(0, 1, 2, 3)), p)
        p = p.complete(1, lastLesson = 7) // finish the reviewed lesson
        assertEquals(4, p.lesson)
        assertEquals(1, p.step)
        // The current lesson still moves forward normally.
        p = p.visit(4, 2).complete(4, lastLesson = 7)
        assertEquals(TutorialProgress(5, 0, setOf(0, 1, 2, 3, 4)), p)
        // The last lesson keeps pointing at itself.
        val done = TutorialProgress(7, 3, (0..6).toSet()).complete(7, lastLesson = 7)
        assertEquals(7, done.lesson)
        assertEquals((0..7).toSet(), done.completed)
    }

    @Test
    fun selectingACellIsNotProgress() {
        val p = first(Variant.CLASSIC)
        val empty = (0 until 81).first { p.givens[it] == 0 }
        val g = GameState(p)
        assertTrue(g.select(empty).sameProgress(g))
        assertTrue(g.toggleNotesMode().sameProgress(g))
        assertFalse(g.select(empty).input(p.solution[empty]).sameProgress(g))
        assertFalse(g.select(empty).toggleNotesMode().input(3).sameProgress(g))
    }

    @Test
    fun cellsDescribeThemselvesForScreenReaders() {
        val p = first(Variant.CLASSIC)
        val given = (0 until 81).first { p.givens[it] != 0 }
        val empty = (0 until 81).first { p.givens[it] == 0 }
        val g = GameState(p)
        assertEquals(
            "Row ${given / 9 + 1}, column ${given % 9 + 1}: ${p.givens[given]}, given",
            cellDescription(g, given, showMistakes = true),
        )
        val noted = g.select(empty).toggleNotesMode().input(4).input(1)
        assertTrue(cellDescription(noted, empty, true).endsWith("empty, notes 1, 4"))
        val wrongDigit = p.peers[empty].map { p.givens[it] }.first { it != 0 }
        val wrong = g.select(empty).input(wrongDigit)
        assertTrue(cellDescription(wrong, empty, showMistakes = true).endsWith("$wrongDigit, breaks a rule"))
        assertFalse(cellDescription(wrong, empty, showMistakes = false).contains("breaks a rule"))
        val killer = GameState(first(Variant.KILLER, Difficulty.EXPERT))
        assertTrue(cellDescription(killer, 0, true).contains("cage sum "))
        assertTrue(cellDescription(GameState(first(Variant.DIAGONAL)), 0, true).endsWith("on a diagonal"))
    }

    @Test
    fun dailyBestTimeOnlyComparesTheSameVariantAndDifficulty() {
        val picks = mapOf(
            "2026-12-01" to Daily.Pick(Variant.CLASSIC, Difficulty.EASY),
            "2026-12-02" to Daily.Pick(Variant.JIGSAW, Difficulty.HARD),
            "2026-12-03" to Daily.Pick(Variant.JIGSAW, Difficulty.HARD),
        )
        val times = mapOf("2026-12-01" to 90_000L, "2026-12-02" to 900_000L, "2026-12-03" to 700_000L)
        val pickOn = { d: LocalDate -> picks.getValue(d.toString()) }
        assertEquals(700_000L, AppStore.bestDailyTime(times, Daily.Pick(Variant.JIGSAW, Difficulty.HARD), pickOn))
        assertEquals(90_000L, AppStore.bestDailyTime(times, Daily.Pick(Variant.CLASSIC, Difficulty.EASY), pickOn))
        assertNull(AppStore.bestDailyTime(times, Daily.Pick(Variant.KILLER, Difficulty.EASY), pickOn))
    }
}
