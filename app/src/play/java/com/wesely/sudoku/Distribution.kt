package com.wesely.sudoku

import androidx.compose.runtime.Composable
import com.wesely.sudoku.billing.PlayPremium
import com.wesely.sudoku.billing.PremiumAccess
import com.wesely.sudoku.ui.PremiumSettingsCard
import com.wesely.sudoku.ui.SettingsSection

/**
 * The Google Play build: Jigsaw and Diagonal X are a one-time purchase through Play Billing,
 * and Google Play installs the updates (there is no in-app updater).
 */
object Distribution {
    const val DATA_NOTE = "Everything is stored on this device and the game works fully offline. " +
        "Purchases are handled by Google Play; updates come from Google Play."

    fun premium(app: SudokuApp): PremiumAccess = PlayPremium(app, app.store)

    @Composable
    fun SettingsSections(app: SudokuApp) {
        SettingsSection("Premium variants") { PremiumSettingsCard(app.premium) }
    }
}
