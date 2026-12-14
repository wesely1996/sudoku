package com.wesely.sudoku.ui

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Icon
import androidx.compose.runtime.remember
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import com.wesely.sudoku.core.Attempts
import com.wesely.sudoku.core.Stars
import com.wesely.sudoku.core.Variant
import com.wesely.sudoku.data.Keys
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wesely.sudoku.SudokuApp
import com.wesely.sudoku.core.Difficulty

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LevelsScreen(app: SudokuApp, variant: Variant, onBack: () -> Unit, onPlayLevel: (Variant, Difficulty, Int) -> Unit) {
    val progress by app.store.progress.collectAsStateWithLifecycle()
    val savedLevels by app.store.savedLevels.collectAsStateWithLifecycle()
    val saved = savedLevels[variant]
    val stars by app.store.stars.collectAsStateWithLifecycle()
    val attempts by app.store.attempts.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val today = remember { LocalDate.now() }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val difficulty = Difficulty.entries[tab]
    val startLevel = rememberLevelStarter(saved) { d, i -> onPlayLevel(variant, d, i) }

    Scaffold(
        topBar = { SimpleTopBar("Levels · ${variant.displayName}", onBack) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            PrimaryTabRow(selectedTabIndex = tab, containerColor = MaterialTheme.colorScheme.background) {
                Difficulty.entries.forEachIndexed { i, d ->
                    Tab(selected = tab == i, onClick = { tab = i }, text = { Text(d.label) })
                }
            }
            val key = Keys.level(variant, difficulty)
            val solved = progress[key].orEmpty()
            val count = app.puzzles.count(variant, difficulty)
            val levelStars = stars[key].orEmpty()
            Row(
                Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "${solved.size} / $count solved",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                StarRow(1, size = 14.dp, max = 1)
                Text(
                    " ${levelStars.values.sum()} / ${count * Stars.MAX}",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                "Each level can be attempted once a week.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, top = 2.dp),
            )
            key(variant, difficulty) {
                val state = rememberLazyGridState()
                LaunchedEffect(Unit) {
                    val next = (0 until count).firstOrNull { it !in solved } ?: 0
                    state.scrollToItem((next - 10).coerceAtLeast(0))
                }
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(64.dp),
                    state = state,
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    items((0 until count).toList(), key = { it }) { i ->
                        val inProgress = saved?.difficulty == difficulty.id && saved?.index == i
                        val lockedUntil = if (inProgress) {
                            null
                        } else {
                            Attempts.availableFrom(attempts[key]?.get(i)?.let(LocalDate::parse), today)
                        }
                        LevelCell(
                            index = i,
                            solved = i in solved,
                            stars = levelStars[i.toString()] ?: 0,
                            inProgress = inProgress,
                            lockedDays = lockedUntil?.let { ChronoUnit.DAYS.between(today, it) },
                        ) {
                            if (lockedUntil != null) {
                                val day = lockedUntil.format(DateTimeFormatter.ofPattern("EEEE"))
                                Toast.makeText(context, "Already attempted this week. Available again on $day.", Toast.LENGTH_SHORT).show()
                            } else {
                                startLevel(difficulty, i)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LevelCell(
    index: Int,
    solved: Boolean,
    stars: Int,
    inProgress: Boolean,
    lockedDays: Long?,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val locked = lockedDays != null
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (solved) scheme.primary else scheme.surface,
        contentColor = if (solved) scheme.onPrimary else scheme.onSurface,
        border = if (inProgress) BorderStroke(2.dp, scheme.secondary) else null,
        shadowElevation = if (solved || locked) 0.dp else 1.dp,
        modifier = Modifier.aspectRatio(1f).alpha(if (locked) 0.55f else 1f),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${index + 1}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (solved) StarRow(stars, size = 11.dp)
                if (locked) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Lock, null, modifier = Modifier.size(11.dp))
                        Text(" ${lockedDays}d", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}
