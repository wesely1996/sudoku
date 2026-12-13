package com.wesely.sudoku.ui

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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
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
import com.wesely.sudoku.SudokuApp
import com.wesely.sudoku.data.Settings
import com.wesely.sudoku.data.ThemeMode
import com.wesely.sudoku.update.UpdateState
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
                Section("Appearance") {
                    Text("Theme", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(bottom = 8.dp))
                    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                        ThemeMode.entries.forEachIndexed { i, mode ->
                            SegmentedButton(
                                selected = settings.theme == mode,
                                onClick = { update { it.copy(theme = mode) } },
                                shape = SegmentedButtonDefaults.itemShape(i, ThemeMode.entries.size),
                            ) {
                                Text(mode.name.lowercase().replaceFirstChar { it.uppercase() })
                            }
                        }
                    }
                }
                Section("Gameplay") {
                    Toggle("Show mistakes", "Mark wrong numbers in red (mistakes always count for stars)", settings.showMistakes) { v ->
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
                    Toggle("Show timer", null, settings.showTimer) { v -> update { it.copy(showTimer = v) } }
                    Toggle("Keep screen on", "While playing", settings.keepScreenOn) { v -> update { it.copy(keepScreenOn = v) } }
                }
                Section("Updates") { UpdateSection(app) }
                Section("Data") {
                    OutlinedButton(onClick = { confirmReset = true }, modifier = Modifier.fillMaxWidth()) {
                        Text("Reset statistics")
                    }
                    Text(
                        "Everything is stored on this device. The game works fully offline — " +
                            "the internet is only used when you check for updates.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 10.dp),
                    )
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
private fun Section(title: String, content: @Composable () -> Unit) {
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

@Composable
private fun UpdateSection(app: SudokuApp) {
    val updates = app.updates
    val state by updates.state.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Outlined.SystemUpdate, null)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text("Version ${updates.currentVersion}", style = MaterialTheme.typography.bodyLarge)
            Text(
                when (val s = state) {
                    UpdateState.Idle -> "Tap to look for a newer version"
                    UpdateState.Checking -> "Checking…"
                    UpdateState.UpToDate -> "You have the latest version"
                    is UpdateState.Available -> "Version ${s.info.version} is available"
                    is UpdateState.Downloading -> "Downloading ${s.info.version}… ${(s.progress * 100).toInt()}%"
                    is UpdateState.ReadyToInstall -> "Version ${s.info.version} downloaded"
                    is UpdateState.Failed -> s.message
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (state is UpdateState.Failed) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    Spacer(Modifier.height(12.dp))
    when (val s = state) {
        UpdateState.Checking -> Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center) {
            CircularProgressIndicator(Modifier.size(28.dp))
        }
        is UpdateState.Downloading -> LinearProgressIndicator(progress = { s.progress }, modifier = Modifier.fillMaxWidth())
        is UpdateState.Available -> {
            if (s.info.notes.isNotBlank()) {
                HorizontalDivider()
                Text(
                    s.info.notes.take(600),
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }
            Button(onClick = { scope.launch { updates.download(s.info) } }, modifier = Modifier.fillMaxWidth()) {
                Text("Download and install")
            }
        }
        is UpdateState.ReadyToInstall -> Button(onClick = { updates.install(s.file) }, modifier = Modifier.fillMaxWidth()) {
            Text("Install")
        }
        else -> OutlinedButton(onClick = { scope.launch { updates.check() } }, modifier = Modifier.fillMaxWidth()) {
            Text("Check for updates")
        }
    }
}
