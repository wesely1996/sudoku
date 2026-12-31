# CLAUDE.md

**Slavdoku**: a free, simple, **fully offline** Sudoku app for Android (Kotlin + Jetpack Compose), on Google Play and GitHub Releases.

The name is `APP_NAME` in `ui/Common.kt` and `app_name` in `app/build.gradle.kts`. Package names: `com.nightlightstudio.slavdoku` on Google Play (permanent), `com.wesely.sudoku` for the GitHub APK (kept so existing installs can be updated over). The Kotlin namespace stays `com.wesely.sudoku`.

`docs/FLOWS.md` has a diagram of every screen flow and state machine (navigation, game session, cell input, level lifecycle, daily, statistics, tutorial), plus the stored data and the release pipeline. Read it before changing a flow, and update it in the same pull request.

## Git workflow (always follow)

- `main` is the default branch. Never commit or push to `main` directly.
- Every change goes on a feature branch and into `main` through a pull request.
- Merge PRs with **squash and merge** only, and delete the feature branch after the merge.
- Never force-push to `main`.

## Build and test

```bash
./gradlew testGithubDebugUnitTest testPlayDebugUnitTest assembleGithubDebug   # unit tests + dev APK
./gradlew assembleGithubRelease bundlePlayRelease                             # release APK + Play bundle
```

You need JDK 17+ and an Android SDK (compileSdk 36) in `local.properties` (`sdk.dir=...`), which is git-ignored. Run the unit tests before opening a PR. A pull request that changes behaviour also updates `README.md` (user-facing features) and `docs/FLOWS.md` (flows and stored data).

## Project layout

- `app/src/main/java/com/wesely/sudoku/`
  - `core/`: pure Kotlin game logic: `Puzzle` (any size, regions, optional diagonals and killer cages), `Variant`, `GameState` (immutable; actions return a new state), `Daily`, `Rules` (stars, weekly attempts, `formatTime`). Unit-tested in `app/src/test`.
  - `data/`: `AppStore` (all persisted state, SharedPreferences + kotlinx.serialization JSON), `PuzzleRepository` (loads the packs from assets).
  - `ui/`: Compose screens (Home, Levels, Game, Statistics, Settings), `GameViewModel`, `Board` (Canvas), `theme/`.
- **Flavors** (dimension `distribution`, see `docs/PLAY_STORE.md`), configured only in `app/build.gradle.kts`: `github` (APK on GitHub Releases, package `com.wesely.sudoku`) and `play` (Google Play bundle, package `com.nightlightstudio.slavdoku`, upload key). The code is the same; the only permissions are `POST_NOTIFICATIONS` and `RECEIVE_BOOT_COMPLETED` for the daily reminder. Updates come from Google Play: there is no in-app updater, and never add one or `REQUEST_INSTALL_PACKAGES` (Play policy forbids self-updates).
- `fastlane/metadata/android/en-US/`: Play Store listing texts and images (`tools/store_graphics.py` makes the icon and feature graphic). `docs/PRIVACY.md`: the privacy policy linked from Play; update it if the app ever stores or sends anything new. `docs/TERMS.md`: the Terms of Service linked from Play; keep them in line with what the app does.
- `app/src/main/assets/puzzles/<variant>/{easy,medium,hard,expert}.txt`: 1000 lines each. Cells use `0`-`9`, `A`-`C` (10-12); `0` = empty.
  - `classic`, `diagonal`, `mini` (6×6): `puzzle,solution`
  - `jigsaw` (12×12): `puzzle,solution,regions` (regions as letters `a`-`l`)
  - `killer`: `puzzle,solution,cages,sums` (cage index per cell in base 62, sums separated by `.`)
- `tools/generate_puzzles.py` makes the Classic packs. `tools/VariantGenerator.java` (`java tools/VariantGenerator.java`, JDK 17+) makes the Jigsaw, Killer, Diagonal X and Mini packs (one variant alone: `java tools/VariantGenerator.java 1000 mini`; each variant has a fixed seed index in `VARIANTS`, append new ones at the end). Both are deterministic. Every puzzle must have a unique solution. Packs are sorted from easiest to hardest.
- Don't regenerate or reorder existing packs: progress, stars and attempts are stored by level index.
- `docs/FLOWS.md`: flows, state machines, persisted keys and CI/CD as Mermaid diagrams.
- `branding/logo.png`: source logo of the app. Launcher icons and the `logo_emblem` drawable are derived from it. Home shows the emblem with the name as text.
- The publisher is **Nightlight Studio** (`STUDIO_NAME` in `ui/Common.kt`): shown at the bottom of Home and in Settings > About. Its logo is `branding/nightlight_studio.png` (with the name) and `branding/nightlight_emblem.png`; the `studio_emblem` drawable and the Play developer page images come from the emblem.

## Rules for the app

- **Offline first:** no analytics, ads, accounts or background network calls. The app has no network access at all.
- **Free:** every variant and feature is free in both builds. No in-app purchases, no ads.
- **Variants:** Classic, Jigsaw (12×12), Killer, Diagonal X and Mini (6×6, 2×3 boxes) each have their own packs, statistics, stars, weekly attempts and saved game. The selector follows `Variant.menuOrder` (Mini after Classic); the enum order is fixed because the daily draws picks in that order, so add new variants at the end of the enum. `Daily.uniformPick` keeps the four 1.2.0 variants. Storage keys come from `data/Models.kt` `Keys`: Classic uses the original unprefixed keys, and the others are prefixed with the variant id.
- **Daily challenge:** one per day across all variants, personalised.
  - **Weights:** `Daily.weights` builds them from `AppStore.playCounts()` (distinct levels started per variant and difficulty). Each played difficulty also lends weight to its neighbours (`SPREAD`). Unplayed variants get only Easy/Medium with a small share.
  - **Pick:** `Daily.pick(date, weights)` is a date-seeded weighted draw. `AppStore.dailyPick` stores each day's pick in `daily_picks`, so it can't change during the day. `pickOn` returns past picks, falling back to `Daily.uniformPick` (the 1.2.0 rule) for older days.
  - **Puzzle:** `Daily.puzzleFor` picks the puzzle and applies a rotation/reflection plus digit relabelling (none for killer). Keep it deterministic: don't change the seed or the draw order without a reason.
- Persisted JSON models in `data/Models.kt` must stay backward compatible: add fields with defaults and don't rename them.
- **Daily reminder:** `core/Reminder.kt` (next time, message) and `reminder/DailyReminder.kt` (notification channel, inexact `AlarmManager` alarm one day at a time, `DailyReminderReceiver` not exported, `ReminderRescheduleReceiver` for boot/update/clock changes). Settings: `dailyReminder` (default on), `reminderMinute`, `notificationsAsked`. It notifies only when today's daily is unsolved; never add exact alarms or network access for it.
- **Fast input:** `Settings.fastInput` → `GameState.fastInput`. In fast input, `tapDigit` sets `activeDigit` (not saved) and `tapCell` fills each tapped cell with it. Picking a number always makes it the active (highlighted) number; if no number was active and an empty editable cell is selected, it also goes there. Tapping the active number again clears it and the selection, so cells can be selected without filling them. Without fast input, taps work as before (select, then `input`).
- **Hints:** `core/Rules.kt` `Hints.perGame(difficulty)`: Easy 7, Medium 5, Hard 3, Expert 1 per game, passed to `GameState.hintLimit` by the view model (unlimited by default, for tests and tutorials).
- **Rules dialog:** the ⓘ button in `GameScreen` shows `core/Rules.kt` `VariantRules` (rules per variant, mistakes, stars) and pauses the game while open.
- **Mistakes:** only rule conflicts (`GameState.isConflict`: a repeat in a row, column, region or diagonal, or a killer cage repeat or unreachable sum) count as mistakes and are shown in red. A number that merely differs from the solution (`isWrong`) is never shown or counted; only `hint()` uses it. `remaining(d)` counts every placed number so the number pad doesn't leak the solution.
- **Stars:** `core/Rules.kt` `Stars.forResult`: 1 solved, 2 no hints, 3 no mistakes, 4 under `Stars.fastMinutes(variant, difficulty)` (cumulative). The limits are a table: Classic 5/7/10/15, Diagonal X 6/8/12/17, Killer 12/15/20/30, Jigsaw 12/16/22/30, Mini 2/3/4/5 minutes for Easy/Medium/Hard/Expert. Best stars per puzzle are stored in `AppStore.stars` and never recomputed.
- **Weekly attempts:** starting a level records it in `AppStore.attempts` and locks it for 7 days (`Attempts.availableFrom`); the game in progress stays playable.
- Daily wins count for the shared Daily bucket and for their variant's difficulty and Overall in the statistics.
- **How to play:** `core/Tutorial.kt` defines the lessons per variant. Example boards are cut from real puzzles in the packs, so they're always valid, and `TutorialTest` checks that every task is deducible. Progress (`TutorialProgress`) is stored per variant in `AppStore.tutorial`. The UI is in `ui/TutorialScreens.kt`: collapsible instructions, a task banner, and the board scaled to fit the screen with the buttons pinned at the bottom.
- The colour palette comes from the logo: navy `#1B2A48`, red `#D12732`, cream `#F3E9D2`. Themes (`ThemeMode`): System, Light, Dark and Pink (a light theme in rose tones); each has a `BoardColors` and a Material colour scheme in `ui/theme/Theme.kt`. Pink also uses the pink logo: `logo_emblem_pink` on Home and the pink launcher icon via `ui/AppIcon.kt`, which enables one of two launcher `activity-alias`es in the manifest (`.LauncherDefault`, `.LauncherPink`; MainActivity itself has no launcher filter). `tools/pink_logo.py` regenerates the pink images from the originals.

## CI/CD (`.github/workflows/android.yml`)

- **Push to a feature branch:** unit tests (both flavors) plus dev APKs of both flavors (`.dev` app id, `-dev` version) uploaded as an artifact kept for 7 days.
- **Push to `main`** (i.e. a merged PR): unit tests plus a signed github APK published as GitHub Release `v<major>.<minor>.<patch>`.
  - With the `PLAY_UPLOAD_*` secrets, CI also builds the signed Play bundle and its mapping file, in the same artifact.
  - With `PLAY_SERVICE_ACCOUNT_JSON`, CI also uploads the bundle to the Play internal testing track.
  - Only the newest 3 releases and the newest 3 `sudoku-release-*` artifacts are kept.
- **Versioning:** `version.properties` holds major/minor. Releases are `MAJOR.MINOR.PATCH`, where CI counts PATCH up from the latest release with the same major/minor (bump MINOR to release `X.Y.0`). The CI run number (`BUILD_NUMBER`) is the `versionCode`.
- **Signing:** GitHub APKs use the `SIGNING_*` repository secrets, or fall back to `keystore/debug.keystore`. Every GitHub release must be signed with the same key so a newer APK installs over an older one. The Play bundle uses the separate `PLAY_UPLOAD_*` upload key (Play App Signing).
