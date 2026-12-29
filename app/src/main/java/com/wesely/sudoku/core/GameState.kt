package com.wesely.sudoku.core

/** Undo snapshot. */
data class Snapshot(val values: List<Int>, val notes: List<Int>, val hinted: Set<Int>)

/**
 * Immutable state of one Sudoku game. Notes are bit masks (bit d-1 = note d).
 * All actions return a new state, which keeps the UI simple and the logic testable.
 */
data class GameState(
    val puzzle: Puzzle,
    val values: List<Int> = puzzle.givens.toList(),
    val notes: List<Int> = List(puzzle.cells) { 0 },
    val hinted: Set<Int> = emptySet(),
    val selected: Int? = null,
    val notesMode: Boolean = false,
    val mistakes: Int = 0,
    val hints: Int = 0,
    val history: List<Snapshot> = emptyList(),
    /** Whether rule conflicts are shown in red ("Show mistakes"). They count either way. */
    val revealMistakes: Boolean = true,
    val autoRemoveNotes: Boolean = true,
    /** Fast input (number first): a tapped number stays selected and fills every cell tapped next. */
    val fastInput: Boolean = false,
    /** The number selected in fast input, if any. Not saved, like [selected]. */
    val activeDigit: Int? = null,
    /** How many hints this game allows (games use [Hints.perGame]; tests may leave it unlimited). */
    val hintLimit: Int = Int.MAX_VALUE,
) {
    fun isGiven(i: Int) = puzzle.givens[i] != 0
    fun isLocked(i: Int) = isGiven(i) || i in hinted
    /** Differs from the solution. Never shown to the player (only hints use it): see [isConflict]. */
    fun isWrong(i: Int) = values[i] != 0 && values[i] != puzzle.solution[i]

    /**
     * True when the number in [i] breaks a rule: the same number again in one of its rows,
     * columns, boxes/regions or diagonals, or (killer) a repeat in its cage, or a cage that can
     * no longer reach its sum. Only these are shown in red and counted as mistakes; a number
     * that is wrong but breaks no rule yet stays unmarked.
     */
    fun isConflict(i: Int): Boolean {
        val d = values[i]
        if (d == 0) return false
        if (puzzle.peers[i].any { values[it] == d }) return true
        val k = puzzle.cageOf?.get(i) ?: return false
        val cage = puzzle.cages[k]
        val filled = cage.cells.map { values[it] }.filter { it != 0 }
        if (filled.count { it == d } > 1) return true
        val sum = filled.sum()
        val open = cage.cells.size - filled.size
        if (open == 0) return sum != cage.sum
        // The open cells need distinct digits not used in the cage yet.
        val free = (1..puzzle.size).filter { it !in filled }
        if (free.size < open) return true
        val least = free.take(open).sum()
        val most = free.takeLast(open).sum()
        return sum + least > cage.sum || sum + most < cage.sum
    }
    val isSolved: Boolean get() = (0 until puzzle.cells).all { values[it] == puzzle.solution[it] }

    /** How many of digit [d] are still to be placed (counts what is on the board, right or not). */
    fun remaining(d: Int): Int = puzzle.size - (0 until puzzle.cells).count { values[it] == d }

    fun hasNote(i: Int, d: Int) = notes[i] shr (d - 1) and 1 == 1

    /** True when [other] has the same saved progress (selection and notes mode are not saved). */
    fun sameProgress(other: GameState) = values == other.values && notes == other.notes &&
        hinted == other.hinted && mistakes == other.mistakes && hints == other.hints

    private fun snapshot() = Snapshot(values, notes, hinted)
    private fun pushed() = (history + snapshot()).takeLast(MAX_HISTORY)

    fun select(i: Int) = copy(selected = i)

    fun toggleNotesMode() = copy(notesMode = !notesMode)

    /** The number the board highlights: the fast-input number, else the selected cell's value. */
    val highlightedDigit: Int get() = activeDigit ?: selected?.let { values[it] } ?: 0

    /**
     * A tap on number [d]. Normally it fills the selected cell. In fast input it always becomes
     * the active (highlighted) number, and if an empty cell was selected it also goes there.
     * Tapping the active number again deselects it and the cell, so cells can be selected
     * without filling them.
     */
    fun tapDigit(d: Int): GameState {
        if (!fastInput) return input(d)
        if (d !in 1..puzzle.size) return this
        if (activeDigit == d) return copy(activeDigit = null, selected = null)
        val target = selected?.takeIf { activeDigit == null && values[it] == 0 && !isLocked(it) }
        val placed = if (target != null) input(d) else this
        return if (!notesMode && placed.remaining(d) == 0) placed.copy(activeDigit = null) else placed.copy(activeDigit = d)
    }

    /**
     * A tap on cell [i]. It always selects the cell. In fast input with a number selected it also
     * fills the cell with that number (or toggles the note in notes mode); tapping a cell that
     * already holds the number clears it. The number is deselected once all of it is placed.
     */
    fun tapCell(i: Int): GameState {
        val d = activeDigit
        val picked = select(i)
        if (!fastInput || d == null || isLocked(i)) return picked
        if (!notesMode && values[i] == d) return picked.erase()
        val next = picked.input(d)
        return if (!notesMode && next.remaining(d) == 0) next.copy(activeDigit = null) else next
    }

    /** Applies the fast input setting; turning it off clears the selected number. */
    fun withFastInput(enabled: Boolean) = copy(fastInput = enabled, activeDigit = activeDigit.takeIf { enabled })

    fun input(d: Int): GameState {
        val i = selected ?: return this
        if (isLocked(i) || d !in 1..puzzle.size) return this
        if (notesMode) {
            if (values[i] != 0) return this
            return copy(
                notes = notes.toMutableList().also { it[i] = it[i] xor (1 shl (d - 1)) },
                history = pushed(),
            )
        }
        if (values[i] == d) return this
        val placed = copy(values = values.toMutableList().also { it[i] = d })
        // A mistake is a move that breaks a rule, not a number that merely differs from the solution.
        val conflict = placed.isConflict(i)
        val newNotes = notes.toMutableList()
        newNotes[i] = 0
        if (autoRemoveNotes && !(conflict && revealMistakes)) clearNotes(newNotes, i, d)
        return placed.copy(
            notes = newNotes,
            mistakes = mistakes + if (conflict) 1 else 0,
            history = pushed(),
        )
    }

    fun erase(): GameState {
        val i = selected ?: return this
        if (isLocked(i) || (values[i] == 0 && notes[i] == 0)) return this
        return copy(
            values = values.toMutableList().also { it[i] = 0 },
            notes = notes.toMutableList().also { it[i] = 0 },
            history = pushed(),
        )
    }

    fun undo(): GameState {
        val last = history.lastOrNull() ?: return this
        return copy(values = last.values, notes = last.notes, hinted = last.hinted, history = history.dropLast(1))
    }

    /** Reveals the selected cell, or the first empty/wrong cell when the selection is already right. */
    val hintsLeft: Int get() = (hintLimit - hints).coerceAtLeast(0)

    fun hint(): GameState {
        if (hintsLeft == 0) return this
        val target = selected?.takeIf { !isLocked(it) && values[it] != puzzle.solution[it] }
            ?: (0 until puzzle.cells).firstOrNull { values[it] != puzzle.solution[it] }
            ?: return this
        val d = puzzle.solution[target]
        val newNotes = notes.toMutableList()
        newNotes[target] = 0
        if (autoRemoveNotes) clearNotes(newNotes, target, d)
        return copy(
            values = values.toMutableList().also { it[target] = d },
            notes = newNotes,
            hinted = hinted + target,
            hints = hints + 1,
            selected = target,
            history = pushed(),
        )
    }

    private fun clearNotes(notes: MutableList<Int>, i: Int, d: Int) {
        val mask = (1 shl (d - 1)).inv()
        for (p in puzzle.peers[i]) notes[p] = notes[p] and mask
    }

    companion object {
        const val MAX_HISTORY = 200
    }
}
