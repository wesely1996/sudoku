package com.wesely.sudoku.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wesely.sudoku.update.UpdateManager
import com.wesely.sudoku.update.UpdateState
import kotlinx.coroutines.launch

/** The "Check for updates" card of the GitHub build. */
@Composable
internal fun UpdateSection(updates: UpdateManager) {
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
        UpdateState.Checking -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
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
