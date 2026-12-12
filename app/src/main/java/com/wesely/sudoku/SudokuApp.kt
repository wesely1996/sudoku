package com.wesely.sudoku

import android.app.Application
import com.wesely.sudoku.data.AppStore
import com.wesely.sudoku.data.PuzzleRepository
import com.wesely.sudoku.update.UpdateManager

class SudokuApp : Application() {
    lateinit var store: AppStore
        private set
    lateinit var puzzles: PuzzleRepository
        private set
    lateinit var updates: UpdateManager
        private set

    override fun onCreate() {
        super.onCreate()
        store = AppStore(this)
        puzzles = PuzzleRepository(assets)
        updates = UpdateManager(this)
    }
}
