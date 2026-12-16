package com.wesely.sudoku.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wesely.sudoku.SudokuApp
import com.wesely.sudoku.core.GameState
import com.wesely.sudoku.core.Lesson
import com.wesely.sudoku.core.PuzzleSource
import com.wesely.sudoku.core.Task
import com.wesely.sudoku.core.TutorialStep
import com.wesely.sudoku.core.Tutorials
import com.wesely.sudoku.core.Variant
import com.wesely.sudoku.data.Settings
import com.wesely.sudoku.data.TutorialProgress
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val Success = Color(0xFF2E8B57)

/** Lessons of a variant, cached for the app's lifetime (building some examples searches the packs). */
private val lessonCache = HashMap<Variant, List<Lesson>>()

fun lessonsFor(app: SudokuApp, v: Variant): List<Lesson> = synchronized(lessonCache) {
    lessonCache.getOrPut(v) { Tutorials.lessons(v, PuzzleSource { variant, d -> app.puzzles.lazyPack(variant, d) }) }
}

// ------------------------------------------------------------------ course overview ----

@Composable
fun TutorialHomeScreen(app: SudokuApp, variant: Variant, onBack: () -> Unit, onOpenLesson: (Int) -> Unit) {
    val all by app.store.tutorial.collectAsStateWithLifecycle()
    val progress = all[variant.id] ?: TutorialProgress()
    val lessons = remember(variant) { lessonsFor(app, variant) }
    val done = progress.completed.count { it < lessons.size }

    Scaffold(
        topBar = { SimpleTopBar("How to play · ${variant.displayName}", onBack) },
        containerColor = MaterialTheme.colorScheme.background,
    ) { padding ->
        LazyColumn(
            Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            item {
                Column(Modifier.widthIn(max = 560.dp).fillMaxWidth()) {
                    Text(variant.description, style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Short interactive lessons. Leave whenever you like: your place is saved, and you can " +
                            "go back to any lesson you've reached.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { done / lessons.size.toFloat() },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                        color = Success,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        drawStopIndicator = {},
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "$done of ${lessons.size} lessons completed",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(12.dp))
                    val current = progress.lesson.coerceIn(0, lessons.lastIndex)
                    val allDone = done == lessons.size
                    Button(
                        onClick = { onOpenLesson(current) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                        shape = RoundedCornerShape(16.dp),
                    ) {
                        Icon(Icons.Filled.PlayArrow, null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            when {
                                allDone -> "Review: ${lessons[current].title}"
                                progress == TutorialProgress() -> "Start the first lesson"
                                else -> "Continue: ${lessons[current].title}"
                            },
                            style = MaterialTheme.typography.titleMedium,
                        )
                    }
                }
            }
            itemsIndexed(lessons) { i, lesson ->
                val unlocked = i <= progress.unlockedUpTo
                LessonRow(
                    number = i + 1,
                    lesson = lesson,
                    completed = i in progress.completed,
                    current = i == progress.lesson && !progress.completed.contains(i),
                    unlocked = unlocked,
                    onClick = { onOpenLesson(i) },
                )
            }
        }
    }
}

@Composable
private fun LessonRow(number: Int, lesson: Lesson, completed: Boolean, current: Boolean, unlocked: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        enabled = unlocked,
        shape = RoundedCornerShape(16.dp),
        color = scheme.surface,
        shadowElevation = if (unlocked) 1.dp else 0.dp,
        modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().heightIn(min = 64.dp),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(
                        when {
                            completed -> Success
                            current -> scheme.secondary
                            unlocked -> scheme.primaryContainer
                            else -> scheme.surfaceVariant
                        }
                    ),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    completed -> Icon(Icons.Filled.Check, "Completed", tint = Color.White, modifier = Modifier.size(20.dp))
                    !unlocked -> Icon(Icons.Outlined.Lock, "Locked", tint = scheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                    else -> Text(
                        "$number",
                        fontWeight = FontWeight.Bold,
                        color = if (current) scheme.onSecondary else scheme.onPrimaryContainer,
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(lesson.title, style = MaterialTheme.typography.titleSmall)
                Text(
                    if (unlocked) lesson.summary else "Finish the lessons before this one first",
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            }
            if (current) {
                Text("Up next", style = MaterialTheme.typography.labelMedium, color = scheme.secondary)
            }
        }
    }
}

// ------------------------------------------------------------------------ lesson ----

private sealed interface Feedback {
    data class Wrong(val message: String) : Feedback
    data class Right(val message: String) : Feedback
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LessonScreen(
    app: SudokuApp,
    variant: Variant,
    index: Int,
    onExit: () -> Unit,
    onOpenLesson: (Int) -> Unit,
) {
    val store = app.store
    val lessons = remember(variant) { lessonsFor(app, variant) }
    val lesson = lessons[index]
    var steps by remember(variant, index) { mutableStateOf<List<TutorialStep>?>(null) }
    LaunchedEffect(variant, index) { steps = withContext(Dispatchers.Default) { lesson.steps } }

    val saved = remember(variant) { store.tutorialProgress(variant) }
    var step by rememberSaveable(variant, index) {
        mutableIntStateOf(if (saved.lesson == index) saved.step else 0)
    }
    // Steps whose task is solved (kept across rotation); a completed lesson can be reviewed freely.
    var solvedList by rememberSaveable(variant, index) { mutableStateOf(arrayListOf<Int>()) }
    val solvedSet = solvedList.toSet()
    val reviewing = index in saved.completed

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                navigationIcon = {
                    IconButton(onClick = onExit) { Icon(Icons.Filled.Close, "Leave lesson (your place is saved)") }
                },
                title = {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(lesson.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        Text(
                            "Lesson ${index + 1} of ${lessons.size} · ${variant.displayName}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            val s = steps
            if (s != null) {
                val current = step.coerceIn(0, s.lastIndex)
                LessonNavigation(
                    step = current,
                    count = s.size,
                    canGoNext = s[current].task == null || current in solvedSet || reviewing,
                    isLast = current == s.lastIndex,
                    isLastLesson = index == lessons.lastIndex,
                    onBack = { step = current - 1 },
                    onNext = {
                        if (current < s.lastIndex) {
                            step = current + 1
                        } else {
                            val p = store.tutorialProgress(variant)
                            val next = (index + 1).coerceAtMost(lessons.lastIndex)
                            store.saveTutorial(variant, p.copy(lesson = next, step = 0, completed = p.completed + index))
                            if (index < lessons.lastIndex) onOpenLesson(index + 1) else onExit()
                        }
                    },
                )
            }
        },
    ) { padding ->
        val s = steps
        if (s == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        val current = step.coerceIn(0, s.lastIndex)
        // Remember where the player is, so leaving at any moment resumes here.
        LaunchedEffect(current) {
            val p = store.tutorialProgress(variant)
            store.saveTutorial(variant, p.copy(lesson = index, step = current))
        }
        StepContent(
            variant = variant,
            lessonIndex = index,
            stepIndex = current,
            step = s[current],
            alreadySolved = current in solvedSet,
            onSolved = { if (current !in solvedList) solvedList = ArrayList(solvedList + current) },
            modifier = Modifier.padding(padding),
        )
    }
}

@Composable
private fun StepContent(
    variant: Variant,
    lessonIndex: Int,
    stepIndex: Int,
    step: TutorialStep,
    alreadySolved: Boolean,
    onSolved: () -> Unit,
    modifier: Modifier,
) {
    val task = step.task
    val key = Triple(variant, lessonIndex, stepIndex)
    var board by remember(key) {
        mutableStateOf(
            step.board?.let { g -> if (task is Task.Fill && task.preselect) g.select(task.cell) else g }
        )
    }
    var correct by remember(key) { mutableStateOf(emptySet<Int>()) }
    var feedback by remember(key) { mutableStateOf<Feedback?>(null) }
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    // On short screens a task step starts with the instructions folded: the banner says what to do.
    var instructionsOpen by rememberSaveable(key) { mutableStateOf(task == null || screenHeight >= 700.dp) }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    fun revealPad() = scope.launch { scroll.animateScrollTo(scroll.maxValue) }
    var solvedNow by remember(key) { mutableStateOf(alreadySolved) }

    fun solve(message: String) {
        solvedNow = true
        onSolved()
        feedback = Feedback.Right(message)
    }

    // On short screens, bring the board and number pad into view when the cell is already chosen.
    LaunchedEffect(key) {
        if (task is Task.Fill && task.preselect && !solvedNow && screenHeight < 700.dp) {
            kotlinx.coroutines.delay(150)
            scroll.animateScrollTo(scroll.maxValue)
        }
    }

    // A step solved earlier shows its answer again.
    LaunchedEffect(key) {
        if (solvedNow && task != null) {
            when (task) {
                is Task.Fill -> {
                    board = board?.let { reveal(it, task) }
                    correct = setOf(task.cell)
                }
                is Task.Tap -> correct = task.cells
            }
            feedback = Feedback.Right(step.success)
        }
    }

    Column(
        modifier
            .fillMaxSize()
            .verticalScroll(scroll)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        InstructionsCard(step.text, instructionsOpen) { instructionsOpen = !instructionsOpen }

        if (task != null) {
            TaskBanner(
                task = task,
                feedback = feedback,
                solved = solvedNow,
                onShowMe = {
                    when (task) {
                        is Task.Fill -> {
                            board = board?.let { reveal(it, task) }
                            correct = setOf(task.cell)
                        }
                        is Task.Tap -> correct = task.cells
                    }
                    solve(step.success)
                },
            )
        }

        board?.let { g ->
            BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                // Keep the board small enough that the pad and the buttons stay on screen.
                val size = minOf(maxWidth, 560.dp, screenHeight * if (screenHeight < 700.dp) 0.42f else 0.48f)
                SudokuBoard(
                    game = g,
                    settings = Settings(highlightArea = false),
                    highlight = step.highlight,
                    correct = correct,
                    modifier = Modifier.width(size),
                    onSelect = { i ->
                        when {
                            task is Task.Tap && !solvedNow -> {
                                board = g.select(i)
                                if (i in task.cells) {
                                    correct = setOf(i)
                                    solve(step.success)
                                } else {
                                    feedback = Feedback.Wrong("Not that one. Look at the highlighted cells and try another.")
                                }
                            }
                            task is Task.Fill && !solvedNow && !task.preselect -> {
                                if (g.values[i] != 0) {
                                    feedback = Feedback.Wrong("That cell is already filled. Tap an empty cell.")
                                } else {
                                    board = g.select(i)
                                    feedback = null
                                    revealPad()
                                }
                            }
                            else -> Unit
                        }
                    },
                )
            }
        }

        // "Not quite" messages sit right under the board, next to where the player is acting.
        val wrong = feedback as? Feedback.Wrong
        if (wrong != null && !solvedNow) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
            ) {
                Text(
                    wrong.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }
        }

        if (task is Task.Fill && !solvedNow && board != null) {
            TutorialPad(board!!.puzzle.size) { d ->
                val g = board!!
                val selected = g.selected
                feedback = when {
                    selected == null -> Feedback.Wrong("First tap an empty cell on the board.")
                    selected != task.cell -> Feedback.Wrong("A ${task.digit} can't go there. Try a different cell.")
                    d != task.digit -> Feedback.Wrong("$d doesn't fit in this cell. Check its row, column and region.")
                    else -> {
                        board = reveal(g, task)
                        correct = setOf(task.cell)
                        solve(step.success)
                        feedback
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

private fun reveal(g: GameState, task: Task.Fill): GameState {
    val values = g.values.toMutableList().also { it[task.cell] = task.digit }
    return g.copy(values = values, selected = task.cell)
}

@Composable
private fun InstructionsCard(text: String, open: Boolean, onToggle: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().animateContentSize(),
    ) {
        Column {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clickable(role = Role.Button, onClick = onToggle)
                    .semantics { contentDescription = if (open) "Hide instructions" else "Show instructions" }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Info, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(10.dp))
                Text("Instructions", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                Text(
                    if (open) "Hide" else "Show",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null)
            }
            AnimatedVisibility(open) {
                Column {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text,
                        style = MaterialTheme.typography.bodyLarge,
                        lineHeight = 24.sp,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TaskBanner(task: Task, feedback: Feedback?, solved: Boolean, onShowMe: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val (bg, fg) = when {
        solved -> Success.copy(alpha = 0.15f) to Success
        else -> scheme.secondaryContainer to scheme.onSecondaryContainer
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bg,
        modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
    ) {
        Column(Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(if (solved) Icons.Filled.CheckCircle else Icons.Outlined.TouchApp, null, tint = fg)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (solved) "Done!" else "Your turn",
                        style = MaterialTheme.typography.labelLarge,
                        color = fg,
                    )
                    Text(task.prompt, style = MaterialTheme.typography.titleSmall)
                }
            }
            if (feedback is Feedback.Right) {
                Spacer(Modifier.height(6.dp))
                Text(feedback.message, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurface)
            }
            if (!solved) {
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = onShowMe, modifier = Modifier.heightIn(min = 48.dp)) { Text("Show me the answer") }
            } else {
                Spacer(Modifier.height(4.dp))
                Text("Tap Next to continue.", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
            }
        }
    }
}

/** Number pad for tutorial tasks: one row of 9, or two rows of 6 for 12×12. */
@Composable
private fun TutorialPad(size: Int, onDigit: (Int) -> Unit) {
    val rows = (1..size).chunked(if (size > 9) 6 else 9)
    Column(Modifier.widthIn(max = 560.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (row in rows) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (d in row) {
                    Surface(
                        onClick = { onDigit(d) },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 1.dp,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("$d", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LessonNavigation(
    step: Int,
    count: Int,
    canGoNext: Boolean,
    isLast: Boolean,
    isLastLesson: Boolean,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 8.dp) {
        Column(Modifier.navigationBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp)) {
            // Step indicator: one dot per step, the current one wider.
            Row(
                Modifier.fillMaxWidth().semantics { contentDescription = "Step ${step + 1} of $count" },
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                for (i in 0 until count) {
                    Box(
                        Modifier
                            .padding(horizontal = 3.dp)
                            .height(8.dp)
                            .width(if (i == step) 22.dp else 8.dp)
                            .clip(CircleShape)
                            .background(
                                if (i <= step) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant
                            )
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text("${step + 1}/$count", style = MaterialTheme.typography.labelMedium)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(
                    onClick = onBack,
                    enabled = step > 0,
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Back")
                }
                Button(
                    onClick = onNext,
                    enabled = canGoNext,
                    modifier = Modifier.weight(1.4f).heightIn(min = 52.dp),
                ) {
                    Text(
                        when {
                            !canGoNext -> "Solve to continue"
                            isLast && isLastLesson -> "Finish course"
                            isLast -> "Next lesson"
                            else -> "Next"
                        },
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                    )
                    if (canGoNext) {
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, null)
                    }
                }
            }
        }
    }
}
