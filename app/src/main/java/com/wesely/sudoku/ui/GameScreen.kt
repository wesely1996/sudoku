package com.wesely.sudoku.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.automirrored.outlined.Backspace
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.material.icons.outlined.Info
import com.wesely.sudoku.core.VariantRules
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.shadow
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wesely.sudoku.core.Stars
import com.wesely.sudoku.core.formatTime
import com.wesely.sudoku.data.GameKind
import com.wesely.sudoku.data.Settings
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameScreen(
    vm: GameViewModel,
    settings: Settings,
    onBack: () -> Unit,
    onNextLevel: (GameUi) -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val blockedUntil by vm.blockedUntil.collectAsStateWithLifecycle()

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> vm.onForeground(true)
                Lifecycle.Event.ON_PAUSE -> vm.onForeground(false)
                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            vm.onForeground(false)
        }
    }
    val view = LocalView.current
    DisposableEffect(settings.keepScreenOn) {
        view.keepScreenOn = settings.keepScreenOn
        onDispose { view.keepScreenOn = false }
    }
    LaunchedEffect(settings) { vm.refreshSettings() }
    // The rules dialog pauses the timer while it's open (unless the game was already paused).
    var showRules by remember { mutableStateOf(false) }
    var pausedForRules by remember { mutableStateOf(false) }
    fun openRules() {
        val u = ui ?: return
        pausedForRules = !u.paused && u.win == null
        if (pausedForRules) vm.togglePause()
        showRules = true
    }
    fun closeRules() {
        showRules = false
        if (pausedForRules && ui?.paused == true) vm.togglePause()
        pausedForRules = false
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
                },
                title = {
                    val u = ui
                    if (u != null) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                if (u.kind == GameKind.DAILY) "Daily Challenge" else "Level ${u.index + 1}",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                if (u.kind == GameKind.DAILY) {
                                    "${u.date?.format(DateTimeFormatter.ofPattern("MMM d"))} · ${u.variant.displayName} · ${u.difficulty.label}"
                                } else {
                                    "${u.variant.displayName} · ${u.difficulty.label}"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                },
                actions = {
                    val u = ui
                    if (u != null && u.win == null) {
                        IconButton(onClick = ::openRules) { Icon(Icons.Outlined.Info, "Rules") }
                        IconButton(onClick = vm::togglePause) {
                            Icon(if (u.paused) Icons.Filled.PlayArrow else Icons.Filled.Pause, if (u.paused) "Resume" else "Pause")
                        }
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        val u = ui
        val blocked = blockedUntil
        if (blocked != null) {
            Box(Modifier.fillMaxSize().padding(padding).padding(32.dp), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(Icons.Outlined.Lock, null, modifier = Modifier.size(48.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(Modifier.height(16.dp))
                    Text("Already attempted", style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "You can play this puzzle again on ${blocked.format(DateTimeFormatter.ofPattern("EEEE, MMM d"))}.",
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(24.dp))
                    Button(onClick = onBack) { Text("Back") }
                }
            }
            return@Scaffold
        }
        if (u == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
            return@Scaffold
        }
        // The board, with the pause overlay; hidden while paused, from screen readers too.
        val board = @Composable { modifier: Modifier ->
            Box(modifier) {
                SudokuBoard(
                    u.game, settings, vm::select,
                    Modifier.alpha(if (u.paused) 0f else 1f)
                        .then(if (u.paused) Modifier.clearAndSetSemantics { } else Modifier),
                )
                if (u.paused) PausedOverlay(Modifier.matchParentSize(), vm::togglePause)
            }
        }
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            if (maxWidth > maxHeight * 1.15f) {
                // Clearly wider than tall (tablets in landscape, which ignore the portrait lock from
                // Android 16): board left, controls right. Near-square screens such as unfolded
                // foldables use the column below instead, where the controls get the full width.
                val gap = 24.dp
                val side = minOf(maxHeight - 24.dp, maxWidth * 0.58f)
                val controls = minOf(maxWidth - side - gap, 440.dp)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    board(Modifier.size(side))
                    Spacer(Modifier.width(gap))
                    Column(Modifier.width(controls)) {
                        InfoRow(u, settings)
                        Spacer(Modifier.height(20.dp))
                        ToolRow(u, vm)
                        Spacer(Modifier.height(12.dp))
                        NumberPad(u, vm::input)
                    }
                }
            } else {
                // Room the controls need below the board (info row, tools, number pad, spacing);
                // the board shrinks when the screen isn't tall enough for both, e.g. near-square.
                val reserve = if (u.game.puzzle.size > 9) 285.dp else 265.dp
                val side = minOf(maxWidth, 560.dp, maxHeight - reserve).coerceAtLeast(200.dp)
                Column(Modifier.widthIn(max = 560.dp).fillMaxWidth().fillMaxHeight()) {
                    Spacer(Modifier.weight(0.5f))
                    InfoRow(u, settings)
                    Spacer(Modifier.height(8.dp))
                    board(Modifier.align(Alignment.CenterHorizontally).widthIn(max = side))
                    Spacer(Modifier.heightIn(min = 16.dp).weight(1f))
                    ToolRow(u, vm)
                    Spacer(Modifier.height(12.dp))
                    NumberPad(u, vm::input)
                    Spacer(Modifier.height(16.dp).weight(0.3f))
                }
            }
        }

        if (showRules) RulesDialog(u, settings, onClose = ::closeRules)

        val win = u.win
        if (win != null) {
            WinDialog(u, onHome = onBack, onNext = { onNextLevel(u) })
        }
    }
}

@Composable
private fun InfoRow(u: GameUi, settings: Settings) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        InfoText("Mistakes", if (settings.showMistakes) "${u.game.mistakes}" else "–", Modifier.weight(1f), TextAlign.Start)
        InfoText("Time", if (settings.showTimer) formatTime(u.elapsedMs) else "–", Modifier.weight(1f), TextAlign.Center)
        InfoText("Hints", "${u.game.hints} / ${u.game.hintLimit}", Modifier.weight(1f), TextAlign.End)
    }
}

@Composable
private fun InfoText(label: String, value: String, modifier: Modifier, align: TextAlign) {
    Column(
        modifier,
        horizontalAlignment = when (align) {
            TextAlign.Start -> Alignment.Start
            TextAlign.End -> Alignment.End
            else -> Alignment.CenterHorizontally
        },
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun PausedOverlay(modifier: Modifier, onResume: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .clickable(onClick = onResume),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Paused", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(16.dp))
            Button(onClick = onResume) {
                Icon(Icons.Filled.PlayArrow, null)
                Spacer(Modifier.size(8.dp))
                Text("Resume")
            }
        }
    }
}

@Composable
private fun ToolRow(u: GameUi, vm: GameViewModel) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        ToolButton(Icons.AutoMirrored.Filled.Undo, "Undo", enabled = u.game.history.isNotEmpty(), onClick = vm::undo)
        ToolButton(Icons.AutoMirrored.Outlined.Backspace, "Erase", onClick = vm::erase)
        ToolButton(Icons.Filled.Edit, if (u.game.notesMode) "Notes on" else "Notes", active = u.game.notesMode, onClick = vm::toggleNotes)
        ToolButton(Icons.Outlined.Lightbulb, "Hint", enabled = u.game.hintsLeft > 0, onClick = vm::hint)
    }
}

@Composable
private fun ToolButton(
    icon: ImageVector,
    label: String,
    enabled: Boolean = true,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        Modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .alpha(if (enabled) 1f else 0.4f),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (active) scheme.primary else scheme.surface,
            contentColor = if (active) scheme.onPrimary else scheme.onSurface,
            shadowElevation = 1.dp,
            modifier = Modifier.size(52.dp),
        ) {
            Box(contentAlignment = Alignment.Center) { Icon(icon, label) }
        }
        Spacer(Modifier.height(4.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
    }
}

@Composable
private fun NumberPad(u: GameUi, onDigit: (Int) -> Unit) {
    val n = u.game.puzzle.size
    // 9 digits fit one row; 12 digits are split into two rows of 6.
    val rows = (1..n).chunked(if (n > 9) 6 else 9)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (row in rows) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                // 6 keys (Mini) get square keys, 9 tall ones, 12 (two rows of 6) wide ones.
                for (d in row) DigitKey(u, d, if (n > 9) 1.25f else if (n < 9) 1f else 0.72f, onDigit)
            }
        }
    }
}

@Composable
private fun RowScope.DigitKey(u: GameUi, d: Int, ratio: Float, onDigit: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val remaining = u.game.remaining(d)
    val done = remaining <= 0
    // Fast input: the selected number is shown filled until another one is picked.
    val active = u.game.activeDigit == d
    Surface(
        onClick = { onDigit(d) },
        enabled = !done,
        shape = RoundedCornerShape(12.dp),
        color = if (active) scheme.primary else scheme.surface,
        shadowElevation = if (done) 0.dp else 1.dp,
        modifier = Modifier.weight(1f).aspectRatio(ratio).alpha(if (done) 0.25f else 1f)
            .semantics { selected = active },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                "$d",
                fontSize = if (d >= 10) 24.sp else 28.sp,
                fontWeight = FontWeight.Bold,
                color = when {
                    active -> scheme.onPrimary
                    u.game.notesMode -> scheme.onSurfaceVariant
                    else -> scheme.primary
                },
            )
            Text(
                if (done) " " else "$remaining",
                style = MaterialTheme.typography.labelSmall,
                color = if (active) scheme.onPrimary else scheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun WinDialog(u: GameUi, onHome: () -> Unit, onNext: () -> Unit) {
    val win = u.win ?: return
    AlertDialog(
        onDismissRequest = {},
        icon = { Icon(Icons.Outlined.EmojiEvents, null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(40.dp)) },
        title = { Text(if (u.kind == GameKind.DAILY) "Daily challenge solved!" else "Solved!") },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                StarRow(win.stars, size = 36.dp)
                Spacer(Modifier.height(4.dp))
                Text(
                    when (win.stars) {
                        4 -> "No hints, no mistakes, under ${Stars.fastMinutes(u.variant, u.difficulty)} minutes"
                        3 -> "No hints, no mistakes · under ${Stars.fastMinutes(u.variant, u.difficulty)} minutes earns the 4th star"
                        2 -> "No hints · no mistakes earns the 3rd star"
                        else -> "Solve without hints for more stars"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                Text(formatTime(win.timeMs), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
                AnimatedVisibility(win.isNewBest, enter = fadeIn(), exit = fadeOut()) {
                    Text("New best time!", color = MaterialTheme.colorScheme.secondary, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(12.dp))
                if (!win.isNewBest && win.bestTimeMs != null) {
                    Text(
                        if (u.kind == GameKind.DAILY) {
                            "Best ${u.variant.displayName} ${u.difficulty.label} daily: ${formatTime(win.bestTimeMs)}"
                        } else {
                            "Best: ${formatTime(win.bestTimeMs)}"
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
                Text(
                    "Mistakes: ${win.mistakes}  ·  Hints: ${win.hints}",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (win.mistakes == 0 && win.hints == 0) {
                    Text("Perfect game!", color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            if (u.kind == GameKind.LEVEL) {
                Button(onClick = onNext) { Text("Next level") }
            } else {
                Button(onClick = onHome) { Text("Done") }
            }
        },
        dismissButton = {
            if (u.kind == GameKind.LEVEL) TextButton(onClick = onHome) { Text("Home") }
        },
    )
}

/** The info button's dialog: the rules of the variant being played, mistakes, stars and fast input. */
@Composable
private fun RulesDialog(u: GameUi, settings: Settings, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose,
        // A light shadow lifts the card off the board behind it.
        modifier = Modifier.shadow(
            elevation = 12.dp,
            shape = AlertDialogDefaults.shape,
            ambientColor = Color.Black.copy(alpha = 0.25f),
            spotColor = Color.Black.copy(alpha = 0.25f),
        ),
        icon = { Icon(Icons.Outlined.Info, null) },
        title = { Text("${u.variant.displayName} rules") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                val lines = VariantRules.rules(u.variant) + VariantRules.scoring(u.variant, u.difficulty) +
                    if (settings.fastInput) {
                        listOf(
                            "Fast input is on: tap a number (it stays highlighted), then tap cells to fill " +
                                "them. If an empty cell is selected, the number goes there too. Tap the number " +
                                "again to deselect it and select cells without filling them.",
                        )
                    } else {
                        emptyList()
                    }
                lines.forEachIndexed { k, line ->
                    if (k == VariantRules.rules(u.variant).size) Spacer(Modifier.height(8.dp))
                    Row(Modifier.padding(vertical = 3.dp)) {
                        Text("•  ", style = MaterialTheme.typography.bodyMedium)
                        Text(line, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Got it") } },
    )
}
