# App flows and state machines

How the Sudoku app moves between screens and states. Every diagram below is taken from the code; the
file and function each one describes is named under its heading. GitHub renders the Mermaid blocks.

Update this file whenever you change a flow.

1. [Screen navigation](#1-screen-navigation)
2. [Game session](#2-game-session)
3. [Cell input](#3-cell-input)
4. [Level lifecycle](#4-level-lifecycle-weekly-attempts)
5. [Daily challenge](#5-daily-challenge)
6. [Statistics, stars and progress](#6-statistics-stars-and-progress)
7. [How to play (tutorial)](#7-how-to-play-tutorial)
8. [Persisted state](#8-persisted-state)
9. [CI/CD and releases](#9-cicd-and-releases)

---

## 1. Screen navigation

`MainActivity.kt` (`AppNavigation`). One activity, Jetpack Navigation routes.

```mermaid
flowchart TD
    Home["home<br/>Daily card · variant selector · How to play<br/>Continue · New game per difficulty"]
    Levels["levels/{variant}<br/>4 tabs × 1000 levels"]
    Game["game/level/{variant}/{difficulty}/{index}"]
    Daily["game/daily"]
    Course["tutorial/{variant}<br/>lesson list"]
    Lesson["lesson/{variant}/{index}"]
    Stats["stats"]
    Settings["settings"]
    Confirm{"Another level of this<br/>variant in progress?"}

    Home -- "Daily card (not yet solved today)" --> Daily
    Home -- "Continue" --> Game
    Home -- "New game: difficulty card" --> Confirm
    Home -- "Levels" --> Levels
    Home -- "How to play" --> Course
    Home -- "Statistics" --> Stats
    Home -- "Settings" --> Settings
    Levels -- "tap an unlocked level" --> Confirm
    Confirm -- "no, or same level" --> Game
    Confirm -- "yes: Start new (old game abandoned)" --> Game
    Confirm -- "Cancel" --> Stay["stay on Home / Levels"]
    Game -- "won: Next level (replaces this screen)" --> Game
    Game -- "back · won: Home" --> Home
    Daily -- "back · won: Done" --> Home
    Course -- "Start / Continue / lesson row" --> Lesson
    Lesson -- "Next lesson (replaces)" --> Lesson
    Lesson -- "✕ or Finish" --> Course
    Levels & Course & Stats & Settings -- "back" --> Home
```

Locked levels can't be opened from the grid; tapping one shows a toast with the day it unlocks.


---

## 2. Game session

`ui/GameViewModel.kt`, `ui/GameScreen.kt`. One `GameViewModel` per game screen.

```mermaid
stateDiagram-v2
    [*] --> Loading
    Loading --> Blocked : level attempted in the last 7 days,<br/>or today's daily already solved
    Loading --> Playing : saved game matches → resume<br/>(values, notes, hints, mistakes, time)
    Loading --> Playing : fresh start → recordAbandon(old)?,<br/>recordAttempt, recordStart
    Blocked --> [*] : Back

    state Playing {
        [*] --> Running
        Running --> Paused : pause button
        Paused --> Running : resume button / tap overlay
        Running --> Background : ON_PAUSE (app hidden)
        Background --> Running : ON_RESUME
        Paused --> Paused : ON_PAUSE / ON_RESUME<br/>(user pause wins)
    }

    Playing --> Won : last cell matches the solution
    Won --> [*] : Next level / Home / Done
    Playing --> [*] : Back (game stays saved)
```

- **Timer:** `elapsed = accumulated + (now − runningSince)`, using `SystemClock.elapsedRealtime`. It runs only
  while the screen is in the foreground, the player hasn't paused, and the game isn't won. The board is hidden while paused.
- **Rules (ⓘ):** the info button opens the variant's rules (`VariantRules`: rules, mistakes, stars with this game's
  4th-star time, and fast input when it's on). It pauses the game while open and resumes on close, unless the player
  had already paused.
- **Saving:** `AppStore.saveGame` runs after every change to saved progress (values, notes, hints, mistakes;
  checked with `GameState.sameProgress`, so selecting a cell or toggling notes mode doesn't write), on pause, when
  the app goes to the background and when the view model is cleared. A won game isn't saved; its slot is cleared instead.
- **Won:** `AppStore.recordWin` updates stars, progress or the daily record, and the statistics (see §6), then
  the win dialog shows time, stars, best time, mistakes and hints. A daily's best time is compared only with
  earlier dailies of the same variant and difficulty (`AppStore.bestDailyTime`).
- **Screen readers:** an invisible node per cell over the board canvas describes the cell (`cellDescription`) and
  offers TalkBack a "Select" action; the nodes don't handle touches. While paused the board is hidden from screen
  readers too.

---

## 3. Cell input

`core/GameState.kt` (immutable; every action returns a new state). The view model ignores
input while paused or won.

```mermaid
flowchart TD
    D["digit d tapped"] --> Sel{"cell selected<br/>and not locked?<br/>(locked = given or hinted)"}
    Sel -- no --> Ignore["no change"]
    Sel -- yes --> Mode{"notes mode?"}
    Mode -- yes --> Empty{"cell empty?"}
    Empty -- no --> Ignore
    Empty -- yes --> Toggle["toggle note d · push undo"]
    Mode -- no --> Same{"already d?"}
    Same -- yes --> Ignore
    Same -- no --> Place["set value d · clear cell notes · push undo"]
    Place --> Wrong{"d breaks a rule? (isConflict)<br/>same number in a row, column,<br/>box/region or diagonal, or a killer<br/>cage repeat / impossible sum"}
    Wrong -- yes --> Mistake["mistakes + 1<br/>(always counted; 'Show mistakes'<br/>only controls the red colour)"]
    Wrong -- no --> AutoNotes
    Mistake --> AutoNotes{"auto-remove notes on<br/>and (no conflict or mistakes hidden)?"}
    AutoNotes -- yes --> Clear["remove note d from all peers"]
    AutoNotes -- no --> Done
    Clear --> Done["isSolved? → Won"]
```

This is `input(d)`. Taps go through `tapDigit` and `tapCell`, which depend on the **Fast input** setting
(`Settings.fastInput`, copied into `GameState.fastInput`):

```mermaid
flowchart TD
    TD["number d tapped"] --> FastD{"fast input?"}
    FastD -- no --> Input["input(d) on the selected cell<br/>(diagram above)"]
    FastD -- yes --> SameD{"d already the<br/>active number?"}
    SameD -- yes --> Off["active number = none<br/>and no cell selected"]
    SameD -- no --> SelD{"no number active and an empty,<br/>editable cell selected?"}
    SelD -- yes --> PutD["input(d) there"]
    SelD -- no --> On
    PutD --> On["active number = d<br/>(key shown filled, d highlighted on the board;<br/>none if all of d is placed)"]
    TC["cell i tapped"] --> SelectI["select i"]
    SelectI --> FastC{"fast input and an<br/>active number d,<br/>cell not locked?"}
    FastC -- no --> Stop["just selected"]
    FastC -- yes --> Notes{"notes mode?"}
    Notes -- yes --> Note["toggle note d (input)"]
    Notes -- no --> Holds{"cell already holds d?"}
    Holds -- yes --> EraseI["erase the cell"]
    Holds -- no --> PlaceD["input(d)"]
    PlaceD --> AllD{"all of d placed?"}
    AllD -- yes --> OffD["active number = none"]
    AllD -- no --> Keep["d stays active"]
```

So with fast input on, picking a number always shows which one is active. Deselecting it (tap it again) lets cells be
selected without filling them; picking a number then fills the selected cell if it's empty and makes it active again.
The active number isn't saved (like the selection). Turning fast input off clears it, and winning clears it.

Other actions:
- **Erase:** clears the value and notes of an unlocked cell.
- **Mistakes:** only a move that breaks a rule is a mistake. A number that differs from the solution but breaks no rule
  isn't counted or marked; it shows up once it clashes with another number, and the puzzle isn't solved until every
  cell matches the solution. Red marks every cell of a clash (a given in a clash keeps its colour on a red background).
  The number pad counts every placed number, so it doesn't give away wrong ones either.
- **Undo:** restores the last snapshot of values, notes and hinted cells, up to 200 steps. Mistakes and hints aren't undone.
- **Hint:** fills the selected cell, or the first wrong or empty cell, with the solution and locks it. Hints count +1.
  Each game allows `Hints.perGame(difficulty)` hints (Easy 7, Medium 5, Hard 3, Expert 1; `GameState.hintLimit`). When
  they're used up, `hint()` does nothing and the Hint button is disabled; the counter shows "used / limit".

---

## 4. Level lifecycle (weekly attempts)

`data/AppStore.kt` (`recordAttempt`, `availableFrom`, `nextLevel`), `core/Rules.kt` (`Attempts`).
Applies to each level of each variant and difficulty separately.

```mermaid
stateDiagram-v2
    [*] --> Available
    Available --> InProgress : started (attempt date recorded)
    InProgress --> InProgress : left and continued (any day)
    InProgress --> Solved : won (best time and best stars kept)
    InProgress --> Abandoned : another level of the same variant started<br/>(win streak reset)
    Solved --> Locked
    Abandoned --> Locked
    Locked --> Available : 7 days after the attempt
    note right of Locked
        The grid shows a lock and the days left.
        New game skips locked levels and shows
        "All attempted this week" when none are left.
    end note
```

`nextLevel` picks, in order: the game in progress for that difficulty, the first unsolved unlocked level, then
any unlocked level, else none.

---

## 5. Daily challenge

`core/Daily.kt`, `data/AppStore.kt` (`dailyPick`, `pickOn`, `playCounts`), `data/PuzzleRepository.kt`.

```mermaid
flowchart TD
    Start["Home shows today or the daily screen opens"] --> Stored{"pick stored for today<br/>in daily_picks?"}
    Stored -- yes --> Use["use it"]
    Stored -- no --> InProg{"saved daily from today<br/>(e.g. from an older version)?"}
    InProg -- yes --> Keep["use its variant and difficulty"]
    InProg -- no --> Weights["Daily.weights(playCounts)<br/>played: counts spread to neighbours ×1 / .4 / .1 / .03<br/>unplayed variant: Easy and Medium only, ~5% share each<br/>new player: Easy/Medium of every variant equally"]
    Weights --> Draw["Daily.pick(date, weights)<br/>date-seeded weighted draw"]
    Keep --> Save["store the pick for today"]
    Draw --> Save
    Save --> Use
    Use --> Puzzle["Daily.puzzleFor(date, pack)<br/>date-seeded puzzle + rotation/reflection<br/>+ digit relabelling (not for killer)"]
    Puzzle --> Play["game/daily (see §2)"]
```

- **Once per day:** the daily screen is blocked once today's date is in `daily`.
- **Statistics:** past days are attributed to a variant and difficulty with `pickOn(date)`. It reads the stored pick, or uses
  `Daily.uniformPick` (the version 1.2.0 rule, which only ever draws the four 1.2.0 variants, never Mini) for days from before picks were stored.
- **Determinism:** the same date and weights always give the same daily. Don't change the seed or the order of draws.

### Daily reminder

`core/Reminder.kt` (when and what), `reminder/DailyReminder.kt` (Android: channel, alarm, notification, receivers).

```mermaid
flowchart TD
    Start["app start · reminder setting or time changed<br/>· boot / app update / clock or time zone change"] --> On{"Settings.dailyReminder?"}
    On -- no --> Cancel["cancel the alarm"]
    On -- yes --> Alarm["inexact alarm (setAndAllowWhileIdle)<br/>at Reminder.next(now, reminderMinute)<br/>= today at that time, else tomorrow"]
    Alarm --> Fire["DailyReminderReceiver"]
    Fire --> Check{"reminder on, notifications allowed<br/>and today's daily not solved?"}
    Check -- yes --> Notify["notification: today's variant · difficulty<br/>(+ streak); tap → game/daily"]
    Check -- no --> Skip["nothing"]
    Notify & Skip --> Again["schedule tomorrow's alarm"]
```

- **Permission:** Android 13+ needs `POST_NOTIFICATIONS`. The app asks once on first launch (`notificationsAsked`); a
  refusal turns the reminder off. Turning it on in Settings asks again; if Android blocks notifications, Settings says
  so and links to the app's notification settings.
- **No network:** the notification is local. `RECEIVE_BOOT_COMPLETED` only re-schedules the alarm after a reboot.
- **Opening:** the notification starts `MainActivity` with `open_daily`, which navigates to `game/daily`.

---

## 6. Statistics, stars and progress

`data/AppStore.kt` (`recordStart`, `recordAbandon`, `recordWin`), `data/Models.kt` (`Keys`, `CategoryStats`).

```mermaid
flowchart LR
    subgraph Events
        S["recordStart"]
        A["recordAbandon"]
        W["recordWin"]
    end
    subgraph "Buckets for variant v"
        O["v: Overall"]
        Dd["v: Easy / Medium / Hard / Expert"]
    end
    Daily["Daily (shared by all variants)"]
    S -- "started + 1" --> O & Dd
    S -- "if daily" --> Daily
    A -- "current streak = 0" --> O & Dd
    W -- "won, perfect, time, best, streak, hints" --> O & Dd
    W -- "if daily (streak counts days)" --> Daily
    W --> Stars["stars: best per level, or per date for dailies"]
    W --> Progress["progress: best time per level<br/>or daily: date → time"]
```

- **Stars** (`Stars.forResult`): 1 for solving, 2 with no hints, 3 also with no mistakes, 4 also under
  `Stars.fastMinutes(variant, difficulty)`: Classic 5/7/10/15, Diagonal X 6/8/12/17, Killer 12/15/20/30, Mini 2/3/4/5 and Jigsaw
  12/16/22/30 minutes for Easy/Medium/Hard/Expert. A daily uses its pick's variant and difficulty.
- **Overall is its own bucket**, updated together with the difficulty bucket. The Statistics screen derives stars and
  solved levels from the stored stars and progress, adding daily stars to the variant and difficulty from `pickOn`.
- **Reset statistics** clears only the buckets. Solved levels, stars and attempts stay.

---

## 7. How to play (tutorial)

`core/Tutorial.kt` (content), `ui/TutorialScreens.kt` (UI), `TutorialProgress` in `data/Models.kt`.

### Course progress (per variant)

```mermaid
stateDiagram-v2
    [*] --> NotStarted
    NotStarted --> InLesson : Start the first lesson
    InLesson --> InLesson : Next / Back (step saved on every change)
    InLesson --> Left : ✕ (lesson and step kept)
    Left --> InLesson : Continue (resumes at the saved step)
    InLesson --> InLesson : Next lesson<br/>(lesson marked completed, next unlocked)
    InLesson --> CourseDone : Finish on the last lesson
    CourseDone --> InLesson : Review any lesson
```

A lesson can be opened when its index ≤ `unlockedUpTo`, which is the higher of the saved lesson and the last
completed lesson + 1. A completed lesson can be stepped through without solving its tasks again.

The continue point only moves forward (`TutorialProgress.visit` and `complete`). Reviewing or finishing an
earlier lesson leaves "Continue" on the furthest lesson reached. Once every lesson is done, Home's button reads
"How to play … · review".

### One step

```mermaid
stateDiagram-v2
    [*] --> Reading : step without a task
    [*] --> YourTurn : step with a task
    Reading --> [*] : Next
    YourTurn --> YourTurn : wrong cell or digit → red popup<br/>(closes after 3 s or on tap)
    YourTurn --> Done : right answer → green popup
    YourTurn --> Done : Show me (answer revealed)
    Done --> [*] : Next / Next lesson / Finish
```

- **Layout:** a step must fit on screen without scrolling. From top to bottom: the task card with a collapsible
  explanation, the board in the remaining space, the number pad, and Back / Show me / Next.
- **Tasks:** `Fill` means place a digit in a cell, which may be preselected. `Tap` means tap one of a set of cells.

---

## 8. Persisted state

Everything lives in one `SharedPreferences` file (`sudoku`) as JSON, written by `data/AppStore.kt`.
`v:` stands for the variant prefix: none for Classic, `jigsaw:`, `killer:`, `diagonal:` or `mini:` for the others.

| Key | Content |
| --- | --- |
| `settings` | theme, gameplay toggles, selected variant, daily reminder on/off and time (`reminderMinute`), `notificationsAsked` |
| `stats` | `CategoryStats` per bucket: `v:overall`, `v:easy` … `v:expert`, and the shared `daily` |
| `progress` | `v:difficulty` → level index → best time |
| `stars` | `v:difficulty` → level index → best stars; `daily` → date → stars |
| `attempts` | `v:difficulty` → level index → date last started |
| `daily` | date → solve time of the daily |
| `daily_picks` | date → `variant:difficulty` of that day's daily |
| `saved_level`, `saved_level_<variant>` | the level game in progress per variant |
| `saved_daily` | the daily game in progress |
| `tutorial` | variant → `TutorialProgress` (lesson, step, completed lessons) |

The models must stay backward compatible: add new fields with defaults, and never rename keys or fields.

---

## 9. CI/CD and releases

`.github/workflows/android.yml`, `version.properties`.

```mermaid
flowchart TD
    Push["git push"] --> Branch{"branch?"}
    Branch -- "feature branch" --> Dev["Dev build<br/>unit tests (both flavors)<br/>→ assembleGithubDebug, assemblePlayDebug"]
    Dev --> DevArt["artifact sudoku-dev-X.Y.N-dev<br/>-dev.apk (github) + -play-dev.apk<br/>(.dev app id) · kept 7 days"]
    Branch -- "main (squash-merged PR)" --> Rel["Release build<br/>unit tests (both flavors)"]
    Rel --> Ver["version = MAJOR.MINOR from version.properties<br/>+ PATCH = latest vMAJOR.MINOR.* release + 1 (or 0)"]
    Ver --> Sign{"SIGNING_* secrets set?"}
    Sign -- yes --> Key["github APK: release key"]
    Sign -- no --> Debug["github APK: keystore/debug.keystore<br/>(warning)"]
    Key & Debug --> PlayKey{"PLAY_UPLOAD_* secrets set?"}
    PlayKey -- yes --> Both["assembleGithubRelease + bundlePlayRelease"]
    PlayKey -- no --> Apk["assembleGithubRelease only<br/>(warning)"]
    Both & Apk --> Publish["artifact sudoku-release-X.Y.Z (90 days):<br/>APK (+ Play .aab and mapping)<br/>GitHub Release vX.Y.Z with the APK"]
    Publish --> Upload{"PLAY_SERVICE_ACCOUNT_JSON set<br/>and bundle built?"}
    Upload -- yes --> Internal["upload .aab to the Play internal track"]
    Upload -- no --> Prune
    Internal --> Prune["keep newest 3 releases (tags deleted)<br/>and newest 3 release artifacts"]
```

- **Workflow:** feature branch → pull request → squash and merge → automatic release. Bump `VERSION_MINOR` in the
  PR to release `X.Y.0`; otherwise the merge releases the next patch.
- **versionCode** is the workflow run number, so every build is newer than the one before.
