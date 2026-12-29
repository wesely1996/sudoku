package com.wesely.sudoku.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.LocalFireDepartment
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Percent
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wesely.sudoku.SudokuApp
import com.wesely.sudoku.core.Daily
import com.wesely.sudoku.core.Difficulty
import com.wesely.sudoku.core.Stars
import com.wesely.sudoku.core.Variant
import com.wesely.sudoku.data.Keys
import com.wesely.sudoku.data.AppStore
import java.time.LocalDate
import com.wesely.sudoku.core.formatTime
import com.wesely.sudoku.data.CategoryStats
import com.wesely.sudoku.data.StatsCategory

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatsScreen(app: SudokuApp, initialVariant: Variant, onBack: () -> Unit) {
    val stats by app.store.stats.collectAsStateWithLifecycle()
    val progress by app.store.progress.collectAsStateWithLifecycle()
    val daily by app.store.daily.collectAsStateWithLifecycle()
    val stars by app.store.stars.collectAsStateWithLifecycle()
    var variant by rememberSaveable { mutableStateOf(initialVariant) }
    var category by rememberSaveable { mutableStateOf(StatsCategory.OVERALL) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    val s = stats[Keys.stats(variant, category)] ?: CategoryStats()

    Scaffold(
        topBar = { SimpleTopBar("Statistics", onBack) },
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
            Column(Modifier.widthIn(max = 520.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                VariantSelector(variant) { variant = it }
                ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                    OutlinedTextField(
                        value = category.label,
                        onValueChange = {},
                        readOnly = true,
                        label = { Text("Show") },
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
                        StatsCategory.entries.forEach { c ->
                            DropdownMenuItem(
                                text = { Text(c.label) },
                                onClick = { category = c; expanded = false },
                                contentPadding = ExposedDropdownMenuDefaults.ItemContentPadding,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(2.dp))

                val difficulty = Difficulty.entries.firstOrNull { it.id == category.key }
                val solvedCount = when (category) {
                    StatsCategory.OVERALL -> Difficulty.entries.sumOf { progress[Keys.level(variant, it)]?.size ?: 0 }
                    StatsCategory.DAILY -> daily.size
                    else -> progress[Keys.level(variant, difficulty!!)]?.size ?: 0
                }
                val solvedLabel = when (category) {
                    StatsCategory.OVERALL -> "Levels solved"
                    StatsCategory.DAILY -> "Daily challenges solved"
                    else -> "Levels solved"
                }
                val solvedValue = when (category) {
                    StatsCategory.OVERALL -> "$solvedCount / ${Difficulty.entries.size * 1000}"
                    StatsCategory.DAILY -> "$solvedCount"
                    else -> "$solvedCount / 1000"
                }
                val streakUnit = if (category == StatsCategory.DAILY) "days" else "wins"

                StatRow(Icons.Outlined.PlayCircle, "Games started", "${s.started}")
                StatRow(Icons.Outlined.EmojiEvents, "Games won", "${s.won}")
                val dailyStars = stars[AppStore.DAILY_KEY].orEmpty()
                // Daily stars also count toward the variant and difficulty the daily was.
                fun dailyStarsWhere(match: (Daily.Pick) -> Boolean) = dailyStars.filterKeys { date ->
                    runCatching { match(app.store.pickOn(LocalDate.parse(date))) }.getOrDefault(false)
                }.values.sum()
                val earned = when (category) {
                    StatsCategory.OVERALL ->
                        Difficulty.entries.sumOf { stars[Keys.level(variant, it)]?.values?.sum() ?: 0 } +
                            dailyStarsWhere { it.variant == variant }
                    StatsCategory.DAILY -> dailyStars.values.sum()
                    else -> (stars[Keys.level(variant, difficulty!!)]?.values?.sum() ?: 0) +
                        dailyStarsWhere { it.variant == variant && it.difficulty == difficulty }
                }
                StatRow(Icons.Outlined.StarOutline, "Stars earned", "$earned")
                StatRow(Icons.Outlined.Percent, "Win rate", "${s.winRate}%")
                StatRow(Icons.Outlined.Flag, "Perfect wins", "${s.perfectWins}")
                StatRow(Icons.Outlined.Timer, "Best time", s.bestTimeMs?.let(::formatTime) ?: "–")
                StatRow(Icons.Outlined.Schedule, "Average time", s.averageTimeMs?.let(::formatTime) ?: "–")
                StatRow(Icons.Outlined.LocalFireDepartment, "Current streak", "${s.currentStreak} $streakUnit")
                StatRow(Icons.Outlined.WorkspacePremium, "Best streak", "${s.bestStreak} $streakUnit")
                StatRow(Icons.Outlined.Lightbulb, "Hints used", "${s.hintsUsed}")
                StatRow(
                    if (category == StatsCategory.DAILY) Icons.Outlined.CheckCircle else Icons.Outlined.GridView,
                    solvedLabel,
                    solvedValue,
                )
                Text(
                    "Stars: 1 for solving, 2 without hints, 3 also without mistakes, 4 also fast enough: under " +
                        Difficulty.entries.joinToString(" / ") { "${Stars.fastMinutes(variant, it)}" } +
                        " minutes for ${variant.displayName} Easy / Medium / Hard / Expert. " +
                        "The daily challenge follows how you play: mostly the variants and difficulties you pick, sometimes Easy or Medium of a variant you haven't tried. It also counts toward its variant and difficulty. Perfect wins have no mistakes and no hints.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp),
                )
            }
        }
    }
}
