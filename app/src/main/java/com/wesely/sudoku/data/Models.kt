package com.wesely.sudoku.data

import com.wesely.sudoku.core.Difficulty
import com.wesely.sudoku.core.Variant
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
    /** Variant selected on the home screen. */
    val variant: String = Variant.CLASSIC.id,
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

    companion object {
        /**
         * Overall of a variant: the sum of its difficulties (games, wins, perfect wins, time,
         * hints), the fastest best time, and the streaks of [overall], which can't be added up.
         */
        fun total(difficulties: List<CategoryStats>, overall: CategoryStats) = CategoryStats(
            started = difficulties.sumOf { it.started },
            won = difficulties.sumOf { it.won },
            perfectWins = difficulties.sumOf { it.perfectWins },
            totalTimeMs = difficulties.sumOf { it.totalTimeMs },
            bestTimeMs = difficulties.mapNotNull { it.bestTimeMs }.minOrNull(),
            currentStreak = overall.currentStreak,
            bestStreak = overall.bestStreak,
            hintsUsed = difficulties.sumOf { it.hintsUsed },
            lastWinDate = overall.lastWinDate,
        )
    }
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
    val variant: String = Variant.CLASSIC.id,
) {
    val difficultyEnum: Difficulty get() = Difficulty.fromId(difficulty)
    val variantEnum: Variant get() = Variant.fromId(variant)
}

/**
 * Storage keys. Classic keeps the keys of the app's first versions so existing progress stays;
 * the other variants are prefixed with their id. The daily challenge is shared by all variants.
 */
object Keys {
    /** Key of a variant/difficulty in progress, stars and attempts. */
    fun level(v: Variant, d: Difficulty) = if (v == Variant.CLASSIC) d.id else "${v.id}:${d.id}"

    /** Key of a statistics bucket. */
    fun stats(v: Variant, c: StatsCategory) = when {
        c == StatsCategory.DAILY -> c.key
        v == Variant.CLASSIC -> c.key
        else -> "${v.id}:${c.key}"
    }

    fun savedLevel(v: Variant) = if (v == Variant.CLASSIC) "saved_level" else "saved_level_${v.id}"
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
