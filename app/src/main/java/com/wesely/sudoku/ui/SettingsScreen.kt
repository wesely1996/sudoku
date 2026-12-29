package com.wesely.sudoku.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import com.wesely.sudoku.BuildConfig
import com.wesely.sudoku.R
import com.wesely.sudoku.SudokuApp
import com.wesely.sudoku.data.Settings
import com.wesely.sudoku.data.ThemeMode
import android.Manifest
import android.content.Intent
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.wesely.sudoku.core.Reminder
import com.wesely.sudoku.reminder.DailyReminder
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(app: SudokuApp, onBack: () -> Unit) {
    val settings by app.store.settings.collectAsStateWithLifecycle()
    var confirmReset by remember { mutableStateOf(false) }
    fun update(t: (Settings) -> Settings) = app.store.updateSettings(t)

    Scaffold(
        topBar = { SimpleTopBar("Settings", onBack) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(Modifier.widthIn(max = 520.dp)) {
                SettingsSection("Appearance") {
                    val context = LocalContext.current
                    ThemeDropdown(settings.theme) { mode ->
                        update { it.copy(theme = mode) }
                        AppIcon.apply(context, mode)
                    }
                    if (settings.theme == ThemeMode.PINK) {
                        Text(
                            "The app icon turns pink too. Your launcher may take a moment to update it.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp),
                        )
                    }
                }
                SettingsSection("Gameplay") {
                    Toggle("Show mistakes", "Mark numbers that break a rule in red. Only moves that break a rule count as mistakes, shown or not", settings.showMistakes) { v ->
                        update { it.copy(showMistakes = v) }
                    }
                    Toggle("Highlight same numbers", null, settings.highlightSameNumbers) { v ->
                        update { it.copy(highlightSameNumbers = v) }
                    }
                    Toggle("Highlight row, column and box", null, settings.highlightArea) { v ->
                        update { it.copy(highlightArea = v) }
                    }
                    Toggle("Auto-remove notes", "Clear notes when a number is placed", settings.autoRemoveNotes) { v ->
                        update { it.copy(autoRemoveNotes = v) }
                    }
                    Toggle(
                        "Fast input",
                        "Pick a number first, then tap cells to fill them. It stays selected until you pick another; tap it again to deselect it and play as usual",
                        settings.fastInput,
                    ) { v -> update { it.copy(fastInput = v) } }
                    Toggle("Show timer", null, settings.showTimer) { v -> update { it.copy(showTimer = v) } }
                    Toggle("Keep screen on", "While playing", settings.keepScreenOn) { v -> update { it.copy(keepScreenOn = v) } }
                }
                SettingsSection("Daily reminder") { ReminderSettings(app, settings) }
                SettingsSection("Data") {
                    OutlinedButton(onClick = { confirmReset = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Reset statistics")
                    }
                    Text(
                        "Everything is stored on this device and the game works fully offline.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                }
                SettingsSection("About") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painterResource(R.drawable.studio_emblem),
                            contentDescription = null,
                            modifier = Modifier.size(56.dp),
                        )
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(APP_NAME, style = MaterialTheme.typography.titleMedium)
                            Text("by $STUDIO_NAME", style = MaterialTheme.typography.bodyMedium)
                            Text(
                                "Version ${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset statistics?") },
            text = { Text("All statistics will be cleared. Solved levels stay solved.") },
            confirmButton = {
                Button(onClick = { app.store.resetStatistics(); confirmReset = false }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Text(
        title,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.secondary,
        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp, start = 4.dp),
    )
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(16.dp)) { content() }
    }
}

@Composable
private fun Toggle(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

/** Daily challenge reminder: on/off (asks for the notification permission when needed) and the time. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderSettings(app: SudokuApp, settings: Settings) {
    val context = LocalContext.current
    var canNotify by remember { mutableStateOf(DailyReminder.canNotify(context)) }
    var pickTime by remember { mutableStateOf(false) }
    fun set(enabled: Boolean) {
        app.store.updateSettings { it.copy(dailyReminder = enabled, notificationsAsked = true) }
        DailyReminder.schedule(app)
    }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        canNotify = granted
        set(granted)
    }
    // Re-check when coming back from Android's settings.
    LifecycleResumeEffect(Unit) {
        canNotify = DailyReminder.canNotify(context)
        onPauseOrDispose { }
    }

    Toggle(
        "Daily challenge reminder",
        "A notification at ${Reminder.label(settings.reminderMinute)} if today's daily isn't solved yet",
        settings.dailyReminder && canNotify,
    ) { on ->
        if (on && !canNotify && Build.VERSION.SDK_INT >= 33) ask.launch(Manifest.permission.POST_NOTIFICATIONS) else set(on)
    }
    if (settings.dailyReminder && canNotify) {
        Row(
            Modifier.fillMaxWidth().clickable { pickTime = true }.padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Reminder time", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
            Text(Reminder.label(settings.reminderMinute), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
        }
    }
    if (settings.dailyReminder && !canNotify) {
        Text(
            "Notifications are turned off for $APP_NAME in Android settings.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
        TextButton(onClick = {
            context.startActivity(
                Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName),
            )
        }) { Text("Open notification settings") }
    }

    if (pickTime) {
        val state = rememberTimePickerState(
            initialHour = settings.reminderMinute / 60,
            initialMinute = settings.reminderMinute % 60,
            is24Hour = DateFormat.is24HourFormat(context),
        )
        AlertDialog(
            onDismissRequest = { pickTime = false },
            title = { Text("Reminder time") },
            text = { TimePicker(state) },
            confirmButton = {
                TextButton(onClick = {
                    app.store.updateSettings { it.copy(reminderMinute = state.hour * 60 + state.minute) }
                    DailyReminder.schedule(app)
                    pickTime = false
                }) { Text("Set") }
            },
            dismissButton = { TextButton(onClick = { pickTime = false }) { Text("Cancel") } },
        )
    }
}

private val ThemeMode.label: String get() = name.lowercase().replaceFirstChar { it.uppercase() }

/** Theme picker: a dropdown (System, Light, Dark, Pink), like the one on the Statistics screen. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThemeDropdown(current: ThemeMode, onPick: (ThemeMode) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = current.label,
            onValueChange = {},
            readOnly = true,
            label = { Text("Theme") },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded) },
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable).fillMaxWidth(),
        )
        ExposedDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false },
                    // Shadow and outline so the open menu stands out from the page behind it.
                    shape = RoundedCornerShape(14.dp),
                    containerColor = MaterialTheme.colorScheme.surface,
                    shadowElevation = 8.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                ) {
            ThemeMode.entries.forEach { mode ->
                DropdownMenuItem(
                    text = { Text(mode.label) },
                    onClick = { onPick(mode); expanded = false },
                    contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                )
            }
        }
    }
}
