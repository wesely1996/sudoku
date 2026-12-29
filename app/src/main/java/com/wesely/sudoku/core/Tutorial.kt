package com.wesely.sudoku.core

/** What the player has to do to finish a tutorial step. */
sealed interface Task {
    /** Short instruction shown in the "Your turn" banner. */
    val prompt: String

    /** Place [digit] in [cell]. The player selects the cell themselves unless [preselect]. */
    data class Fill(val cell: Int, val digit: Int, override val prompt: String, val preselect: Boolean = false) : Task

    /** Tap any one of [cells]. */
    data class Tap(val cells: Set<Int>, override val prompt: String) : Task
}

/**
 * One screen of a lesson: an explanation, an optional example board with highlighted cells,
 * and an optional task that must be solved (or revealed) before moving on.
 */
data class TutorialStep(
    val text: String,
    val board: GameState? = null,
    val highlight: Set<Int> = emptySet(),
    val task: Task? = null,
    val success: String = "Correct!",
)

class Lesson(val title: String, val summary: String, private val build: () -> List<TutorialStep>) {
    /** Built on first use: some examples search the puzzle packs. */
    val steps: List<TutorialStep> by lazy(build)
}

/** Where the tutorial takes its example puzzles from (the bundled packs). */
fun interface PuzzleSource {
    fun pack(v: Variant, d: Difficulty): List<Puzzle>
}

/**
 * The "How to play" courses, one per variant. Example boards are cut out of real, solved
 * puzzles from the packs, so every example is a valid Sudoku and every answer is right.
 */
object Tutorials {
    fun lessons(v: Variant, source: PuzzleSource): List<Lesson> {
        val b = Builder(v, source)
        return when (v) {
            Variant.CLASSIC -> b.classic()
            Variant.DIAGONAL -> b.diagonal()
            Variant.JIGSAW -> b.jigsaw()
            Variant.KILLER -> b.killer()
            Variant.MINI -> b.mini()
        }
    }

    private class Builder(val v: Variant, val source: PuzzleSource) {
        val solved: Puzzle by lazy { source.pack(v, Difficulty.EASY).first() }
        val n get() = solved.size

        fun cell(r: Int, c: Int) = r * n + c
        fun name(i: Int) = "row ${i / n + 1}, column ${i % n + 1}"
        fun row(p: Puzzle, i: Int) = p.units[p.row(i)]
        fun box(p: Puzzle, i: Int) = p.units[2 * p.size + p.regions[i]]

        /** The solved puzzle with only [blanks] left empty. */
        fun board(p: Puzzle, blanks: Collection<Int>, notes: Map<Int, List<Int>> = emptyMap()): GameState {
            val givens = p.solution.copyOf()
            for (i in blanks) givens[i] = 0
            val puzzle = p.copy(givens = givens)
            val noteMasks = List(p.cells) { i -> notes[i]?.fold(0) { m, d -> m or (1 shl (d - 1)) } ?: 0 }
            return GameState(puzzle, notes = noteMasks)
        }

        fun full(p: Puzzle) = board(p, emptyList())

        /** Digits that can still go in [i]: not yet in any of its units. */
        fun candidates(g: GameState, i: Int): List<Int> {
            val used = g.puzzle.peers[i].map { g.values[it] }.toSet()
            return (1..g.puzzle.size).filter { it !in used }
        }

        /** A cell whose units are all filled except itself, plus a few far away blanks. */
        fun nakedSingle(p: Puzzle, target: Int): GameState {
            val far = (0 until p.cells).filter { it != target && !p.sameUnit(it, target) }
            return board(p, listOf(target) + far.filterIndexed { k, _ -> k % 7 == 3 })
        }

        /**
         * Empties a whole [unit]: its digit d can then only go in one place, because every other
         * empty cell of the unit sees a d in its row, column or region. Picks a target that is
         * not also a naked single, so the player really has to scan for the digit.
         */
        fun hiddenSingle(p: Puzzle, unit: IntArray): Pair<GameState, Int> {
            val g = board(p, unit.toList())
            val target = unit.firstOrNull { candidates(g, it).size >= 3 } ?: unit.first()
            return g to target
        }

        fun schematic(notes: Map<Int, List<Int>>, size: Int = 9): GameState {
            val empty = IntArray(size * size)
            return GameState(Puzzle(size, empty, empty.copyOf()), notes = List(size * size) { i ->
                notes[i]?.fold(0) { m, d -> m or (1 shl (d - 1)) } ?: 0
            })
        }

        // ------------------------------------------------------------- shared lessons ----

        fun notesLesson(): Lesson = Lesson("Notes", "Pencil in the numbers a cell could still be") {
            val c = cell(4, 4)
            // Only digits that exist on this board (1-6 on Mini).
            val g = if (n < 9) {
                schematic(mapOf(c to listOf(1, 4, 6), cell(4, 0) to listOf(2, 5), cell(0, 4) to listOf(3, 6)), n)
            } else {
                schematic(mapOf(c to listOf(1, 4, 7), cell(4, 0) to listOf(2, 5), cell(0, 4) to listOf(3, 9)), n)
            }
            listOf(
                TutorialStep(
                    "When a cell isn't obvious yet, write its possible numbers in small: these are notes " +
                        "(also called candidates). Tap the pencil button to switch to notes mode; numbers you " +
                        "tap then go in small instead of filling the cell. Tap a note again to remove it.",
                    board = g, highlight = setOf(c),
                ),
                TutorialStep(
                    "Notes shine on harder puzzles: once a cell is down to one note, that's its number. " +
                        "Placing a number removes it from the notes of its row, column and region " +
                        "automatically (you can turn this off in Settings).",
                    board = g, highlight = setOf(c),
                ),
            )
        }

        // ------------------------------------------------------------------------ mini ----

        /** 6×6: the singles cover almost every Mini puzzle, so the course stays short. */
        fun mini(): List<Lesson> = listOf(
            rulesLesson("Each row, column and 2×3 box holds 1–6 exactly once"),
            nakedSingleLesson(),
            hiddenSingleLesson("box"),
            notesLesson(),
            tipsLesson(
                "Mini is the quickest way to learn: the same rules as Classic on a 6×6 grid with numbers 1–6.",
                "The boxes are 2 rows by 3 columns, so check each box's two rows carefully.",
                "Almost every Mini puzzle can be solved with only-one-number and only-one-place steps.",
                "When Mini feels easy, try Classic: everything you learned here works there too.",
                "A hint fills one cell for you, but costs a star.",
            ),
        )

        // --------------------------------------------------------------------- classic ----

        fun classic(): List<Lesson> = listOf(
            rulesLesson("Each row, column and 3×3 box holds 1–9 exactly once"),
            nakedSingleLesson(),
            hiddenSingleLesson("box"),
            notesLesson(),
            pointingLesson(),
            nakedPairLesson(),
            xWingLesson(),
            tipsLesson(
                "Start with the digit that already appears most often and look for hidden singles.",
                "Scan one box at a time: for each missing digit, ask where it can go.",
                "Only fill in notes once the easy cells are done; on Hard and Expert notes are essential.",
                "Stuck? Look for pairs of cells that share the same two notes.",
                "A hint fills one cell for you, but costs a star.",
            ),
        )

        fun rulesLesson(summary: String): Lesson = Lesson("The rules", summary) {
            val p = solved
            val r = row(p, cell(2, 0))
            val col = p.units[n + 3]
            val region = box(p, cell(4, 4))
            val blank = r[5]
            val unitName = if (v == Variant.JIGSAW) "region" else "box"
            val digits = "1–$n"
            buildList {
                add(TutorialStep("Fill the grid so that every row holds the numbers $digits exactly once.", full(p), r.toSet()))
                add(TutorialStep("Every column holds $digits exactly once, too.", full(p), col.toSet()))
                add(
                    TutorialStep(
                        if (v == Variant.JIGSAW) {
                            "The thick lines mark irregular regions of $n cells. Each region holds $digits exactly once as well. " +
                                "Regions twist and turn, so follow the thick lines carefully."
                        } else {
                            "And so does every ${if (n == 6) "2×3" else "3×3"} box, outlined by the thick lines."
                        },
                        full(p), region.toSet(),
                    )
                )
                if (v == Variant.DIAGONAL) {
                    val diagonals = (0 until n).flatMap { listOf(cell(it, it), cell(it, n - 1 - it)) }.toSet()
                    add(TutorialStep("Diagonal X adds one more rule: both shaded diagonals hold 1–9 exactly once too.", full(p), diagonals))
                }
                add(
                    TutorialStep(
                        "One number is missing from this row. Which one? Tap the empty cell, then tap the number.",
                        board(p, listOf(blank)), r.toSet(),
                        Task.Fill(blank, p.solution[blank], "Fill the empty cell in the highlighted row"),
                        success = "Right! It was the only number from $digits missing in that row. " +
                            "The same works for any column or $unitName with one gap.",
                    )
                )
            }
        }

        fun nakedSingleLesson(): Lesson = Lesson("Only one number fits", "The single candidate") {
            val p = solved
            val target = cell(4, 4)
            val g = nakedSingle(p, target)
            val unitName = if (v == Variant.JIGSAW) "region" else "box"
            listOf(
                TutorialStep(
                    "Look at one empty cell and cross out every number already in its row, column and $unitName" +
                        (if (v == Variant.DIAGONAL) " (and diagonal, if it's on one)" else "") + ". " +
                        "If only one number is left, that's the answer. This is called a single candidate.",
                    g, row(p, target).toSet() + p.units[n + p.col(target)].toSet() + box(p, target).toSet(),
                ),
                TutorialStep(
                    "Everything that sees the selected cell is already filled. Which number is missing from all of them?",
                    g, setOf(target),
                    Task.Fill(target, p.solution[target], "Fill the selected cell", preselect = true),
                    success = "That's it: every other number already appears in its row, column or $unitName.",
                ),
            )
        }

        fun hiddenSingleLesson(unitName: String): Lesson = Lesson("Only one place for a number", "The hidden single") {
            val p = solved
            val unit = box(p, cell(4, 4))
            val (g, target) = hiddenSingle(p, unit)
            val d = p.solution[target]
            val seeing = unit.filter { it != target }.flatMap { x ->
                p.peers[x].filter { g.values[it] == d && it !in unit }
            }.toSet()
            listOf(
                TutorialStep(
                    "Instead of asking which number fits a cell, ask where a number can go. Pick a digit and look at " +
                        "an empty $unitName: every row and column that already has that digit rules out its cells.",
                    g, unit.toSet(),
                ),
                TutorialStep(
                    "The highlighted cells each hold a $d. They block every empty cell of the $unitName but one. " +
                        "Find the only place for the $d, select it and enter $d.",
                    g, unit.toSet() + seeing,
                    Task.Fill(target, d, "Place the $d in the highlighted $unitName"),
                    success = "Well spotted! The other empty cells all see a $d in their row or column. This is a hidden single.",
                ),
            )
        }

        fun pointingLesson(): Lesson = Lesson("Pointing pair", "Notes in one line of a box") {
            val notes = mapOf(
                cell(0, 0) to listOf(3, 7), cell(0, 1) to listOf(5, 7), cell(1, 2) to listOf(3, 5),
                cell(2, 0) to listOf(3, 5), cell(0, 4) to listOf(2, 7), cell(0, 7) to listOf(7, 9), cell(0, 5) to listOf(2, 9),
            )
            val g = schematic(notes)
            val pair = setOf(cell(0, 0), cell(0, 1))
            listOf(
                TutorialStep(
                    "In the top-left box, 7 is only possible in the two highlighted cells, and both are in row 1. " +
                        "Whichever of them gets the 7, row 1's 7 is inside this box.",
                    g, pair,
                ),
                TutorialStep(
                    "So no other cell in row 1 can be a 7. Tap a cell outside the box where the 7 note can be crossed out.",
                    g, pair + (0 until 9).map { cell(0, it) },
                    Task.Tap(setOf(cell(0, 4), cell(0, 7)), "Tap a cell where 7 can be removed"),
                    success = "Yes! Both 7 notes outside the box (row 1, columns 5 and 8) can go.",
                ),
            )
        }

        fun nakedPairLesson(): Lesson = Lesson("Naked pair", "Two cells, the same two notes") {
            val notes = mapOf(
                cell(4, 1) to listOf(2, 6), cell(4, 6) to listOf(2, 6),
                cell(4, 3) to listOf(2, 4, 8), cell(4, 8) to listOf(1, 6), cell(4, 4) to listOf(4, 8),
            )
            val g = schematic(notes)
            val pair = setOf(cell(4, 1), cell(4, 6))
            listOf(
                TutorialStep(
                    "Two cells in row 5 can only be 2 or 6. One of them is the 2 and the other the 6, we just don't know which yet.",
                    g, pair,
                ),
                TutorialStep(
                    "That means no other cell in row 5 can be 2 or 6. Tap a cell that loses a note because of the pair.",
                    g, pair + (0 until 9).map { cell(4, it) },
                    Task.Tap(setOf(cell(4, 3), cell(4, 8)), "Tap a cell that loses a 2 or a 6"),
                    success = "Exactly: row 5, column 4 drops its 2 and row 5, column 9 drops its 6, leaving it a single 1.",
                ),
            )
        }

        fun xWingLesson(): Lesson = Lesson("X-Wing", "A rectangle of the same note") {
            val corners = setOf(cell(1, 2), cell(1, 7), cell(6, 2), cell(6, 7))
            val notes = corners.associateWith { listOf(4) } + mapOf(
                cell(3, 2) to listOf(4, 8), cell(8, 7) to listOf(1, 4), cell(4, 4) to listOf(4, 6),
            )
            val g = schematic(notes)
            listOf(
                TutorialStep(
                    "In rows 2 and 7 the 4 can only go in columns 3 and 8. The four corners form a rectangle: an X-Wing. " +
                        "The 4s sit on opposite corners, so columns 3 and 8 each get their 4 from one of these rows.",
                    g, corners,
                ),
                TutorialStep(
                    "So the other cells in columns 3 and 8 can't be 4. Tap one of them that has a 4 note.",
                    g, corners + (0 until 9).flatMap { listOf(cell(it, 2), cell(it, 7)) },
                    Task.Tap(setOf(cell(3, 2), cell(8, 7)), "Tap a 4 note the X-Wing removes"),
                    success = "Correct. Row 5, column 5 keeps its 4: it isn't in either column.",
                ),
            )
        }

        fun tipsLesson(vararg tips: String): Lesson = Lesson("Tips and tricks", "Habits that make you faster") {
            listOf(TutorialStep(tips.joinToString("\n\n") { "•  $it" }))
        }

        // -------------------------------------------------------------------- diagonal ----

        fun diagonal(): List<Lesson> = listOf(
            rulesLesson("Rows, columns, boxes and both diagonals hold 1–9 once"),
            Lesson("Use the diagonals", "A fourth place to look for singles") {
                val p = solved
                val diag = p.units[3 * n]
                val (g, target) = hiddenSingle(p, diag)
                val d = p.solution[target]
                listOf(
                    TutorialStep(
                        "A diagonal works just like a row: it needs every digit once. The empty diagonal below is " +
                            "missing several numbers, but each can only go in certain places.",
                        g, diag.toSet(),
                    ),
                    TutorialStep(
                        "Where can the $d go on this diagonal? Check each empty cell's row, column and box for a $d.",
                        g, diag.toSet(),
                        Task.Fill(target, d, "Place the $d on the diagonal"),
                        success = "Right! Every other empty cell on the diagonal already sees a $d.",
                    ),
                )
            },
            Lesson("The centre cell", "Five rules meet in one cell") {
                val p = solved
                val center = cell(4, 4)
                val g = nakedSingle(p, center)
                listOf(
                    TutorialStep(
                        "The centre cell sits on both diagonals as well as its row, column and box, so it's checked " +
                            "against more cells than any other. Centre and diagonal cells often solve first.",
                        g, p.peers[center].toSet() + center,
                    ),
                    TutorialStep(
                        "All cells that see the centre are filled. Which number is left for it?",
                        g, setOf(center),
                        Task.Fill(center, p.solution[center], "Fill the centre cell", preselect = true),
                        success = "Yes: every other number is already in one of its five units.",
                    ),
                )
            },
            notesLesson(),
            tipsLesson(
                "Check the diagonals first: they cross every box on the way and often give early singles.",
                "Cells where the two diagonals meet a box are constrained four ways; look at them first.",
                "The corner cells of the grid sit on one diagonal each, so they are a good place to start.",
                "All classic techniques (pairs, pointing, X-Wing) work on diagonals too.",
            ),
        )

        // ---------------------------------------------------------------------- jigsaw ----

        fun jigsaw(): List<Lesson> = listOf(
            rulesLesson("12×12, numbers 1–12, irregular regions"),
            Lesson("Singles in odd shapes", "Scanning a twisted region") {
                val p = solved
                val region = box(p, cell(6, 6))
                val (g, target) = hiddenSingle(p, region)
                val d = p.solution[target]
                listOf(
                    TutorialStep(
                        "Hidden singles work in jigsaw regions too, but the shapes make them harder to see. " +
                            "Trace the region's border and check each of its empty cells for the number you're looking for.",
                        g, region.toSet(),
                    ),
                    TutorialStep(
                        "Only one empty cell of the highlighted region can take a $d. Find it and enter $d.",
                        g, region.toSet(),
                        Task.Fill(target, d, "Place the $d in the highlighted region"),
                        success = "Nice! Every other empty cell in that region already has a $d in its row or column.",
                    ),
                )
            },
            Lesson("The law of leftovers", "Compare some rows with the same number of regions") {
                val p = solved
                val lo = leftovers(p)
                val rowsText = if (lo.rows == 1) "1 row" else "${lo.rows} rows"
                val regionsText = if (lo.rows == 1) "1 region" else "${lo.rows} regions"
                listOf(
                    TutorialStep(
                        "Take $rowsText: together they hold each number ${lo.rows} time(s). Now take $regionsText that " +
                            "mostly cover them: they also hold each number ${lo.rows} time(s).",
                        full(p), lo.band + lo.regionCells,
                    ),
                    TutorialStep(
                        "Take away the cells both groups share. What's left of the rows (inside) and what's left of " +
                            "the regions (sticking out) must hold exactly the same numbers. Highlighted: those leftover cells. " +
                            "Comparing them often reveals numbers you can't find any other way.",
                        full(p), lo.inside + lo.outside,
                    ),
                    TutorialStep(
                        "The leftover cells inside the rows are highlighted. Tap one of the cells sticking out of the rows " +
                            "that must hold the same numbers.",
                        full(p), lo.inside,
                        Task.Tap(lo.outside, "Tap a leftover cell outside the rows"),
                        success = "Correct! These ${lo.outside.size} cells hold the same numbers as the ${lo.inside.size} inside.",
                    ),
                )
            },
            notesLesson(),
            tipsLesson(
                "The numbers 10, 11 and 12 are on the second row of the number pad.",
                "Small, compact regions are the easiest place to start.",
                "Long, snake-like regions cross many rows and columns, so they give lots of clues.",
                "Use notes early: with 12 numbers per row, guessing in your head gets hard fast.",
            ),
        )

        class Leftovers(val rows: Int, val band: Set<Int>, val regionCells: Set<Int>, val inside: Set<Int>, val outside: Set<Int>)

        /**
         * Law of leftovers: h whole rows and h regions hold the same numbers, so the cells only in the
         * rows (inside) and the cells only in the regions (outside) hold the same numbers too.
         * Picks the band and regions with the fewest leftover cells.
         */
        fun leftovers(p: Puzzle): Leftovers {
            val regions = (0 until p.size).map { g -> (0 until p.cells).filter { p.regions[it] == g }.toSet() }
            var best: Leftovers? = null
            for (h in 1..3) {
                for (top in 0..p.size - h) {
                    val band = (top until top + h).flatMap { r -> (0 until p.size).map { r * p.size + it } }.toSet()
                    val chosen = regions.sortedByDescending { r -> r.count { it in band } }.take(h)
                    val cells = chosen.flatten().toSet()
                    val inside = band - cells
                    val outside = cells - band
                    if (inside.isEmpty()) continue
                    if (best == null || inside.size < best.inside.size) best = Leftovers(h, band, cells, inside, outside)
                }
            }
            return best!!
        }

        // ---------------------------------------------------------------------- killer ----

        fun killer(): List<Lesson> = listOf(
            Lesson("The rules", "Rows, columns, boxes, and cages that add up") {
                val p = solved
                val cage = p.cages.first { it.cells.size == 3 }
                val target = cage.cells.last()
                val g = board(p, listOf(target))
                val others = cage.cells.filter { it != target }.sumOf { p.solution[it] }
                listOf(
                    TutorialStep(
                        "Killer Sudoku has the classic rules: every row, column and 3×3 box holds 1–9 exactly once. " +
                            "On top of that, the dashed shapes are cages.",
                        full(p), cage.cells.toSet(),
                    ),
                    TutorialStep(
                        "The small number in a cage's corner is its sum: the cage's numbers must add up to it. " +
                            "A number never repeats inside a cage.",
                        full(p), cage.cells.toSet(),
                    ),
                    TutorialStep(
                        "This cage adds up to ${cage.sum}. Its other cells already make $others. What goes in the empty cell?",
                        g, cage.cells.toSet(),
                        Task.Fill(target, p.solution[target], "Fill the empty cell of the cage", preselect = true),
                        success = "Right: ${cage.sum} − $others = ${p.solution[target]}.",
                    ),
                )
            },
            Lesson("Unique combinations", "Some sums can only be made one way") {
                val pick = killerCombo()
                val (p, cage) = pick
                val g = board(p, cage.cells.toList())
                val target = cage.cells.first()
                val combo = cage.cells.map { p.solution[it] }.sorted().joinToString(" + ")
                listOf(
                    TutorialStep(
                        "Some cage sums can only be made from one set of numbers:\n" +
                            "•  2 cells: 3 = 1+2, 4 = 1+3, 16 = 7+9, 17 = 8+9\n" +
                            "•  3 cells: 6 = 1+2+3, 7 = 1+2+4, 23 = 6+8+9, 24 = 7+8+9\n" +
                            "•  4 cells: 10 = 1+2+3+4, 30 = 6+7+8+9\n" +
                            "Learning these few is the biggest killer shortcut.",
                    ),
                    TutorialStep(
                        "This ${cage.cells.size}-cell cage adds up to ${cage.sum}, which can only be $combo. " +
                            "Use the row, column and box to decide which number goes where, and fill the highlighted cell.",
                        g, cage.cells.toSet(),
                        Task.Fill(target, p.solution[target], "Fill the first cell of the cage", preselect = true),
                        success = "Correct! Knowing the combination narrowed it down straight away.",
                    ),
                )
            },
            Lesson("The 45 rule", "Every row, column and box adds up to 45") {
                val (p, boxCells, target) = rule45()
                val g = board(p, boxCells)
                val insideCages = p.cages.filter { c -> c.cells.all { it in boxCells } }
                val insideSum = insideCages.sumOf { it.sum }
                listOf(
                    TutorialStep(
                        "1 + 2 + … + 9 = 45, so every row, column and box adds up to 45. That's the most useful trick in killer.",
                        g, boxCells.toSet(),
                    ),
                    TutorialStep(
                        "The highlighted cages lie fully inside this box and add up to $insideSum. Only the selected cell " +
                            "is left over. The whole box adds up to 45, so what must it be?",
                        g, insideCages.flatMap { it.cells.asIterable() }.toSet(),
                        Task.Fill(target, p.solution[target], "Fill the one cell outside the inner cages", preselect = true),
                        success = "45 − $insideSum = ${p.solution[target]}. That's the 45 rule; it also works for rows, columns and groups of boxes.",
                    ),
                )
            },
            notesLesson(),
            tipsLesson(
                "Start with the smallest and largest cages: they have the fewest combinations.",
                "A cage that stays inside one box can't repeat a number with the rest of that box.",
                "Use the 45 rule on rows, columns and boxes whenever a cage sticks out by one cell.",
                "Write the possible combinations of a cage as notes before you commit to a number.",
            ),
        )

        val killerPack: List<Puzzle> by lazy { source.pack(Variant.KILLER, Difficulty.EASY) }

        /** A cage with a unique combination (e.g. 2 cells summing to 3, 4, 16 or 17). */
        fun killerCombo(): Pair<Puzzle, Cage> {
            val unique = mapOf(2 to setOf(3, 4, 16, 17), 3 to setOf(6, 7, 23, 24))
            for (p in killerPack) {
                val c = p.cages.firstOrNull { unique[it.cells.size]?.contains(it.sum) == true }
                if (c != null) return p to c
            }
            error("no unique combination cage")
        }

        /** A box whose cages lie fully inside it except for exactly one cell. */
        fun rule45(): Triple<Puzzle, List<Int>, Int> {
            for (p in killerPack) {
                for (g in 0 until 9) {
                    val boxCells = (0 until 81).filter { p.regions[it] == g }
                    val covered = p.cages.filter { c -> c.cells.all { it in boxCells } }.flatMap { it.cells.asIterable() }.toSet()
                    val left = boxCells.filter { it !in covered }
                    if (left.size == 1 && covered.isNotEmpty()) return Triple(p, boxCells, left.single())
                }
            }
            error("no 45-rule box")
        }
    }
}
