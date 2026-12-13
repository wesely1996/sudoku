package com.wesely.sudoku.data

import com.wesely.sudoku.core.Difficulty
import kotlinx.serialization.Serializable

@Serializable
enum class ThemeMode { SYSTEM, LIGHT, DARK }

@Serializable
data class Settings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val showMistakes: Boolean = true,
    val highlightSameNumbers: Boolean = true,
    val highlightArea: Boolean = true,
    val autoRemoveNotes: Boolean = true,
    val showTimer: Boolean = true,
    val keepScreenOn: Boolean = true,
)

/** Statistics buckets. OVERALL aggregates everything, DAILY covers daily challenges. */
enum class StatsCategory(val key: String, val label: String) {
    OVERALL("overall", "Overall"),
    EASY("easy", "Easy"),
    MEDIUM("medium", "Medium"),
    HARD("hard", "Hard"),
    EXPERT("expert", "Expert"),
    DAILY("daily", "Daily Challenge");

    companion object {
        fun of(d: Difficulty) = entries.first { it.key == d.id }
    }
}

@Serializable
data class CategoryStats(
    val started: Int = 0,
    val won: Int = 0,
    val perfectWins: Int = 0,
    val totalTimeMs: Long = 0,
    val bestTimeMs: Long? = null,
    val currentStreak: Int = 0,
    val bestStreak: Int = 0,
    val hintsUsed: Int = 0,
    val lastWinDate: String? = null,
) {
    val winRate: Int get() = if (started == 0) 0 else (won * 100 / started)
    val averageTimeMs: Long? get() = if (won == 0) null else totalTimeMs / won
}

@Serializable
enum class GameKind { LEVEL, DAILY }

@Serializable
data class SavedGame(
    val kind: GameKind,
    val difficulty: String,
    val index: Int,
    val date: String? = null,
    val values: List<Int>,
    val notes: List<Int>,
    val hinted: List<Int> = emptyList(),
    val elapsedMs: Long,
    val mistakes: Int,
    val hints: Int,
) {
    val difficultyEnum: Difficulty get() = Difficulty.fromId(difficulty)
}

@Serializable
data class WinResult(
    val timeMs: Long,
    val bestTimeMs: Long?,
    val isNewBest: Boolean,
    val mistakes: Int,
    val hints: Int,
    val stars: Int = 1,
)
