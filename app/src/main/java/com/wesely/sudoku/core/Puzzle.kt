package com.wesely.sudoku.core

enum class Difficulty(val id: String, val label: String) {
    EASY("easy", "Easy"),
    MEDIUM("medium", "Medium"),
    HARD("hard", "Hard"),
    EXPERT("expert", "Expert");

    companion object {
        fun fromId(id: String): Difficulty = entries.first { it.id == id }
    }
}

/** A puzzle with its unique solution. Cells are 0 when empty, 1..9 otherwise. */
class Puzzle(val givens: IntArray, val solution: IntArray) {
    init {
        require(givens.size == 81 && solution.size == 81)
    }

    companion object {
        /** Parses a `<81 digits>,<81 digits>` line from the puzzle packs. */
        fun parse(line: String): Puzzle {
            val (p, s) = line.trim().split(',')
            return Puzzle(
                IntArray(81) { p[it] - '0' },
                IntArray(81) { s[it] - '0' },
            )
        }
    }
}

object Grid {
    fun row(i: Int) = i / 9
    fun col(i: Int) = i % 9
    fun box(i: Int) = (i / 27) * 3 + (i % 9) / 3

    fun sameUnit(a: Int, b: Int) =
        row(a) == row(b) || col(a) == col(b) || box(a) == box(b)

    val peers: Array<IntArray> = Array(81) { i ->
        (0 until 81).filter { it != i && sameUnit(it, i) }.toIntArray()
    }

    /** True when [grid] is a complete, valid Sudoku solution. */
    fun isValidSolution(grid: IntArray): Boolean {
        if (grid.size != 81 || grid.any { it !in 1..9 }) return false
        for (i in 0 until 81) for (p in peers[i]) if (grid[p] == grid[i]) return false
        return true
    }
}
