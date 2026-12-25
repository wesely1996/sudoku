package com.wesely.sudoku

import androidx.compose.runtime.Composable

/** The Google Play build: Google Play installs the updates, so there is no in-app updater. */
object Distribution {
    const val DATA_NOTE = "Everything is stored on this device and the game works fully offline. " +
        "Updates come from Google Play."

    @Composable
    @Suppress("UNUSED_PARAMETER")
    fun SettingsSections(app: SudokuApp) = Unit
}
