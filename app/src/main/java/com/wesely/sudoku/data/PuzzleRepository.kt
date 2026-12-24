package com.wesely.sudoku.data

import android.content.res.AssetManager
import com.wesely.sudoku.core.Daily
import com.wesely.sudoku.core.Difficulty
import com.wesely.sudoku.core.Puzzle
import com.wesely.sudoku.core.Variant
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap

/** Loads the bundled puzzle packs (1000 puzzles per variant and difficulty) from assets. */
class PuzzleRepository(private val assets: AssetManager) {
    companion object {
        const val PACK_SIZE = 1000
    }

    private val packs = ConcurrentHashMap<Pair<Variant, Difficulty>, List<String>>()

    /** Raw pack lines; a line is parsed only when its puzzle is played. */
    private fun lines(v: Variant, d: Difficulty): List<String> = packs.getOrPut(v to d) {
        assets.open("puzzles/${v.id}/${d.id}.txt").bufferedReader().useLines { lines ->
            lines.filter { it.isNotBlank() }.toList()
        }
    }

    /**
     * Number of levels in a pack. Every pack has exactly [PACK_SIZE] puzzles (checked by the unit
     * tests), so screens can ask for it while drawing without reading the asset files.
     */
    @Suppress("UNUSED_PARAMETER")
    fun count(v: Variant, d: Difficulty): Int = PACK_SIZE

    fun level(v: Variant, d: Difficulty, index: Int): Puzzle = Puzzle.parse(v, lines(v, d)[index])

    fun pack(v: Variant, d: Difficulty): List<Puzzle> = lines(v, d).map { Puzzle.parse(v, it) }

    /** A pack whose puzzles are parsed only when read. */
    fun lazyPack(v: Variant, d: Difficulty): List<Puzzle> {
        val lines = lines(v, d)
        return object : AbstractList<Puzzle>() {
            override val size = lines.size
            override fun get(index: Int) = Puzzle.parse(v, lines[index])
        }
    }

    /** The daily challenge of [date] for the given variant and difficulty. */
    fun daily(date: LocalDate, pick: Daily.Pick): Puzzle {
        val lines = lines(pick.variant, pick.difficulty)
        // Only the chosen line is parsed: puzzleFor needs a list, so wrap the lines lazily.
        val pack = object : AbstractList<Puzzle>() {
            override val size = lines.size
            override fun get(index: Int) = Puzzle.parse(pick.variant, lines[index])
        }
        return Daily.puzzleFor(date, pack, pick.variant)
    }
}
