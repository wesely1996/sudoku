package com.wesely.sudoku.data

import android.content.Context
import com.wesely.sudoku.core.Attempts
import com.wesely.sudoku.core.Difficulty
import com.wesely.sudoku.core.Stars
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.KSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.nullable
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import java.time.LocalDate

/** All persisted state. Stored locally in SharedPreferences as JSON; nothing leaves the device. */
class AppStore(context: Context) {
    private val prefs = context.getSharedPreferences("sudoku", Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    private val statsSer = MapSerializer(String.serializer(), CategoryStats.serializer())
    private val progressSer = MapSerializer(String.serializer(), MapSerializer(Int.serializer(), Long.serializer()))
    private val dailySer = MapSerializer(String.serializer(), Long.serializer())
    private val starsSer = MapSerializer(String.serializer(), MapSerializer(String.serializer(), Int.serializer()))
    private val attemptsSer = MapSerializer(String.serializer(), MapSerializer(Int.serializer(), String.serializer()))

    private fun <T> read(key: String, ser: KSerializer<T>, default: T): T =
        prefs.getString(key, null)?.let { runCatching { json.decodeFromString(ser, it) }.getOrNull() } ?: default

    private fun <T> write(key: String, ser: KSerializer<T>, value: T?) {
        prefs.edit().apply {
            if (value == null) remove(key) else putString(key, json.encodeToString(ser, value))
        }.apply()
    }

    private val _settings = MutableStateFlow(read("settings", Settings.serializer(), Settings()))
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    private val _stats = MutableStateFlow(read("stats", statsSer, emptyMap()))
    val stats: StateFlow<Map<String, CategoryStats>> = _stats.asStateFlow()

    /** difficulty id -> (level index -> best time in ms) for solved levels. */
    private val _progress = MutableStateFlow(read("progress", progressSer, emptyMap()))
    val progress: StateFlow<Map<String, Map<Int, Long>>> = _progress.asStateFlow()

    /** ISO date -> solve time in ms for completed daily challenges. */
    private val _daily = MutableStateFlow(read("daily", dailySer, emptyMap()))
    val daily: StateFlow<Map<String, Long>> = _daily.asStateFlow()

    /**
     * Best star rating per solved puzzle: difficulty id -> (level index -> stars), and
     * under the "daily" key: ISO date -> stars.
     */
    private val _stars = MutableStateFlow(read("stars", starsSer, emptyMap()))
    val stars: StateFlow<Map<String, Map<String, Int>>> = _stars.asStateFlow()

    /** difficulty id -> (level index -> ISO date of the last time it was started). */
    private val _attempts = MutableStateFlow(read("attempts", attemptsSer, emptyMap()))
    val attempts: StateFlow<Map<String, Map<Int, String>>> = _attempts.asStateFlow()

    private val _savedLevel = MutableStateFlow(read("saved_level", SavedGame.serializer().nullable, null))
    val savedLevel: StateFlow<SavedGame?> = _savedLevel.asStateFlow()

    private val _savedDaily = MutableStateFlow(read("saved_daily", SavedGame.serializer().nullable, null))
    val savedDaily: StateFlow<SavedGame?> = _savedDaily.asStateFlow()

    fun updateSettings(transform: (Settings) -> Settings) {
        _settings.value = transform(_settings.value)
        write("settings", Settings.serializer(), _settings.value)
    }

    fun statsFor(c: StatsCategory): CategoryStats = _stats.value[c.key] ?: CategoryStats()

    private fun updateStats(categories: List<StatsCategory>, transform: (StatsCategory, CategoryStats) -> CategoryStats) {
        val map = _stats.value.toMutableMap()
        for (c in categories) map[c.key] = transform(c, map[c.key] ?: CategoryStats())
        _stats.value = map
        write("stats", statsSer, map)
    }

    /** Daily challenges count for the Daily bucket and for their difficulty as well. */
    private fun categories(kind: GameKind, d: Difficulty) =
        if (kind == GameKind.DAILY) {
            listOf(StatsCategory.OVERALL, StatsCategory.DAILY, StatsCategory.of(d))
        } else {
            listOf(StatsCategory.OVERALL, StatsCategory.of(d))
        }

    /** Remembers that a level was started today; it is locked for a week from now on. */
    fun recordAttempt(d: Difficulty, index: Int, date: LocalDate = LocalDate.now()) {
        val map = _attempts.value + (d.id to (_attempts.value[d.id].orEmpty() + (index to date.toString())))
        _attempts.value = map
        write("attempts", attemptsSer, map)
    }

    /**
     * The first day a level can be started again, or null when it can be played now.
     * The game in progress can always be continued.
     */
    fun availableFrom(d: Difficulty, index: Int, today: LocalDate = LocalDate.now()): LocalDate? {
        val saved = _savedLevel.value
        if (saved != null && saved.difficulty == d.id && saved.index == index) return null
        val last = _attempts.value[d.id]?.get(index)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        return Attempts.availableFrom(last, today)
    }

    fun recordStart(kind: GameKind, d: Difficulty) =
        updateStats(categories(kind, d)) { _, s -> s.copy(started = s.started + 1) }

    /** A level game was thrown away for another one: breaks the win streak. */
    fun recordAbandon(game: SavedGame) =
        updateStats(categories(game.kind, game.difficultyEnum)) { _, s -> s.copy(currentStreak = 0) }

    fun recordWin(
        kind: GameKind, d: Difficulty, index: Int, date: LocalDate?,
        timeMs: Long, mistakes: Int, hints: Int,
    ): WinResult {
        val perfect = mistakes == 0 && hints == 0
        val stars = Stars.forResult(timeMs, hints, mistakes)
        val starKey = if (kind == GameKind.DAILY) DAILY_KEY else d.id
        val starItem = if (kind == GameKind.DAILY) (date ?: LocalDate.now()).toString() else index.toString()
        val bucket = _stars.value[starKey].orEmpty()
        val starMap = _stars.value + (starKey to (bucket + (starItem to maxOf(stars, bucket[starItem] ?: 0))))
        _stars.value = starMap
        write("stars", starsSer, starMap)
        val today = (date ?: LocalDate.now()).toString()
        val previousBest: Long?
        if (kind == GameKind.DAILY) {
            previousBest = statsFor(StatsCategory.DAILY).bestTimeMs
            val map = _daily.value + (today to timeMs)
            _daily.value = map
            write("daily", dailySer, map)
        } else {
            previousBest = _progress.value[d.id]?.get(index)
            val levels = _progress.value[d.id].orEmpty()
            val best = previousBest?.let { minOf(it, timeMs) } ?: timeMs
            val map = _progress.value + (d.id to (levels + (index to best)))
            _progress.value = map
            write("progress", progressSer, map)
        }
        updateStats(categories(kind, d)) { category, s ->
            val streak = if (category == StatsCategory.DAILY) {
                // The daily streak counts consecutive days.
                val last = s.lastWinDate?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                if (last != null && last.plusDays(1) == (date ?: LocalDate.now())) s.currentStreak + 1 else 1
            } else {
                s.currentStreak + 1
            }
            s.copy(
                won = s.won + 1,
                perfectWins = s.perfectWins + if (perfect) 1 else 0,
                totalTimeMs = s.totalTimeMs + timeMs,
                bestTimeMs = s.bestTimeMs?.let { minOf(it, timeMs) } ?: timeMs,
                currentStreak = streak,
                bestStreak = maxOf(s.bestStreak, streak),
                hintsUsed = s.hintsUsed + hints,
                lastWinDate = today,
            )
        }
        clearGame(kind)
        return WinResult(
            timeMs = timeMs,
            bestTimeMs = previousBest?.let { minOf(it, timeMs) } ?: timeMs,
            isNewBest = previousBest == null || timeMs < previousBest,
            mistakes = mistakes,
            hints = hints,
            stars = stars,
        )
    }

    /** Best stars of a level, 0 when unsolved. */
    fun levelStars(d: Difficulty, index: Int): Int = _stars.value[d.id]?.get(index.toString()) ?: 0

    fun saveGame(game: SavedGame) {
        if (game.kind == GameKind.DAILY) {
            _savedDaily.value = game
            write("saved_daily", SavedGame.serializer(), game)
        } else {
            _savedLevel.value = game
            write("saved_level", SavedGame.serializer(), game)
        }
    }

    fun clearGame(kind: GameKind) {
        if (kind == GameKind.DAILY) {
            _savedDaily.value = null
            write("saved_daily", SavedGame.serializer(), null)
        } else {
            _savedLevel.value = null
            write("saved_level", SavedGame.serializer(), null)
        }
    }

    /**
     * The level offered by "New game": the game in progress in this difficulty, else the first
     * unsolved level that is not locked this week, else any level that is not locked.
     * Null when every level was attempted within the last week.
     */
    fun nextLevel(d: Difficulty, count: Int, today: LocalDate = LocalDate.now()): Int? {
        _savedLevel.value?.takeIf { it.difficulty == d.id }?.let { return it.index }
        val solved = _progress.value[d.id].orEmpty()
        val open = (0 until count).filter { availableFrom(d, it, today) == null }
        return open.firstOrNull { it !in solved } ?: open.firstOrNull()
    }

    fun resetStatistics() {
        _stats.value = emptyMap()
        write("stats", statsSer, null)
    }

    companion object {
        const val DAILY_KEY = "daily"
    }
}
