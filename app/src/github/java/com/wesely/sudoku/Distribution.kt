package com.wesely.sudoku

import androidx.compose.runtime.Composable
import com.wesely.sudoku.ui.SettingsSection
import com.wesely.sudoku.ui.UpdateSection
import com.wesely.sudoku.update.UpdateManager

/** The GitHub Releases build: updates come from the in-app updater. */
object Distribution {
    const val DATA_NOTE = "Everything is stored on this device. The game works fully offline — " +
        "the internet is only used when you check for updates."

    private var updater: UpdateManager? = null

    fun updates(app: SudokuApp): UpdateManager = updater ?: UpdateManager(app).also { updater = it }

    @Composable
    fun SettingsSections(app: SudokuApp) {
        SettingsSection("Updates") { UpdateSection(updates(app)) }
    }
}
