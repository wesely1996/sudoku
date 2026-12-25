package com.wesely.sudoku.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.wesely.sudoku.core.Variant
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wesely.sudoku.core.Difficulty
import com.wesely.sudoku.data.SavedGame

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimpleTopBar(title: String, onBack: () -> Unit) {
    TopAppBar(
        title = { Text(title) },
        navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } },
        colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
    )
}

@Composable
fun IconBadge(icon: ImageVector, tint: Color = MaterialTheme.colorScheme.primary) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.size(42.dp),
    ) {
        Box(contentAlignment = Alignment.Center) { Icon(icon, null, tint = tint) }
    }
}

@Composable
fun StatRow(icon: ImageVector, label: String, value: String) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon)
            Spacer(Modifier.width(14.dp))
            Text(label, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            Text(value, style = MaterialTheme.typography.titleLarge)
        }
    }
}

val StarGold = Color(0xFFF2B01E)

/** Shows [stars] filled stars out of [max]. */
@Composable
fun StarRow(
    stars: Int,
    size: Dp = 16.dp,
    max: Int = com.wesely.sudoku.core.Stars.MAX,
    tint: Color = StarGold,
    emptyTint: Color = tint.copy(alpha = 0.35f),
) {
    Row {
        for (i in 1..max) {
            Icon(
                if (i <= stars) Icons.Filled.Star else Icons.Outlined.StarOutline,
                contentDescription = null,
                tint = if (i <= stars) tint else emptyTint,
                modifier = Modifier.size(size),
            )
        }
    }
}

/**
 * Starting a different level while one is in progress throws the old game away,
 * so ask first. Returns a function that starts a level (possibly after confirmation).
 */
@Composable
fun rememberLevelStarter(saved: SavedGame?, start: (Difficulty, Int) -> Unit): (Difficulty, Int) -> Unit {
    var pending by remember { mutableStateOf<Pair<Difficulty, Int>?>(null) }
    pending?.let { (d, i) ->
        AlertDialog(
            onDismissRequest = { pending = null },
            title = { Text("Start a new game?") },
            text = {
                Text(
                    "Your game in progress (${saved?.difficultyEnum?.label} · Level ${(saved?.index ?: 0) + 1}) " +
                        "will be lost, your win streak reset, and that level stays locked for a week."
                )
            },
            confirmButton = {
                Button(onClick = { pending = null; start(d, i) }) { Text("Start new") }
            },
            dismissButton = { TextButton(onClick = { pending = null }) { Text("Cancel") } },
        )
    }
    return { d, i ->
        if (saved == null || (saved.difficulty == d.id && saved.index == i)) start(d, i) else pending = d to i
    }
}

/** `<  CLASSIC  >`: cycles through the variants. */
@Composable
fun VariantSelector(variant: Variant, locked: Boolean = false, onChange: (Variant) -> Unit) {
    val all = Variant.entries
    fun step(delta: Int) = onChange(all[(all.indexOf(variant) + delta + all.size) % all.size])
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { step(-1) }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Previous variant", modifier = Modifier.size(32.dp))
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (locked) {
                    Icon(
                        Icons.Outlined.Lock,
                        "Locked",
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    variant.label,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 2.sp,
                )
            }
            Text(
                if (locked) "Premium · ${variant.description}" else variant.description,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = { step(1) }) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Next variant", modifier = Modifier.size(32.dp))
        }
    }
}
