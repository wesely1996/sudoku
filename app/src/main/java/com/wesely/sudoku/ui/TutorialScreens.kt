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

/** Everything that changes while the player works on one step. */
private class StepState(val step: TutorialStep, alreadySolved: Boolean) {
    private val task = step.task
    var board by mutableStateOf(
        step.board?.let { g -> if (task is Task.Fill && task.preselect) g.select(task.cell) else g }
    )
    var correct by mutableStateOf(emptySet<Int>())
    var solved by mutableStateOf(false)

    /** Latest feedback and a counter so that every message pops up, even a repeated one. */
    var feedback by mutableStateOf<Feedback?>(null)
        private set
    var feedbackSeq by mutableIntStateOf(0)
        private set

    private fun say(f: Feedback?) {
        feedback = f
        if (f != null) feedbackSeq++
    }

    init {
        if (alreadySolved) {
            reveal()
            feedback = null // no popup when coming back to a solved step
        }
    }

    /** Shows the answer and marks the step solved. */
    fun reveal() {
        when (task) {
            is Task.Fill -> {
                board = board?.let { g -> g.copy(values = g.values.toMutableList().also { it[task.cell] = task.digit }, selected = task.cell) }
                correct = setOf(task.cell)
            }
            is Task.Tap -> correct = task.cells
            null -> Unit
        }
        solved = true
        say(Feedback.Right(step.success))
    }

    fun tapCell(i: Int) {
        val g = board ?: return
        if (solved) return
        when (task) {
            is Task.Tap -> {
                board = g.select(i)
                if (i in task.cells) {
                    correct = setOf(i)
                    solved = true
                    say(Feedback.Right(step.success))
                } else {
                    say(Feedback.Wrong("Not that one. Look at the highlighted cells and try another."))
                }
            }
            is Task.Fill -> if (!task.preselect) {
                if (g.values[i] != 0) {
                    say(Feedback.Wrong("That cell is already filled. Tap an empty cell."))
                } else {
                    board = g.select(i)
                }
            }
            null -> Unit
        }
    }

    fun digit(d: Int) {
        val task = task as? Task.Fill ?: return
        val g = board ?: return
        if (solved) return
        val selected = g.selected
        when {
            selected == null -> say(Feedback.Wrong("First tap an empty cell on the board."))
            selected != task.cell -> say(Feedback.Wrong("A ${task.digit} can't go there. Try a different cell."))
            d != task.digit -> say(Feedback.Wrong("$d doesn't fit in this cell. Check its row, column and region."))
            else -> reveal()
        }
    }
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
    val reviewing = index in saved.completed

    val s = steps
    val current = s?.let { step.coerceIn(0, it.lastIndex) } ?: 0
    val state = s?.let { remember(variant, index, current) { StepState(it[current], current in solvedList) } }
    if (state != null && state.solved && current !in solvedList) {
        LaunchedEffect(current) { solvedList = ArrayList(solvedList + current) }
    }

    Scaffold(
        topBar = {
            Column {
                CenterAlignedTopAppBar(
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                    navigationIcon = {
                        IconButton(onClick = onExit) { Icon(Icons.Filled.Close, "Leave lesson (your place is saved)") }
                    },
                    title = {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(lesson.title, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                            Text(
                                "Lesson ${index + 1}/${lessons.size}" + (s?.let { " · Step ${current + 1}/${it.size}" } ?: ""),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                )
                if (s != null) {
                    LinearProgressIndicator(
                        progress = { (current + 1) / s.size.toFloat() },
                        modifier = Modifier.fillMaxWidth().height(4.dp),
                        color = MaterialTheme.colorScheme.secondary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        drawStopIndicator = {},
                    )
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (s != null && state != null) {
                val hasTask = s[current].task != null
                LessonNavigation(
                    canGoBack = current > 0,
                    showMe = if (hasTask && !state.solved) state::reveal else null,
                    canGoNext = !hasTask || state.solved || reviewing,
                    nextLabel = when {
                        current < s.lastIndex -> "Next"
                        index == lessons.lastIndex -> "Finish"
                        else -> "Next lesson"
                    },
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
        if (s == null || state == null) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
            return@Scaffold
        }
        // Remember where the player is, so leaving at any moment resumes here.
        LaunchedEffect(current) {
            val p = store.tutorialProgress(variant)
            store.saveTutorial(variant, p.copy(lesson = index, step = current))
        }
        StepContent(state, Modifier.padding(padding))
    }
}

/**
 * One step, laid out to fit the screen without scrolling: the step card on top, the board in
 * all the space that is left, and the number pad under it.
 */
@Composable
private fun StepContent(state: StepState, modifier: Modifier) {
    val step = state.step
    val task = step.task
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp
    // Task steps on short screens start folded: the card's header already says what to do.
    var open by rememberSaveable(step.text) { mutableStateOf(task == null || screenHeight >= 700.dp) }
    val board = state.board

    Column(
        modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        StepCard(
            text = step.text,
            task = task,
            solved = state.solved,
            open = open,
            onToggle = { open = !open },
            // Without a board the text may use the whole screen; with one it keeps the board big enough.
            maxTextHeight = if (board == null) screenHeight else screenHeight * 0.28f,
        )
        if (board != null) {
            BoxWithConstraints(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                val size = minOf(maxWidth, maxHeight, 560.dp)
                SudokuBoard(
                    game = board,
                    settings = Settings(highlightArea = false),
                    highlight = step.highlight,
                    correct = state.correct,
                    modifier = Modifier.width(size),
                    onSelect = state::tapCell,
                )
                FeedbackPopup(state, Modifier.align(Alignment.BottomCenter).widthIn(max = size))
            }
            if (task is Task.Fill && !state.solved) TutorialPad(board.puzzle.size, state::digit)
        }
    }
}

/** Feedback that pops up over the board and goes away after 3 seconds or when tapped. */
@Composable
private fun FeedbackPopup(state: StepState, modifier: Modifier) {
    var visible by remember { mutableStateOf(false) }
    val feedback = state.feedback
    LaunchedEffect(state.feedbackSeq) {
        if (state.feedbackSeq == 0) return@LaunchedEffect
        visible = true
        kotlinx.coroutines.delay(3_000)
        visible = false
    }
    AnimatedVisibility(
        visible = visible && feedback != null,
        enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.slideInVertically { it / 2 },
        exit = androidx.compose.animation.fadeOut(),
        modifier = modifier.padding(12.dp),
    ) {
        val right = feedback is Feedback.Right
        Surface(
            onClick = { visible = false },
            shape = RoundedCornerShape(16.dp),
            color = if (right) Success else MaterialTheme.colorScheme.error,
            contentColor = Color.White,
            shadowElevation = 6.dp,
            modifier = Modifier.semantics { contentDescription = "Feedback, tap to close" },
        ) {
            Row(Modifier.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(if (right) Icons.Filled.CheckCircle else Icons.Outlined.Info, null)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f, fill = false)) {
                    Text(if (right) "Correct!" else "Not quite", fontWeight = FontWeight.Bold)
                    Text(
                        when (feedback) {
                            is Feedback.Right -> feedback.message
                            is Feedback.Wrong -> feedback.message
                            null -> ""
                        },
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }
    }
}

/**
 * The step card: what to do now and how it went, with the lesson text folding out underneath.
 * Steps without a task show only the (collapsible) explanation.
 */
@Composable
private fun StepCard(
    text: String,
    task: Task?,
    solved: Boolean,
    open: Boolean,
    onToggle: () -> Unit,
    maxTextHeight: androidx.compose.ui.unit.Dp,
) {
    val scheme = MaterialTheme.colorScheme
    val (bg, accent) = when {
        task == null -> scheme.surface to scheme.primary
        solved -> Success.copy(alpha = 0.15f) to Success
        else -> scheme.secondaryContainer to scheme.onSecondaryContainer
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = bg,
        shadowElevation = if (task == null) 1.dp else 0.dp,
        modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth().animateContentSize(),
    ) {
        Column {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .clickable(role = Role.Button, onClick = onToggle)
                    .semantics { contentDescription = if (open) "Hide explanation" else "Show explanation" }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    when {
                        task == null -> Icons.Outlined.Info
                        solved -> Icons.Filled.CheckCircle
                        else -> Icons.Outlined.TouchApp
                    },
                    null,
                    tint = accent,
                )
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    if (task == null) {
                        Text("Explanation", style = MaterialTheme.typography.titleSmall)
                    } else {
                        Text(
                            if (solved) "Done!" else "Your turn",
                            style = MaterialTheme.typography.labelLarge,
                            color = accent,
                        )
                        Text(task.prompt, style = MaterialTheme.typography.titleSmall)
                    }
                }
                Spacer(Modifier.width(6.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(if (open) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore, null)
                    Text(
                        if (open) "Hide" else if (task == null) "Show" else "Explain",
                        style = MaterialTheme.typography.labelSmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }
            AnimatedVisibility(open) {
                Column {
                    HorizontalDivider(color = scheme.outlineVariant)
                    Text(
                        text,
                        style = MaterialTheme.typography.bodyLarge,
                        lineHeight = 23.sp,
                        modifier = Modifier
                            .heightIn(max = maxTextHeight)
                            .verticalScroll(rememberScrollState())
                            .padding(14.dp),
                    )
                }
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
                        modifier = Modifier.weight(1f).height(48.dp),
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
    canGoBack: Boolean,
    showMe: (() -> Unit)?,
    canGoNext: Boolean,
    nextLabel: String,
    onBack: () -> Unit,
    onNext: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surface, shadowElevation = 8.dp) {
        Row(
            Modifier.navigationBarsPadding().padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedButton(
                onClick = onBack,
                enabled = canGoBack,
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier.weight(1f).heightIn(min = 52.dp),
            ) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(4.dp))
                Text("Back", maxLines = 1)
            }
            if (showMe != null) {
                TextButton(
                    onClick = showMe,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                ) { Text("Show me", maxLines = 1) }
            }
            Button(
                onClick = onNext,
                enabled = canGoNext,
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier.weight(1.3f).heightIn(min = 52.dp),
            ) {
                Text(nextLabel, maxLines = 1, textAlign = TextAlign.Center)
                Spacer(Modifier.width(4.dp))
                Icon(Icons.AutoMirrored.Filled.ArrowForward, null, modifier = Modifier.size(20.dp))
            }
        }
    }
}
