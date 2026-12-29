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

/** The Sudoku rule sets. Each has its own puzzle packs, statistics and progress. */
enum class Variant(val id: String, val label: String, val description: String) {
    CLASSIC("classic", "CLASSIC", "9×9 · rows, columns and boxes"),
    JIGSAW("jigsaw", "JIGSAW", "12×12 · irregular regions"),
    KILLER("killer", "KILLER", "Cage sums · no repeats in a cage"),
    DIAGONAL("diagonal", "DIAGONAL X", "Both diagonals hold 1–9 too"),
    MINI("mini", "MINI", "6×6 · numbers 1–6, boxes of 2×3");

    /** "Classic", "Jigsaw", "Killer", "Diagonal X" for running text. */
    val displayName: String
        get() = label.lowercase().split(' ').joinToString(" ") { w -> if (w == "x") "X" else w.replaceFirstChar { it.uppercase() } }

    companion object {
        fun fromId(id: String?): Variant = entries.firstOrNull { it.id == id } ?: CLASSIC

        /**
         * Order of the variant selector: Mini, the beginner variant, right after Classic. The enum
         * order itself is fixed: the daily challenge draws its picks in that order.
         */
        val menuOrder: List<Variant> = listOf(CLASSIC, MINI, JIGSAW, KILLER, DIAGONAL)
    }
}

/** A killer cage: its cells must sum to [sum] and hold no repeated digit. */
class Cage(val cells: IntArray, val sum: Int)

/**
 * A puzzle with its unique solution. Cells are 0 when empty, 1..[size] otherwise.
 * [regions] gives the box/region of each cell; [diagonals] adds the two main diagonals as
 * extra units; [cageOf] (killer only) gives the cage index of each cell.
 */
class Puzzle(
    val size: Int,
    val givens: IntArray,
    val solution: IntArray,
    val regions: IntArray = standardBoxes(size),
    val diagonals: Boolean = false,
    val cageOf: IntArray? = null,
    val cageSums: IntArray = IntArray(0),
) {
    val cells = size * size

    init {
        require(givens.size == cells && solution.size == cells && regions.size == cells)
    }

    fun row(i: Int) = i / size
    fun col(i: Int) = i % size
    fun onDiagonal(i: Int) = diagonals && (row(i) == col(i) || row(i) + col(i) == size - 1)

    /** Rows, columns, regions and (optionally) the two diagonals. */
    val units: List<IntArray> by lazy {
        // Not `size` inside buildList: that would be the list's own size.
        val n = size
        buildList {
            for (r in 0 until n) add(IntArray(n) { r * n + it })
            for (c in 0 until n) add(IntArray(n) { it * n + c })
            for (g in 0 until n) add((0 until cells).filter { regions[it] == g }.toIntArray())
            if (diagonals) {
                add(IntArray(n) { it * n + it })
                add(IntArray(n) { it * n + (n - 1 - it) })
            }
        }
    }

    val cages: List<Cage> by lazy {
        val of = cageOf ?: return@lazy emptyList()
        cageSums.indices.map { k -> Cage((0 until cells).filter { of[it] == k }.toIntArray(), cageSums[k]) }
    }

    /** Cells that share a unit with each cell. */
    val peers: Array<IntArray> by lazy {
        Array(cells) { i -> units.filter { i in it }.flatMap { it.asIterable() }.filter { it != i }.distinct().toIntArray() }
    }

    fun sameUnit(a: Int, b: Int) = a == b || peers[a].contains(b)

    /** True when [grid] fills every unit with 1..size and meets every cage. */
    fun isValidSolution(grid: IntArray = solution): Boolean {
        if (grid.size != cells || grid.any { it !in 1..size }) return false
        if (units.any { u -> u.map { grid[it] }.toSet().size != size }) return false
        return cages.all { c -> c.cells.sumOf { grid[it] } == c.sum && c.cells.map { grid[it] }.toSet().size == c.cells.size }
    }

    fun copy(
        givens: IntArray = this.givens,
        solution: IntArray = this.solution,
        regions: IntArray = this.regions,
        cageOf: IntArray? = this.cageOf,
    ) = Puzzle(size, givens, solution, regions, diagonals, cageOf, cageSums)

    companion object {
        private const val DIGITS = "0123456789ABC"
        private const val BASE62 = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"

        fun standardBoxes(size: Int): IntArray {
            val (bh, bw) = when (size) {
                12 -> 3 to 4
                6 -> 2 to 3
                else -> 3 to 3
            }
            return IntArray(size * size) { i -> (i / size / bh) * (size / bw) + (i % size) / bw }
        }

        private fun digits(s: String) = IntArray(s.length) { DIGITS.indexOf(s[it]) }

        /** Parses one line of a puzzle pack; see tools/VariantGenerator.java for the formats. */
        fun parse(variant: Variant, line: String): Puzzle {
            val parts = line.trim().split(',')
            return when (variant) {
                Variant.CLASSIC -> Puzzle(9, digits(parts[0]), digits(parts[1]))
                Variant.DIAGONAL -> Puzzle(9, digits(parts[0]), digits(parts[1]), diagonals = true)
                Variant.MINI -> Puzzle(6, digits(parts[0]), digits(parts[1]))
                Variant.JIGSAW -> Puzzle(
                    12, digits(parts[0]), digits(parts[1]),
                    regions = IntArray(144) { parts[2][it] - 'a' },
                )
                Variant.KILLER -> Puzzle(
                    9, digits(parts[0]), digits(parts[1]),
                    cageOf = IntArray(81) { BASE62.indexOf(parts[2][it]) },
                    cageSums = parts[3].split('.').map(String::toInt).toIntArray(),
                )
            }
        }

        /** Classic 9×9 puzzle from an old `puzzle,solution` line. */
        fun parse(line: String): Puzzle = parse(Variant.CLASSIC, line)
    }
}
