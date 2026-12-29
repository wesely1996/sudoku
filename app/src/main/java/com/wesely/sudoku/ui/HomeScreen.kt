package com.wesely.sudoku.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.IconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material.icons.outlined.School
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wesely.sudoku.R
import com.wesely.sudoku.SudokuApp
import com.wesely.sudoku.core.Difficulty
import com.wesely.sudoku.core.Stars
import com.wesely.sudoku.core.Variant
import com.wesely.sudoku.data.Keys
import com.wesely.sudoku.data.AppStore
import com.wesely.sudoku.core.formatTime
import com.wesely.sudoku.data.StatsCategory
import com.wesely.sudoku.data.ThemeMode
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun HomeScreen(
    app: SudokuApp,
    onPlayLevel: (Variant, Difficulty, Int) -> Unit,
    onDaily: () -> Unit,
    onLevels: (Variant) -> Unit,
    onHowToPlay: (Variant) -> Unit,
    onStats: () -> Unit,
    onSettings: () -> Unit,
) {
    val store = app.store
    val settings by store.settings.collectAsStateWithLifecycle()
    val variant = Variant.fromId(settings.variant)
    val savedLevels by store.savedLevels.collectAsStateWithLifecycle()
    val saved = savedLevels[variant]
    val progress by store.progress.collectAsStateWithLifecycle()
    val daily by store.daily.collectAsStateWithLifecycle()
    val savedDaily by store.savedDaily.collectAsStateWithLifecycle()
    val stats by store.stats.collectAsStateWithLifecycle()
    val stars by store.stars.collectAsStateWithLifecycle()
    val attempts by store.attempts.collectAsStateWithLifecycle()
    val startLevel = rememberLevelStarter(saved) { d, i -> onPlayLevel(variant, d, i) }

    Column(
        Modifier
            .fillMaxSize()
            .systemBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 520.dp)) {
            Spacer(Modifier.height(20.dp))
            Image(
                painterResource(if (settings.theme == ThemeMode.PINK) R.drawable.logo_emblem_pink else R.drawable.logo_emblem),
                contentDescription = null,
                modifier = Modifier.size(120.dp).align(Alignment.CenterHorizontally),
            )
            Spacer(Modifier.height(6.dp))
            Text(
                APP_NAME.uppercase(),
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 3.sp,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.align(Alignment.CenterHorizontally).semantics { heading() },
            )
            Spacer(Modifier.height(16.dp))

            // Daily challenge
            val today = LocalDate.now()
            val dailyPick = remember(today) { store.dailyPick(today) }
            val todayTime = daily[today.toString()]
            val dailyInProgress = savedDaily?.date == today.toString()
            val streak = stats[StatsCategory.DAILY.key]?.let { s ->
                val last = s.lastWinDate?.let(LocalDate::parse)
                if (last == today || last == today.minusDays(1)) s.currentStreak else 0
            } ?: 0
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.fillMaxWidth(),
                onClick = { if (todayTime == null) onDaily() },
            ) {
                Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.CalendarMonth, null, modifier = Modifier.size(32.dp))
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Daily Challenge", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${today.format(DateTimeFormatter.ofPattern("EEEE, MMM d"))} · ${dailyPick.variant.displayName} · ${dailyPick.difficulty.label}",
                            style = MaterialTheme.typography.labelMedium,
                        )
                        if (streak > 0) {
                            Text("$streak day streak", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                    if (todayTime != null) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Filled.CheckCircle, "Completed")
                            Text(formatTime(todayTime), style = MaterialTheme.typography.labelLarge)
                            StarRow(stars[AppStore.DAILY_KEY]?.get(today.toString()) ?: 0, size = 14.dp)
                        }
                    } else {
                        Text(if (dailyInProgress) "Continue" else "Play", style = MaterialTheme.typography.labelLarge)
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, null)
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            VariantSelector(variant) { v -> store.updateSettings { it.copy(variant = v.id) } }
            Spacer(Modifier.height(8.dp))
            val tutorial by store.tutorial.collectAsStateWithLifecycle()
            val course = tutorial[variant.id]
            FilledTonalButton(
                onClick = { onHowToPlay(variant) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                shape = RoundedCornerShape(16.dp),
            ) {
                Icon(Icons.Outlined.School, null)
                Spacer(Modifier.width(8.dp))
                Text(
                    when {
                        course == null -> "How to play ${variant.displayName}"
                        course.completed.size >= lessonsFor(app, variant).size -> "How to play ${variant.displayName} · review"
                        else -> "How to play · continue lesson ${course.lesson + 1}"
                    },
                    style = MaterialTheme.typography.titleSmall,
                )
            }
            Spacer(Modifier.height(12.dp))
            // Continue
            saved?.let { s ->
                Spacer(Modifier.height(4.dp))
                Button(
                    onClick = { onPlayLevel(variant, s.difficultyEnum, s.index) },
                    modifier = Modifier.fillMaxWidth().height(64.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                ) {
                    Icon(Icons.Filled.PlayArrow, null)
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Continue", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "${s.difficultyEnum.label} · Level ${s.index + 1} · ${formatTime(s.elapsedMs)}",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Text("New game", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(10.dp))
            for (d in Difficulty.entries) {
                val solved = progress[Keys.level(variant, d)]?.size ?: 0
                val total = 1000
                val next = remember(variant, d, saved, attempts, progress) { store.nextLevel(variant, d, app.puzzles.count(variant, d)) }
                val earned = stars[Keys.level(variant, d)]?.values?.sum() ?: 0
                Surface(
                    onClick = { if (next != null) startLevel(d, next) },
                    enabled = next != null,
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    shadowElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                ) {
                    Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(d.label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Text(
                                if (next != null) "Level ${next + 1}" else "All attempted this week",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { solved / total.toFloat() },
                            modifier = Modifier.fillMaxWidth().height(6.dp),
                            color = MaterialTheme.colorScheme.secondary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                            drawStopIndicator = {},
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "$solved / $total solved",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f),
                            )
                            StarRow(1, size = 12.dp, max = 1)
                            Text(
                                " $earned / ${total * Stars.MAX}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NavButton(Icons.Outlined.GridView, "Levels", { onLevels(variant) }, Modifier.weight(1f))
                NavButton(Icons.Outlined.BarChart, "Statistics", onStats, Modifier.weight(1f))
                NavButton(Icons.Outlined.Settings, "Settings", onSettings, Modifier.weight(1f))
            }
            Spacer(Modifier.height(24.dp))
            StudioMark(Modifier.align(Alignment.CenterHorizontally))
            Spacer(Modifier.height(16.dp))
        }
    }
}

/** "Nightlight Studio" with its emblem, at the bottom of Home. */
@Composable
private fun StudioMark(modifier: Modifier) {
    Row(modifier.semantics(mergeDescendants = true) {}, verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(R.drawable.studio_emblem), contentDescription = null, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(8.dp))
        Text(
            "by $STUDIO_NAME",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun NavButton(icon: ImageVector, label: String, onClick: () -> Unit, modifier: Modifier) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.height(72.dp),
        shape = RoundedCornerShape(18.dp),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(4.dp),
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, null)
            Spacer(Modifier.height(4.dp))
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}
