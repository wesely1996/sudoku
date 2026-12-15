package com.wesely.sudoku

import com.wesely.sudoku.core.Attempts
import com.wesely.sudoku.core.Daily
import com.wesely.sudoku.core.Difficulty
import com.wesely.sudoku.core.GameState
import com.wesely.sudoku.core.Puzzle
import com.wesely.sudoku.core.Stars
import com.wesely.sudoku.core.Variant
import com.wesely.sudoku.data.CategoryStats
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
    private fun pack(v: Variant, d: Difficulty): List<Puzzle> =
        File("src/main/assets/puzzles/${v.id}/${d.id}.txt").readLines().filter { it.isNotBlank() }.map { Puzzle.parse(v, it) }

    private fun pack(d: Difficulty) = pack(Variant.CLASSIC, d)

    private fun assertConsistent(p: Puzzle) {
        assertTrue(p.isValidSolution())
        for (i in 0 until p.cells) if (p.givens[i] != 0) assertEquals(p.solution[i], p.givens[i])
    }

    @Test
    fun everyVariantHasThousandValidPuzzlesPerDifficulty() {
        for (v in Variant.entries) {
            val seen = HashSet<String>()
            for (d in Difficulty.entries) {
                val puzzles = pack(v, d)
                assertEquals("$v $d", 1000, puzzles.size)
                for (p in puzzles) {
                    assertConsistent(p)
                    val id = p.givens.joinToString("") + p.regions.joinToString("") + (p.cageOf?.joinToString("") ?: "")
                    assertTrue("$v duplicate", seen.add(id))
                }
            }
        }
    }

    @Test
    fun variantShapes() {
        val jigsaw = pack(Variant.JIGSAW, Difficulty.EASY).first()
        assertEquals(12, jigsaw.size)
        assertEquals(36, jigsaw.units.size)
        assertTrue((0 until 12).all { g -> jigsaw.regions.count { it == g } == 12 })
        // Regions must really be irregular, not the plain 3x4 boxes.
        for (d in Difficulty.entries) {
            assertTrue(pack(Variant.JIGSAW, d).none { it.regions.contentEquals(Puzzle.standardBoxes(12)) })
        }
        val diagonal = pack(Variant.DIAGONAL, Difficulty.EASY).first()
        assertEquals(29, diagonal.units.size)
        assertTrue(diagonal.onDiagonal(0) && diagonal.onDiagonal(8) && !diagonal.onDiagonal(1))
        val killer = pack(Variant.KILLER, Difficulty.EXPERT).first()
        assertTrue(killer.givens.all { it == 0 })
        assertEquals(405, killer.cages.sumOf { it.sum })
        assertEquals(81, killer.cages.sumOf { it.cells.size })
    }

    @Test
    fun dailyPuzzlesAreDeterministicAndValid() {
        val date = LocalDate.of(2026, 12, 14)
        val newPlayer = Daily.weights(emptyMap())
        assertEquals(Daily.pick(date, newPlayer), Daily.pick(date, newPlayer))
        for (k in 0 until 40L) {
            val day = date.plusDays(k)
            for (pick in listOf(Daily.pick(day, newPlayer), Daily.uniformPick(day))) {
                val p = Daily.puzzleFor(day, pack(pick.variant, pick.difficulty), pick.variant)
                assertConsistent(p)
                val again = Daily.puzzleFor(day, pack(pick.variant, pick.difficulty), pick.variant)
                assertEquals(p.givens.toList(), again.givens.toList())
                assertEquals(p.regions.toList(), again.regions.toList())
            }
        }
    }

    @Test
    fun dailyFollowsHowThePlayerPlays() {
        fun p(v: Variant, d: Difficulty) = Daily.Pick(v, d)
        // Mostly Classic Medium, some Classic Hard and a little Killer Easy.
        val played = mapOf(
            p(Variant.CLASSIC, Difficulty.MEDIUM) to 60,
            p(Variant.CLASSIC, Difficulty.HARD) to 10,
            p(Variant.KILLER, Difficulty.EASY) to 5,
        )
        val w = Daily.weights(played)
        val ranked = w.entries.sortedByDescending { it.value }.map { it.key }
        assertEquals(p(Variant.CLASSIC, Difficulty.MEDIUM), ranked[0])
        // Its neighbours come next.
        assertEquals(setOf(p(Variant.CLASSIC, Difficulty.EASY), p(Variant.CLASSIC, Difficulty.HARD)), ranked.subList(1, 3).toSet())
        assertTrue(w.getValue(p(Variant.CLASSIC, Difficulty.EXPERT)) < w.getValue(p(Variant.CLASSIC, Difficulty.HARD)))
        // Unplayed variants: only Easy and Medium.
        for (v in listOf(Variant.JIGSAW, Variant.DIAGONAL)) {
            assertTrue(w.getValue(p(v, Difficulty.EASY)) > 0 && w.getValue(p(v, Difficulty.MEDIUM)) > 0)
            assertEquals(0.0, w.getValue(p(v, Difficulty.HARD)), 0.0)
            assertEquals(0.0, w.getValue(p(v, Difficulty.EXPERT)), 0.0)
        }
        // A played variant can come up at any difficulty.
        assertTrue(w.getValue(p(Variant.KILLER, Difficulty.EXPERT)) > 0)

        // Over many days the draws follow the weights.
        val counts = HashMap<Daily.Pick, Int>()
        val start = LocalDate.of(2027, 1, 1)
        repeat(4000) { counts.merge(Daily.pick(start.plusDays(it.toLong()), w), 1, Int::plus) }
        val drawn = counts.entries.sortedByDescending { it.value }.map { it.key }
        assertEquals(p(Variant.CLASSIC, Difficulty.MEDIUM), drawn[0])
        assertEquals(0, counts[p(Variant.JIGSAW, Difficulty.HARD)] ?: 0)
        val share = counts.getValue(p(Variant.CLASSIC, Difficulty.MEDIUM)) / 4000.0
        val expected = w.getValue(p(Variant.CLASSIC, Difficulty.MEDIUM)) / w.values.sum()
        assertEquals(expected, share, 0.03)
    }

    @Test
    fun newPlayerGetsEasyOrMediumOfAnyVariant() {
        val w = Daily.weights(emptyMap())
        for (v in Variant.entries) {
            assertTrue(w.getValue(Daily.Pick(v, Difficulty.EASY)) > 0)
            assertTrue(w.getValue(Daily.Pick(v, Difficulty.MEDIUM)) > 0)
            assertEquals(0.0, w.getValue(Daily.Pick(v, Difficulty.HARD)), 0.0)
        }
        assertEquals(Daily.Pick(Variant.KILLER, Difficulty.MEDIUM), Daily.Pick.fromKey("killer:medium"))
    }

    @Test
    fun twelveByTwelveGameplay() {
        val p = pack(Variant.JIGSAW, Difficulty.EASY).first()
        val empty = (0 until p.cells).first { p.givens[it] == 0 }
        var g = GameState(p).select(empty).input(p.solution[empty])
        assertEquals(p.solution[empty], g.values[empty])
        g = g.select((0 until p.cells).first { g.values[it] == 0 }).toggleNotesMode().input(12)
        assertTrue(g.hasNote(g.selected!!, 12))
        while (!g.isSolved) g = g.hint()
        assertTrue(g.isSolved)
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

    @Test
    fun overallIsTheSumOfTheDifficulties() {
        val easy = CategoryStats(started = 5, won = 4, perfectWins = 2, totalTimeMs = 400_000, bestTimeMs = 60_000, hintsUsed = 3)
        val hard = CategoryStats(started = 3, won = 1, perfectWins = 0, totalTimeMs = 900_000, bestTimeMs = 900_000, hintsUsed = 4)
        val overall = CategoryStats(currentStreak = 2, bestStreak = 6)
        val t = CategoryStats.total(listOf(easy, CategoryStats(), hard, CategoryStats()), overall)
        assertEquals(8, t.started)
        assertEquals(5, t.won)
        assertEquals(2, t.perfectWins)
        assertEquals(7, t.hintsUsed)
        assertEquals(1_300_000L, t.totalTimeMs)
        assertEquals(60_000L, t.bestTimeMs)
        assertEquals(62, t.winRate)
        assertEquals(260_000L, t.averageTimeMs)
        assertEquals(6, t.bestStreak)
    }
}
