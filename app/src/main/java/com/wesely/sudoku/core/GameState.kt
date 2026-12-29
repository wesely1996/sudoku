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
    /** When mistakes are not shown, a wrong number still clears notes so it doesn't give itself away. */
    val revealMistakes: Boolean = true,
    val autoRemoveNotes: Boolean = true,
    /** Fast input (number first): a tapped number stays selected and fills every cell tapped next. */
    val fastInput: Boolean = false,
    /** The number selected in fast input, if any. Not saved, like [selected]. */
    val activeDigit: Int? = null,
) {
    fun isGiven(i: Int) = puzzle.givens[i] != 0
    fun isLocked(i: Int) = isGiven(i) || i in hinted
    fun isWrong(i: Int) = values[i] != 0 && values[i] != puzzle.solution[i]
    val isSolved: Boolean get() = (0 until puzzle.cells).all { values[it] == puzzle.solution[it] }

    /** How many of digit [d] still have to be placed correctly. */
    fun remaining(d: Int): Int = puzzle.size - (0 until puzzle.cells).count { values[it] == d && !isWrong(it) }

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
     * A tap on number [d]. Normally it fills the selected cell. In fast input it selects [d]
     * instead, until another number is tapped (tapping [d] again deselects it).
     */
    fun tapDigit(d: Int): GameState {
        if (!fastInput) return input(d)
        if (d !in 1..puzzle.size) return this
        return copy(activeDigit = if (activeDigit == d) null else d)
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
        val wrong = d != puzzle.solution[i]
        val newNotes = notes.toMutableList()
        newNotes[i] = 0
        if (autoRemoveNotes && !(wrong && revealMistakes)) clearNotes(newNotes, i, d)
        return copy(
            values = values.toMutableList().also { it[i] = d },
            notes = newNotes,
            mistakes = mistakes + if (wrong) 1 else 0,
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
    fun hint(): GameState {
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
