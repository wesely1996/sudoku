package com.wesely.sudoku

import android.app.Application
import com.wesely.sudoku.data.AppStore
import com.wesely.sudoku.data.PuzzleRepository
import com.wesely.sudoku.reminder.DailyReminder
import com.wesely.sudoku.ui.AppIcon

class SudokuApp : Application() {
    lateinit var store: AppStore
        private set
    lateinit var puzzles: PuzzleRepository
        private set

    override fun onCreate() {
        super.onCreate()
        store = AppStore(this)
        puzzles = PuzzleRepository(assets)
        // Keep the launcher icon in step with the theme (e.g. after a backup restore).
        AppIcon.apply(this, store.settings.value.theme)
        DailyReminder.createChannel(this)
        DailyReminder.schedule(this)
    }
}
