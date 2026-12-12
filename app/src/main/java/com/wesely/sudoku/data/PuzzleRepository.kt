package com.wesely.sudoku.data

import android.content.res.AssetManager
import com.wesely.sudoku.core.Daily
import com.wesely.sudoku.core.Difficulty
import com.wesely.sudoku.core.Puzzle
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap

/** Loads the bundled puzzle packs (1000 puzzles per difficulty) from assets. */
class PuzzleRepository(private val assets: AssetManager) {
    private val packs = ConcurrentHashMap<Difficulty, List<Puzzle>>()

    fun pack(d: Difficulty): List<Puzzle> = packs.getOrPut(d) {
        assets.open("puzzles/${d.id}.txt").bufferedReader().useLines { lines ->
            lines.filter { it.isNotBlank() }.map(Puzzle::parse).toList()
        }
    }

    fun count(d: Difficulty): Int = pack(d).size

    fun level(d: Difficulty, index: Int): Puzzle = pack(d)[index]

    fun daily(date: LocalDate): Puzzle = Daily.puzzleFor(date, pack(Daily.difficultyFor(date)))
}
