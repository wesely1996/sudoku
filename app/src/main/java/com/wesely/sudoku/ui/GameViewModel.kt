package com.wesely.sudoku.ui

import android.os.SystemClock
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wesely.sudoku.SudokuApp
import com.wesely.sudoku.core.Daily
import com.wesely.sudoku.core.Difficulty
import com.wesely.sudoku.core.Variant
import com.wesely.sudoku.core.GameState
import com.wesely.sudoku.core.Hints
import com.wesely.sudoku.data.GameKind
import com.wesely.sudoku.data.SavedGame
import com.wesely.sudoku.data.WinResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate

data class GameUi(
    val kind: GameKind,
    val variant: Variant,
    val difficulty: Difficulty,
    val index: Int,
    val date: LocalDate?,
    val game: GameState,
    val elapsedMs: Long,
    val paused: Boolean = false,
    val win: WinResult? = null,
)

class GameViewModel(
    private val app: SudokuApp,
    private val kind: GameKind,
    variant: Variant?,
    difficulty: Difficulty?,
    private val index: Int,
) : ViewModel() {
    private val store = app.store
    private val _ui = MutableStateFlow<GameUi?>(null)
    val ui: StateFlow<GameUi?> = _ui.asStateFlow()

    /** Set when this puzzle cannot be started today: the first day it becomes available again. */
    private val _blockedUntil = MutableStateFlow<LocalDate?>(null)
    val blockedUntil: StateFlow<LocalDate?> = _blockedUntil.asStateFlow()

    private var accumulatedMs = 0L
    private var runningSince: Long? = null
    private var userPaused = false
    private var inForeground = false
    private var ticker: Job? = null

    init {
        viewModelScope.launch {
            val date = if (kind == GameKind.DAILY) LocalDate.now() else null
            val pick = date?.let { store.dailyPick(it) }
            val v = pick?.variant ?: variant!!
            val d = pick?.difficulty ?: difficulty!!
            val puzzle = withContext(Dispatchers.Default) {
                if (date != null) app.puzzles.daily(date, pick!!) else app.puzzles.level(v, d, index)
            }
            val settings = store.settings.value
            var game = GameState(
                puzzle,
                revealMistakes = settings.showMistakes,
                autoRemoveNotes = settings.autoRemoveNotes,
                fastInput = settings.fastInput,
                hintLimit = Hints.perGame(d),
            )
            val saved = if (kind == GameKind.DAILY) store.savedDaily.value else store.savedLevel(v)
            val matches = saved != null && saved.difficulty == d.id && saved.variant == v.id &&
                saved.values.size == puzzle.cells &&
                (if (kind == GameKind.DAILY) saved.date == date.toString() else saved.index == index)
            if (matches) {
                game = game.copy(
                    values = saved.values,
                    notes = saved.notes,
                    hinted = saved.hinted.toSet(),
                    mistakes = saved.mistakes,
                    hints = saved.hints,
                )
                accumulatedMs = saved.elapsedMs
            } else {
                // Each level can be attempted once a week; the daily challenge once a day.
                val blocked = if (date != null) {
                    if (store.daily.value.containsKey(date.toString())) date.plusDays(1) else null
                } else {
                    store.availableFrom(v, d, index)
                }
                if (blocked != null) {
                    _blockedUntil.value = blocked
                    return@launch
                }
                if (kind == GameKind.LEVEL) {
                    if (saved != null) store.recordAbandon(saved)
                    store.recordAttempt(v, d, index)
                }
                store.recordStart(kind, v, d)
            }
            _ui.value = GameUi(kind, v, d, index, date, game, accumulatedMs)
            save()
            updateClock()
        }
    }

    private fun elapsed(): Long = accumulatedMs + (runningSince?.let { SystemClock.elapsedRealtime() - it } ?: 0L)

    private fun updateClock() {
        val ui = _ui.value ?: return
        val shouldRun = inForeground && !userPaused && ui.win == null
        if (shouldRun && runningSince == null) {
            runningSince = SystemClock.elapsedRealtime()
            ticker = viewModelScope.launch {
                while (isActive) {
                    _ui.update { it?.copy(elapsedMs = elapsed()) }
                    delay(250)
                }
            }
        } else if (!shouldRun && runningSince != null) {
            accumulatedMs = elapsed()
            runningSince = null
            ticker?.cancel()
            _ui.update { it?.copy(elapsedMs = accumulatedMs) }
        }
        _ui.update { it?.copy(paused = userPaused) }
    }

    fun onForeground(visible: Boolean) {
        inForeground = visible
        updateClock()
        if (!visible) save()
    }

    fun togglePause() {
        userPaused = !userPaused
        updateClock()
        save()
    }

    fun refreshSettings() {
        val s = store.settings.value
        _ui.update {
            it?.copy(
                game = it.game.copy(revealMistakes = s.showMistakes, autoRemoveNotes = s.autoRemoveNotes)
                    .withFastInput(s.fastInput),
            )
        }
    }

    private fun act(transform: (GameState) -> GameState) {
        val ui = _ui.value ?: return
        if (ui.paused || ui.win != null) return
        val game = transform(ui.game)
        if (game == ui.game) return
        _ui.value = ui.copy(game = game)
        when {
            game.isSolved -> finish()
            // Selecting a cell or toggling notes mode isn't saved, so don't write for it.
            !game.sameProgress(ui.game) -> save()
        }
    }

    fun select(i: Int) = act { it.tapCell(i) }
    fun input(d: Int) = act { it.tapDigit(d) }
    fun erase() = act { it.erase() }
    fun undo() = act { it.undo() }
    fun hint() = act { it.hint() }
    fun toggleNotes() = act { it.toggleNotesMode() }

    private fun finish() {
        val ui = _ui.value ?: return
        accumulatedMs = elapsed()
        runningSince = null
        ticker?.cancel()
        val result = store.recordWin(
            kind, ui.variant, ui.difficulty, index, ui.date, accumulatedMs, ui.game.mistakes, ui.game.hints,
        )
        _ui.value = ui.copy(elapsedMs = accumulatedMs, win = result, game = ui.game.copy(selected = null, activeDigit = null))
    }

    private fun save() {
        val ui = _ui.value ?: return
        if (ui.win != null) return
        store.saveGame(
            SavedGame(
                kind = kind,
                difficulty = ui.difficulty.id,
                variant = ui.variant.id,
                index = index,
                date = ui.date?.toString(),
                values = ui.game.values,
                notes = ui.game.notes,
                hinted = ui.game.hinted.toList(),
                elapsedMs = elapsed(),
                mistakes = ui.game.mistakes,
                hints = ui.game.hints,
            )
        )
    }

    override fun onCleared() {
        save()
    }
}
