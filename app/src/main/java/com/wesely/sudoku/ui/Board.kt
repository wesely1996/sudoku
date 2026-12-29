package com.wesely.sudoku.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import com.wesely.sudoku.core.GameState
import com.wesely.sudoku.core.Puzzle
import com.wesely.sudoku.data.Settings
import com.wesely.sudoku.ui.theme.BoardColors
import com.wesely.sudoku.ui.theme.LocalBoardColors

private const val CORNER_PERCENT = 2

@Composable
fun SudokuBoard(
    game: GameState,
    settings: Settings,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    /** Cells a tutorial step points at. */
    highlight: Set<Int> = emptySet(),
    /** Cells answered correctly in a tutorial task. */
    correct: Set<Int> = emptySet(),
) {
    val colors = LocalBoardColors.current
    val measurer = rememberTextMeasurer(cacheSize = 96)
    val n = game.puzzle.size
    Box(modifier.fillMaxWidth().aspectRatio(1f)) {
    Canvas(
        Modifier
            .matchParentSize()
            // Keeps tinted corner cells and region lines inside the rounded frame.
            .clip(RoundedCornerShape(percent = CORNER_PERCENT))
            .pointerInput(n) {
                detectTapGestures { pos ->
                    val cell = size.width / n.toFloat()
                    val c = (pos.x / cell).toInt().coerceIn(0, n - 1)
                    val r = (pos.y / cell).toInt().coerceIn(0, n - 1)
                    onSelect(r * n + c)
                }
            }
    ) {
        drawBoard(game, settings, colors, measurer, highlight, correct)
    }
    // Screen readers can't see inside the canvas: one invisible node per cell describes it and
    // lets TalkBack select it. These nodes handle no touches, so taps still reach the canvas.
    Column(Modifier.matchParentSize()) {
        for (r in 0 until n) {
            Row(Modifier.weight(1f).fillMaxWidth()) {
                for (c in 0 until n) {
                    val i = r * n + c
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .semantics {
                                contentDescription = cellDescription(game, i, settings.showMistakes)
                                selected = game.selected == i
                                val digit = game.activeDigit
                                val label = when {
                                    digit == null || game.isLocked(i) -> "Select"
                                    game.notesMode -> "Toggle note $digit"
                                    game.values[i] == digit -> "Clear $digit"
                                    else -> "Place $digit"
                                }
                                onClick(label = label) { onSelect(i); true }
                            }
                    )
                }
            }
        }
    }
    }
}

/** What a screen reader says for cell [i], e.g. "Row 3, column 5: 7, given" or "Row 1, column 2: empty, notes 1, 4". */
fun cellDescription(game: GameState, i: Int, showMistakes: Boolean): String {
    val p = game.puzzle
    val v = game.values[i]
    val parts = mutableListOf<String>()
    parts += "Row ${p.row(i) + 1}, column ${p.col(i) + 1}: " + if (v == 0) "empty" else "$v"
    when {
        v != 0 && game.isGiven(i) -> parts += "given"
        v != 0 && i in game.hinted -> parts += "hint"
        v != 0 && showMistakes && game.isConflict(i) -> parts += "breaks a rule"
    }
    if (v == 0 && game.notes[i] != 0) {
        parts += "notes " + (1..p.size).filter { game.hasNote(i, it) }.joinToString(", ")
    }
    p.cageOf?.let { cages -> parts += "cage sum ${p.cageSums[cages[i]]}" }
    if (p.onDiagonal(i)) parts += "on a diagonal"
    return parts.joinToString(", ")
}

private fun DrawScope.drawBoard(
    game: GameState,
    settings: Settings,
    colors: BoardColors,
    measurer: TextMeasurer,
    highlight: Set<Int>,
    correct: Set<Int>,
) {
    val p = game.puzzle
    val n = p.size
    val cell = size.width / n
    val radius = CornerRadius(size.width * CORNER_PERCENT / 100f)
    drawRoundRect(colors.background, cornerRadius = radius)

    val sel = game.selected
    // In fast input the selected number is highlighted everywhere, else the selected cell's number.
    val selValue = game.highlightedDigit

    // Cell backgrounds
    val backgrounds = Array(p.cells) { colors.background }
    for (i in 0 until p.cells) {
        val v = game.values[i]
        val bg: Color? = when {
            i in correct -> colors.correct
            i == sel -> colors.selected
            settings.showMistakes && game.isConflict(i) -> colors.wrongBackground
            i in highlight -> colors.lesson
            settings.highlightSameNumbers && selValue != 0 && v == selValue -> colors.sameNumber
            settings.highlightArea && sel != null && p.sameUnit(i, sel) -> colors.area
            p.onDiagonal(i) -> colors.diagonal
            else -> null
        }
        if (bg != null) {
            backgrounds[i] = bg
            drawRect(bg, Offset(p.col(i) * cell, p.row(i) * cell), Size(cell, cell))
        }
    }

    // Thin grid lines
    val thin = (cell * 0.025f).coerceAtLeast(1f)
    val thick = (cell * 0.06f).coerceAtLeast(2f)
    for (k in 1 until n) {
        val pos = k * cell
        drawLine(colors.thinLine, Offset(pos, 0f), Offset(pos, size.height), thin)
        drawLine(colors.thinLine, Offset(0f, pos), Offset(size.width, pos), thin)
    }

    // Thick borders wherever two neighbouring cells belong to different regions
    for (i in 0 until p.cells) {
        val r = p.row(i)
        val c = p.col(i)
        if (c < n - 1 && p.regions[i] != p.regions[i + 1]) {
            val x = (c + 1) * cell
            drawLine(colors.thickLine, Offset(x, r * cell), Offset(x, (r + 1) * cell), thick, StrokeCap.Square)
        }
        if (r < n - 1 && p.regions[i] != p.regions[i + n]) {
            val y = (r + 1) * cell
            drawLine(colors.thickLine, Offset(c * cell, y), Offset((c + 1) * cell, y), thick, StrokeCap.Square)
        }
    }
    drawRoundRect(
        colors.thickLine,
        topLeft = Offset(thick / 2, thick / 2),
        size = Size(size.width - thick, size.height - thick),
        cornerRadius = radius,
        style = Stroke(thick),
    )

    val labelCells = drawCages(p, cell, colors, measurer, backgrounds)

    // Digits and notes
    val noteCols = if (n > 9) 4 else 3
    val noteRows = (n + noteCols - 1) / noteCols
    for (i in 0 until p.cells) {
        val x = p.col(i) * cell
        val y = p.row(i) * cell
        val v = game.values[i]
        if (v != 0) {
            val color = when {
                game.isGiven(i) -> colors.given
                settings.showMistakes && game.isConflict(i) -> colors.wrong
                else -> colors.entered
            }
            val weight = if (game.isGiven(i)) FontWeight.ExtraBold else FontWeight.SemiBold
            val fontSize = (cell * if (v >= 10) 0.5f else 0.6f).toSp()
            val layout = measurer.measure(v.toString(), TextStyle(color = color, fontSize = fontSize, fontWeight = weight))
            drawText(layout, topLeft = Offset(x + (cell - layout.size.width) / 2, y + (cell - layout.size.height) / 2))
        } else if (game.notes[i] != 0) {
            // Leave room for a killer cage sum in the top-left corner.
            val top = if (i in labelCells) cell * 0.26f else cell * 0.04f
            val left = cell * 0.04f
            val subW = (cell - 2 * left) / noteCols
            val subH = (cell - top - cell * 0.04f) / noteRows
            val noteSize = (minOf(subW, subH) * 0.78f).toSp()
            for (d in 1..n) {
                if (!game.hasNote(i, d)) continue
                val highlight = settings.highlightSameNumbers && d == selValue
                val layout = measurer.measure(
                    d.toString(),
                    TextStyle(
                        color = if (highlight) colors.entered else colors.note,
                        fontSize = noteSize,
                        fontWeight = if (highlight) FontWeight.ExtraBold else FontWeight.Medium,
                    ),
                )
                val nx = x + left + ((d - 1) % noteCols) * subW
                val ny = y + top + ((d - 1) / noteCols) * subH
                drawText(layout, topLeft = Offset(nx + (subW - layout.size.width) / 2, ny + (subH - layout.size.height) / 2))
            }
        }
    }
}

/** Draws dashed killer cages and their sums. Returns the cells that carry a sum label. */
private fun DrawScope.drawCages(
    p: Puzzle,
    cell: Float,
    colors: BoardColors,
    measurer: TextMeasurer,
    backgrounds: Array<Color>,
): Set<Int> {
    val cageOf = p.cageOf ?: return emptySet()
    val n = p.size
    val inset = cell * 0.09f
    val stroke = (cell * 0.025f).coerceAtLeast(1f)
    val dash = PathEffect.dashPathEffect(floatArrayOf(cell * 0.08f, cell * 0.06f))
    fun same(i: Int, dr: Int, dc: Int): Boolean {
        val r = p.row(i) + dr
        val c = p.col(i) + dc
        return r in 0 until n && c in 0 until n && cageOf[r * n + c] == cageOf[i]
    }
    fun line(a: Offset, b: Offset) = drawLine(colors.cage, a, b, stroke, pathEffect = dash)
    for (i in 0 until p.cells) {
        val left = p.col(i) * cell
        val top = p.row(i) * cell
        val right = left + cell
        val bottom = top + cell
        val x0 = if (same(i, 0, -1)) left else left + inset
        val x1 = if (same(i, 0, 1)) right else right - inset
        val y0 = if (same(i, -1, 0)) top else top + inset
        val y1 = if (same(i, 1, 0)) bottom else bottom - inset
        if (!same(i, -1, 0)) line(Offset(x0, top + inset), Offset(x1, top + inset))
        if (!same(i, 1, 0)) line(Offset(x0, bottom - inset), Offset(x1, bottom - inset))
        if (!same(i, 0, -1)) line(Offset(left + inset, y0), Offset(left + inset, y1))
        if (!same(i, 0, 1)) line(Offset(right - inset, y0), Offset(right - inset, y1))
    }
    val labels = HashSet<Int>()
    for (cage in p.cages) {
        val first = cage.cells.min()
        labels += first
        val layout = measurer.measure(
            cage.sum.toString(),
            TextStyle(color = colors.cage, fontSize = (cell * 0.22f).toSp(), fontWeight = FontWeight.Bold),
        )
        val x = p.col(first) * cell + inset * 0.6f
        val y = p.row(first) * cell + inset * 0.35f
        drawRect(backgrounds[first], Offset(x, y), Size(layout.size.width.toFloat(), layout.size.height.toFloat() * 0.9f))
        drawText(layout, topLeft = Offset(x, y))
    }
    return labels
}
