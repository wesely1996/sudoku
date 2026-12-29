package com.wesely.sudoku.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.wesely.sudoku.data.ThemeMode

// Palette taken from the logo.
val Navy = Color(0xFF1B2A48)
val LogoRed = Color(0xFFD12732)
val Cream = Color(0xFFF3E9D2)

@Immutable
data class BoardColors(
    val background: Color,
    val thinLine: Color,
    val thickLine: Color,
    val given: Color,
    val entered: Color,
    val wrong: Color,
    val wrongBackground: Color,
    val selected: Color,
    val area: Color,
    val sameNumber: Color,
    val note: Color,
    /** Background of the diagonal cells in Diagonal X. */
    val diagonal: Color,
    /** Dashed killer cage outlines and their sums. */
    val cage: Color,
    /** Cells a tutorial step points at. */
    val lesson: Color,
    /** A correctly answered tutorial cell. */
    val correct: Color,
)

private val LightBoard = BoardColors(
    background = Color.White,
    thinLine = Color(0xFFD9DCE4),
    thickLine = Navy,
    given = Navy,
    entered = Color(0xFF2F62D0),
    wrong = LogoRed,
    wrongBackground = Color(0xFFFBE3E4),
    selected = Color(0xFFC8D6F5),
    area = Color(0xFFEEF1F7),
    sameNumber = Color(0xFFDCE4F7),
    note = Color(0xFF5B6680),
    diagonal = Color(0xFFF3E9D2),
    cage = Color(0xFF6B7690),
    lesson = Color(0xFFFFE9A8),
    correct = Color(0xFFCDEFD6),
)

// Dark board: strong enough contrast that lines, highlights and shading read clearly at a glance.
private val DarkBoard = BoardColors(
    background = Color(0xFF131C34),
    thinLine = Color(0xFF4A5A86),
    thickLine = Color(0xFFD5DCEE),
    given = Color(0xFFFFFFFF),
    entered = Color(0xFF9EC2FF),
    wrong = Color(0xFFFF7B80),
    wrongBackground = Color(0xFF7E2638),
    selected = Color(0xFF4A6FD0),
    area = Color(0xFF2D3F6C),
    sameNumber = Color(0xFF34569A),
    note = Color(0xFFC9D1E5),
    diagonal = Color(0xFF4D426E),
    cage = Color(0xFFCBD3EA),
    lesson = Color(0xFF7A6020),
    correct = Color(0xFF256C42),
)

// Pink theme: a light theme in rose tones, with the same contrast rules as the others.
private val PinkBoard = BoardColors(
    background = Color(0xFFFFFAFC),
    thinLine = Color(0xFFEBC3D3),
    thickLine = Color(0xFF8C1F50),
    given = Color(0xFF4A0F2E),
    entered = Color(0xFFC2185B),
    wrong = Color(0xFFB71C1C),
    wrongBackground = Color(0xFFFFD6D6),
    selected = Color(0xFFF7B3CC),
    area = Color(0xFFFCE4EE),
    sameNumber = Color(0xFFF9CADC),
    note = Color(0xFF8A5A70),
    diagonal = Color(0xFFEFE2F7),
    cage = Color(0xFF9C4A70),
    lesson = Color(0xFFFFE9A8),
    correct = Color(0xFFCDEFD6),
)

val LocalBoardColors = staticCompositionLocalOf { LightBoard }

private val LightScheme = lightColorScheme(
    primary = Navy,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE3E8F4),
    onPrimaryContainer = Navy,
    secondary = LogoRed,
    onSecondary = Color.White,
    secondaryContainer = Cream,
    onSecondaryContainer = Navy,
    tertiary = Color(0xFF2E8B57),
    background = Color(0xFFF6F4EF),
    onBackground = Navy,
    surface = Color.White,
    onSurface = Navy,
    surfaceVariant = Color(0xFFEEF0F5),
    onSurfaceVariant = Color(0xFF5B6680),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    outline = Color(0xFFCDD2DE),
    outlineVariant = Color(0xFFE3E6EE),
    error = LogoRed,
)

private val PinkScheme = lightColorScheme(
    primary = Color(0xFFA8235E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFD9E6),
    onPrimaryContainer = Color(0xFF3E0021),
    secondary = Color(0xFFD81B60),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFCE4EC),
    onSecondaryContainer = Color(0xFF4A0F2E),
    tertiary = Color(0xFF2E8B57),
    background = Color(0xFFFFF2F7),
    onBackground = Color(0xFF3B1B2A),
    surface = Color.White,
    onSurface = Color(0xFF3B1B2A),
    surfaceVariant = Color(0xFFF9E1EA),
    onSurfaceVariant = Color(0xFF7A4A60),
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    outline = Color(0xFFE3B5C6),
    outlineVariant = Color(0xFFF2D3DF),
    error = Color(0xFFB71C1C),
)

private val DarkScheme = darkColorScheme(
    primary = Cream,
    onPrimary = Navy,
    primaryContainer = Color(0xFF33457A),
    onPrimaryContainer = Color(0xFFE9ECF4),
    secondary = Color(0xFFFF6B70),
    onSecondary = Color(0xFF3A0A10),
    secondaryContainer = Color(0xFF3A2A33),
    onSecondaryContainer = Cream,
    tertiary = Color(0xFF6FD39B),
    background = Color(0xFF0B1122),
    onBackground = Color(0xFFE9ECF4),
    surface = Color(0xFF243259),
    onSurface = Color(0xFFE9ECF4),
    surfaceVariant = Color(0xFF2E3D69),
    onSurfaceVariant = Color(0xFFBDC6DE),
    surfaceContainer = Color(0xFF1C2745),
    surfaceContainerHigh = Color(0xFF263357),
    outline = Color(0xFF5A6994),
    outlineVariant = Color(0xFF3D4A75),
    error = Color(0xFFFF6B70),
)

private val AppTypography = Typography().let { t ->
    t.copy(
        headlineLarge = t.headlineLarge.copy(fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp),
        headlineMedium = t.headlineMedium.copy(fontWeight = FontWeight.Bold),
        titleLarge = t.titleLarge.copy(fontWeight = FontWeight.Bold),
        titleMedium = t.titleMedium.copy(fontWeight = FontWeight.SemiBold),
        labelLarge = t.labelLarge.copy(fontWeight = FontWeight.SemiBold),
    )
}

val DigitStyle = TextStyle(fontWeight = FontWeight.Bold)

@Composable
fun SudokuTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = isDarkScheme(mode, isSystemInDarkTheme())
    val pink = mode == ThemeMode.PINK
    CompositionLocalProvider(LocalBoardColors provides if (pink) PinkBoard else if (dark) DarkBoard else LightBoard) {
        MaterialTheme(
            colorScheme = if (pink) PinkScheme else if (dark) DarkScheme else LightScheme,
            typography = AppTypography,
            content = content,
        )
    }
}

fun isDarkScheme(mode: ThemeMode, systemDark: Boolean) = when (mode) {
    ThemeMode.SYSTEM -> systemDark
    ThemeMode.LIGHT, ThemeMode.PINK -> false
    ThemeMode.DARK -> true
}
