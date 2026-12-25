package com.wesely.sudoku

import android.app.Activity
import androidx.compose.runtime.Composable
import com.wesely.sudoku.billing.PremiumAccess
import com.wesely.sudoku.ui.SettingsSection
import com.wesely.sudoku.ui.UpdateSection
import com.wesely.sudoku.update.UpdateManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** The GitHub Releases build: every variant is free and updates come from the in-app updater. */
object Distribution {
    const val DATA_NOTE = "Everything is stored on this device. The game works fully offline — " +
        "the internet is only used when you check for updates."

    private var updater: UpdateManager? = null

    fun updates(app: SudokuApp): UpdateManager = updater ?: UpdateManager(app).also { updater = it }

    fun premium(app: SudokuApp): PremiumAccess = AllUnlocked

    @Composable
    fun SettingsSections(app: SudokuApp) {
        SettingsSection("Updates") { UpdateSection(updates(app)) }
    }

    private object AllUnlocked : PremiumAccess {
        override val owned: StateFlow<Boolean> = MutableStateFlow(true)
        override val price: StateFlow<String?> = MutableStateFlow(null)
        override val message: StateFlow<String?> = MutableStateFlow(null)
        override val canPurchase = false
        override fun buy(activity: Activity) = Unit
        override fun restore() = Unit
        override fun clearMessage() = Unit
    }
}
