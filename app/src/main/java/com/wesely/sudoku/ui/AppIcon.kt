package com.wesely.sudoku.ui

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import com.wesely.sudoku.data.ThemeMode

/**
 * The launcher icon follows the theme: the Pink theme uses the pink logo. The manifest has two
 * launcher aliases of MainActivity (`.LauncherDefault`, `.LauncherPink`); exactly one is enabled.
 * Launchers may take a moment to show the new icon, and some move or drop a home-screen shortcut.
 */
object AppIcon {
    private const val DEFAULT = "com.wesely.sudoku.LauncherDefault"
    private const val PINK = "com.wesely.sudoku.LauncherPink"

    fun apply(context: Context, theme: ThemeMode) {
        val pm = context.packageManager
        val pink = theme == ThemeMode.PINK
        set(pm, context, PINK, pink)
        set(pm, context, DEFAULT, !pink)
    }

    private fun set(pm: PackageManager, context: Context, alias: String, enabled: Boolean) {
        val component = ComponentName(context.packageName, alias)
        val want = if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        val now = pm.getComponentEnabledSetting(component)
        val effective = if (now == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT) {
            // Manifest defaults: the default alias on, the pink one off.
            if (alias == DEFAULT) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        } else {
            now
        }
        if (effective != want) pm.setComponentEnabledSetting(component, want, PackageManager.DONT_KILL_APP)
    }
}
