package com.wesely.sudoku.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp
import com.wesely.sudoku.core.GameState
import com.wesely.sudoku.core.Grid
import com.wesely.sudoku.data.Settings
import com.wesely.sudoku.ui.theme.BoardColors
import com.wesely.sudoku.ui.theme.LocalBoardColors

@Composable
fun SudokuBoard(
    game: GameState,
    settings: Settings,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalBoardColors.current
    val measurer = rememberTextMeasurer(cacheSize = 64)
    Canvas(
        modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .pointerInput(Unit) {
                detectTapGestures { pos ->
                    val cell = size.width / 9f
                    val c = (pos.x / cell).toInt().coerceIn(0, 8)
                    val r = (pos.y / cell).toInt().coerceIn(0, 8)
                    onSelect(r * 9 + c)
                }
            }
    ) {
        drawBoard(game, settings, colors, measurer)
    }
}

private fun DrawScope.drawBoard(game: GameState, settings: Settings, colors: BoardColors, measurer: TextMeasurer) {
    val cell = size.width / 9f
    val radius = CornerRadius(cell * 0.18f)
    drawRoundRect(colors.background, cornerRadius = radius)

    val sel = game.selected
    val selValue = sel?.let { game.values[it] } ?: 0

    // Cell backgrounds
    for (i in 0 until 81) {
        val v = game.values[i]
        val bg: Color? = when {
            i == sel -> colors.selected
            settings.showMistakes && game.isWrong(i) -> colors.wrongBackground
            settings.highlightSameNumbers && selValue != 0 && v == selValue -> colors.sameNumber
            settings.highlightArea && sel != null && Grid.sameUnit(i, sel) -> colors.area
            else -> null
        }
        if (bg != null) {
            drawRect(bg, Offset(Grid.col(i) * cell, Grid.row(i) * cell), Size(cell, cell))
        }
    }

    // Grid lines
    val thin = (cell * 0.025f).coerceAtLeast(1f)
    val thick = (cell * 0.06f).coerceAtLeast(2f)
    for (k in 1 until 9) {
        if (k % 3 == 0) continue
        val p = k * cell
        drawLine(colors.thinLine, Offset(p, 0f), Offset(p, size.height), thin)
        drawLine(colors.thinLine, Offset(0f, p), Offset(size.width, p), thin)
    }
    for (k in 1 until 3) {
        val p = k * 3 * cell
        drawLine(colors.thickLine, Offset(p, 0f), Offset(p, size.height), thick)
        drawLine(colors.thickLine, Offset(0f, p), Offset(size.width, p), thick)
    }
    drawRoundRect(
        colors.thickLine,
        topLeft = Offset(thick / 2, thick / 2),
        size = Size(size.width - thick, size.height - thick),
        cornerRadius = radius,
        style = Stroke(thick),
    )

    // Digits and notes
    val digitSize = (cell * 0.62f).toSp()
    val noteSize = (cell * 0.25f).toSp()
    for (i in 0 until 81) {
        val x = Grid.col(i) * cell
        val y = Grid.row(i) * cell
        val v = game.values[i]
        if (v != 0) {
            val color = when {
                game.isGiven(i) -> colors.given
                settings.showMistakes && game.isWrong(i) -> colors.wrong
                else -> colors.entered
            }
            val weight = if (game.isGiven(i)) FontWeight.ExtraBold else FontWeight.SemiBold
            val layout = measurer.measure(v.toString(), TextStyle(color = color, fontSize = digitSize, fontWeight = weight))
            drawText(
                layout,
                topLeft = Offset(x + (cell - layout.size.width) / 2, y + (cell - layout.size.height) / 2),
            )
        } else if (game.notes[i] != 0) {
            val sub = cell / 3f
            for (d in 1..9) {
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
                val nx = x + ((d - 1) % 3) * sub
                val ny = y + ((d - 1) / 3) * sub
                drawText(layout, topLeft = Offset(nx + (sub - layout.size.width) / 2, ny + (sub - layout.size.height) / 2))
            }
        }
    }
}

