package com.wesely.sudoku.ui

import androidx.compose.foundation.BorderStroke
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
import com.wesely.sudoku.core.formatTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LevelsScreen(app: SudokuApp, onBack: () -> Unit, onPlayLevel: (Difficulty, Int) -> Unit) {
    val progress by app.store.progress.collectAsStateWithLifecycle()
    val saved by app.store.savedLevel.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val difficulty = Difficulty.entries[tab]
    val startLevel = rememberLevelStarter(saved, onPlayLevel)

    Scaffold(
        topBar = { SimpleTopBar("Levels", onBack) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            PrimaryTabRow(selectedTabIndex = tab, containerColor = MaterialTheme.colorScheme.background) {
                Difficulty.entries.forEachIndexed { i, d ->
                    Tab(selected = tab == i, onClick = { tab = i }, text = { Text(d.label) })
                }
            }
            val solved = progress[difficulty.id].orEmpty()
            val count = app.puzzles.count(difficulty)
            Text(
                "${solved.size} / $count solved",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, top = 12.dp),
            )
            key(difficulty) {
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
                        val best = solved[i]
                        val inProgress = saved?.difficulty == difficulty.id && saved?.index == i
                        LevelCell(i, best, inProgress) { startLevel(difficulty, i) }
                    }
                }
            }
        }
    }
}

@Composable
private fun LevelCell(index: Int, bestMs: Long?, inProgress: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val solved = bestMs != null
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (solved) scheme.primary else scheme.surface,
        contentColor = if (solved) scheme.onPrimary else scheme.onSurface,
        border = if (inProgress) BorderStroke(2.dp, scheme.secondary) else null,
        shadowElevation = if (solved) 0.dp else 1.dp,
        modifier = Modifier.aspectRatio(1f),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("${index + 1}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (bestMs != null) Text(formatTime(bestMs), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}
