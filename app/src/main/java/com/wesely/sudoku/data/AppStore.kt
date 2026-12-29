package com.wesely.sudoku.data

import android.content.Context
import com.wesely.sudoku.core.Attempts
import com.wesely.sudoku.core.Daily
import com.wesely.sudoku.core.Difficulty
import com.wesely.sudoku.core.Stars
import com.wesely.sudoku.core.Variant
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

    /** Statistics buckets, keyed by [Keys.stats]. */
    private val _stats = MutableStateFlow(read("stats", statsSer, emptyMap()))
    val stats: StateFlow<Map<String, CategoryStats>> = _stats.asStateFlow()

    /** [Keys.level] -> (level index -> best time in ms) for solved levels. */
    private val _progress = MutableStateFlow(read("progress", progressSer, emptyMap()))
    val progress: StateFlow<Map<String, Map<Int, Long>>> = _progress.asStateFlow()

    /** ISO date -> solve time in ms for completed daily challenges. */
    private val _daily = MutableStateFlow(read("daily", dailySer, emptyMap()))
    val daily: StateFlow<Map<String, Long>> = _daily.asStateFlow()

    /**
     * Best star rating per solved puzzle: [Keys.level] -> (level index -> stars), and
     * under [DAILY_KEY]: ISO date -> stars.
     */
    private val _stars = MutableStateFlow(read("stars", starsSer, emptyMap()))
    val stars: StateFlow<Map<String, Map<String, Int>>> = _stars.asStateFlow()

    /** [Keys.level] -> (level index -> ISO date of the last time it was started). */
    private val _attempts = MutableStateFlow(read("attempts", attemptsSer, emptyMap()))
    val attempts: StateFlow<Map<String, Map<Int, String>>> = _attempts.asStateFlow()

    /** The level game in progress of each variant. */
    private val _savedLevels = MutableStateFlow(
        Variant.entries.mapNotNull { v ->
            read(Keys.savedLevel(v), SavedGame.serializer().nullable, null)?.let { v to it.copy(variant = v.id) }
        }.toMap()
    )
    val savedLevels: StateFlow<Map<Variant, SavedGame>> = _savedLevels.asStateFlow()

    /** ISO date -> the daily's variant and difficulty ([Daily.Pick.key]), fixed once chosen. */
    private val _dailyPicks = MutableStateFlow(read("daily_picks", MapSerializer(String.serializer(), String.serializer()), emptyMap()))
    val dailyPicks: StateFlow<Map<String, String>> = _dailyPicks.asStateFlow()

    /** Variant id -> tutorial progress. */
    private val tutorialSer = MapSerializer(String.serializer(), TutorialProgress.serializer())
    private val _tutorial = MutableStateFlow(read("tutorial", tutorialSer, emptyMap()))
    val tutorial: StateFlow<Map<String, TutorialProgress>> = _tutorial.asStateFlow()

    fun tutorialProgress(v: Variant): TutorialProgress = _tutorial.value[v.id] ?: TutorialProgress()

    fun saveTutorial(v: Variant, progress: TutorialProgress) {
        val map = _tutorial.value + (v.id to progress)
        _tutorial.value = map
        write("tutorial", tutorialSer, map)
    }

    private val _savedDaily = MutableStateFlow(read("saved_daily", SavedGame.serializer().nullable, null))
    val savedDaily: StateFlow<SavedGame?> = _savedDaily.asStateFlow()

    fun savedLevel(v: Variant): SavedGame? = _savedLevels.value[v]

    /** Number of different levels the player has started, per variant and difficulty. */
    fun playCounts(): Map<Daily.Pick, Int> =
        Daily.allPicks.associateWith { _attempts.value[Keys.level(it.variant, it.difficulty)]?.size ?: 0 }

    /**
     * Today's daily variant and difficulty. Chosen from the player's habits the first time it is
     * asked for on that day and stored, so it can't change while they play during the day.
     */
    fun dailyPick(date: LocalDate = LocalDate.now()): Daily.Pick {
        val key = date.toString()
        _dailyPicks.value[key]?.let(Daily.Pick::fromKey)?.let { return it }
        // A daily already in progress (e.g. started before this version) keeps its puzzle.
        val pick = _savedDaily.value?.takeIf { it.date == key }?.let { Daily.Pick(it.variantEnum, it.difficultyEnum) }
            ?: Daily.pick(date, Daily.weights(playCounts()))
        val map = _dailyPicks.value + (key to pick.key)
        _dailyPicks.value = map
        write("daily_picks", MapSerializer(String.serializer(), String.serializer()), map)
        return pick
    }

    /** The variant and difficulty a past daily had (dailies before stored picks used [Daily.uniformPick]). */
    fun pickOn(date: LocalDate): Daily.Pick =
        _dailyPicks.value[date.toString()]?.let(Daily.Pick::fromKey) ?: Daily.uniformPick(date)

    /** Current daily-challenge streak: counts only while the last win was today or yesterday. */
    fun dailyStreak(today: LocalDate = LocalDate.now()): Int = _stats.value[StatsCategory.DAILY.key]?.let { s ->
        val last = s.lastWinDate?.let(LocalDate::parse)
        if (last == today || last == today.minusDays(1)) s.currentStreak else 0
    } ?: 0

    /** True when today's daily challenge is solved. */
    fun dailySolved(today: LocalDate = LocalDate.now()): Boolean = _daily.value.containsKey(today.toString())

    fun updateSettings(transform: (Settings) -> Settings) {
        _settings.value = transform(_settings.value)
        write("settings", Settings.serializer(), _settings.value)
    }

    fun statsFor(v: Variant, c: StatsCategory): CategoryStats = _stats.value[Keys.stats(v, c)] ?: CategoryStats()

    private fun updateStats(
        v: Variant,
        categories: List<StatsCategory>,
        transform: (StatsCategory, CategoryStats) -> CategoryStats,
    ) {
        val map = _stats.value.toMutableMap()
        for (c in categories) {
            val key = Keys.stats(v, c)
            map[key] = transform(c, map[key] ?: CategoryStats())
        }
        _stats.value = map
        write("stats", statsSer, map)
    }

    /** Daily challenges count for the shared Daily bucket and for their variant's difficulty. */
    private fun categories(kind: GameKind, d: Difficulty) =
        if (kind == GameKind.DAILY) {
            listOf(StatsCategory.OVERALL, StatsCategory.DAILY, StatsCategory.of(d))
        } else {
            listOf(StatsCategory.OVERALL, StatsCategory.of(d))
        }

    /** Remembers that a level was started today; it is locked for a week from now on. */
    fun recordAttempt(v: Variant, d: Difficulty, index: Int, date: LocalDate = LocalDate.now()) {
        val key = Keys.level(v, d)
        val map = _attempts.value + (key to (_attempts.value[key].orEmpty() + (index to date.toString())))
        _attempts.value = map
        write("attempts", attemptsSer, map)
    }

    /**
     * The first day a level can be started again, or null when it can be played now.
     * The game in progress can always be continued.
     */
    fun availableFrom(v: Variant, d: Difficulty, index: Int, today: LocalDate = LocalDate.now()): LocalDate? {
        val saved = savedLevel(v)
        if (saved != null && saved.difficulty == d.id && saved.index == index) return null
        val last = _attempts.value[Keys.level(v, d)]?.get(index)?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        return Attempts.availableFrom(last, today)
    }

    fun recordStart(kind: GameKind, v: Variant, d: Difficulty) =
        updateStats(v, categories(kind, d)) { _, s -> s.copy(started = s.started + 1) }

    /** A level game was thrown away for another one: breaks the win streak. */
    fun recordAbandon(game: SavedGame) =
        updateStats(game.variantEnum, categories(game.kind, game.difficultyEnum)) { _, s -> s.copy(currentStreak = 0) }

    fun recordWin(
        kind: GameKind, v: Variant, d: Difficulty, index: Int, date: LocalDate?,
        timeMs: Long, mistakes: Int, hints: Int,
    ): WinResult {
        val perfect = mistakes == 0 && hints == 0
        val stars = Stars.forResult(timeMs, hints, mistakes, v, d)
        val levelKey = Keys.level(v, d)
        val starKey = if (kind == GameKind.DAILY) DAILY_KEY else levelKey
        val starItem = if (kind == GameKind.DAILY) (date ?: LocalDate.now()).toString() else index.toString()
        val bucket = _stars.value[starKey].orEmpty()
        val starMap = _stars.value + (starKey to (bucket + (starItem to maxOf(stars, bucket[starItem] ?: 0))))
        _stars.value = starMap
        write("stars", starsSer, starMap)
        val today = (date ?: LocalDate.now()).toString()
        val previousBest: Long?
        if (kind == GameKind.DAILY) {
            // Compare with earlier dailies of the same variant and difficulty only.
            previousBest = bestDailyTime(_daily.value - today, Daily.Pick(v, d), ::pickOn)
            val map = _daily.value + (today to timeMs)
            _daily.value = map
            write("daily", dailySer, map)
        } else {
            previousBest = _progress.value[levelKey]?.get(index)
            val levels = _progress.value[levelKey].orEmpty()
            val best = previousBest?.let { minOf(it, timeMs) } ?: timeMs
            val map = _progress.value + (levelKey to (levels + (index to best)))
            _progress.value = map
            write("progress", progressSer, map)
        }
        updateStats(v, categories(kind, d)) { category, s ->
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
        clearGame(kind, v)
        return WinResult(
            timeMs = timeMs,
            bestTimeMs = previousBest?.let { minOf(it, timeMs) } ?: timeMs,
            isNewBest = previousBest == null || timeMs < previousBest,
            mistakes = mistakes,
            hints = hints,
            stars = stars,
        )
    }

    fun saveGame(game: SavedGame) {
        if (game.kind == GameKind.DAILY) {
            _savedDaily.value = game
            write("saved_daily", SavedGame.serializer(), game)
        } else {
            val v = game.variantEnum
            _savedLevels.value = _savedLevels.value + (v to game)
            write(Keys.savedLevel(v), SavedGame.serializer(), game)
        }
    }

    fun clearGame(kind: GameKind, v: Variant) {
        if (kind == GameKind.DAILY) {
            _savedDaily.value = null
            write("saved_daily", SavedGame.serializer(), null)
        } else {
            _savedLevels.value = _savedLevels.value - v
            write(Keys.savedLevel(v), SavedGame.serializer(), null)
        }
    }

    /**
     * The level offered by "New game": the game in progress in this difficulty, else the first
     * unsolved level that is not locked this week, else any level that is not locked.
     * Null when every level was attempted within the last week.
     */
    fun nextLevel(v: Variant, d: Difficulty, count: Int, today: LocalDate = LocalDate.now()): Int? {
        savedLevel(v)?.takeIf { it.difficulty == d.id }?.let { return it.index }
        val solved = _progress.value[Keys.level(v, d)].orEmpty()
        val open = (0 until count).filter { availableFrom(v, d, it, today) == null }
        return open.firstOrNull { it !in solved } ?: open.firstOrNull()
    }

    fun resetStatistics() {
        _stats.value = emptyMap()
        write("stats", statsSer, null)
    }

    companion object {
        const val DAILY_KEY = "daily"

        /** Fastest daily of [daily] (date -> time) whose variant and difficulty were [pick]. */
        fun bestDailyTime(daily: Map<String, Long>, pick: Daily.Pick, pickOn: (LocalDate) -> Daily.Pick): Long? =
            daily.filterKeys { date -> runCatching { pickOn(LocalDate.parse(date)) == pick }.getOrDefault(false) }
                .values.minOrNull()
    }
}
