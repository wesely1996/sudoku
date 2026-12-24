# CLAUDE.md

Free, simple, **fully offline** Sudoku app for Android (Kotlin + Jetpack Compose).

`docs/FLOWS.md` has a diagram of every screen flow and state machine (navigation, game session, cell input, level lifecycle, daily, statistics, tutorial, updater), plus the stored data and the release pipeline. Read it before changing a flow, and update it in the same pull request.

## Git workflow (always follow)

- `main` is the default branch. Never commit or push to `main` directly.
- Every change goes on a feature branch and into `main` through a pull request.
- Merge PRs with **squash and merge** only, and delete the feature branch after the merge.
- Never force-push to `main`.

## Build and test

```bash
./gradlew testDebugUnitTest assembleDebug   # unit tests + dev APK
./gradlew assembleRelease                   # minified release APK
```

You need JDK 17+ and an Android SDK (compileSdk 35) in `local.properties` (`sdk.dir=...`), which is git-ignored. Run the unit tests before opening a PR. A pull request that changes behaviour also updates `README.md` (user-facing features) and `docs/FLOWS.md` (flows and stored data).

## Project layout

- `app/src/main/java/com/wesely/sudoku/`
  - `core/`: pure Kotlin game logic: `Puzzle` (any size, regions, optional diagonals and killer cages), `Variant`, `GameState` (immutable; actions return a new state), `Daily`, `Rules` (stars, weekly attempts), `Version`. Unit-tested in `app/src/test`.
  - `data/`: `AppStore` (all persisted state, SharedPreferences + kotlinx.serialization JSON), `PuzzleRepository` (loads the packs from assets).
  - `ui/`: Compose screens (Home, Levels, Game, Statistics, Settings), `GameViewModel`, `Board` (Canvas), `theme/`.
  - `update/UpdateManager.kt`: user-triggered updater reading the latest GitHub Release.
- `app/src/main/assets/puzzles/<variant>/{easy,medium,hard,expert}.txt`: 1000 lines each. Cells use `0`-`9`, `A`-`C` (10-12); `0` = empty.
  - `classic`, `diagonal`: `puzzle,solution`
  - `jigsaw` (12×12): `puzzle,solution,regions` (regions as letters `a`-`l`)
  - `killer`: `puzzle,solution,cages,sums` (cage index per cell in base 62, sums separated by `.`)
- `tools/generate_puzzles.py` makes the Classic packs. `tools/VariantGenerator.java` (`java tools/VariantGenerator.java`, JDK 17+) makes the Jigsaw, Killer and Diagonal X packs. Both are deterministic. Every puzzle must have a unique solution. Packs are sorted from easiest to hardest.
- Don't regenerate or reorder existing packs: progress, stars and attempts are stored by level index.
- `docs/FLOWS.md`: flows, state machines, persisted keys and CI/CD as Mermaid diagrams.
- `branding/logo.png`: source logo. Launcher icons and `logo_full`/`logo_emblem` drawables are derived from it.

## Rules for the app

- **Offline first:** no analytics, ads, accounts or background network calls. The only network access is the update check that the player starts in Settings.
- **Variants:** Classic, Jigsaw (12×12), Killer and Diagonal X each have their own packs, statistics, stars, weekly attempts and saved game. Storage keys come from `data/Models.kt` `Keys`: Classic uses the original unprefixed keys, and the others are prefixed with the variant id.
- **Daily challenge:** one per day across all variants, personalised.
  - **Weights:** `Daily.weights` builds them from `AppStore.playCounts()` (distinct levels started per variant and difficulty). Each played difficulty also lends weight to its neighbours (`SPREAD`). Unplayed variants get only Easy/Medium with a small share.
  - **Pick:** `Daily.pick(date, weights)` is a date-seeded weighted draw. `AppStore.dailyPick` stores each day's pick in `daily_picks`, so it can't change during the day. `pickOn` returns past picks, falling back to `Daily.uniformPick` (the 1.2.0 rule) for older days.
  - **Puzzle:** `Daily.puzzleFor` picks the puzzle and applies a rotation/reflection plus digit relabelling (none for killer). Keep it deterministic: don't change the seed or the draw order without a reason.
- Persisted JSON models in `data/Models.kt` must stay backward compatible: add fields with defaults and don't rename them.
- **Stars:** `core/Rules.kt` `Stars.forResult`: 1 solved, 2 no hints, 3 no mistakes, 4 under 5 minutes (cumulative). Best stars per puzzle are stored in `AppStore.stars`.
- **Weekly attempts:** starting a level records it in `AppStore.attempts` and locks it for 7 days (`Attempts.availableFrom`); the game in progress stays playable.
- Daily wins count for the shared Daily bucket and for their variant's difficulty and Overall in the statistics.
- **How to play:** `core/Tutorial.kt` defines the lessons per variant. Example boards are cut from real puzzles in the packs, so they're always valid, and `TutorialTest` checks that every task is deducible. Progress (`TutorialProgress`) is stored per variant in `AppStore.tutorial`. The UI is in `ui/TutorialScreens.kt`: collapsible instructions, a task banner, and the board scaled to fit the screen with the buttons pinned at the bottom.
- The colour palette comes from the logo: navy `#1B2A48`, red `#D12732`, cream `#F3E9D2`.

## CI/CD (`.github/workflows/android.yml`)

- **Push to a feature branch:** unit tests plus a dev APK (`.dev` app id, `-dev` version) uploaded as an artifact kept for 7 days.
- **Push to `main`** (i.e. a merged PR): unit tests plus a signed release APK published as GitHub Release `v<major>.<minor>.<patch>`. Only the newest 3 releases and the newest 3 `sudoku-release-*` artifacts are kept.
- **Versioning:** `version.properties` holds major/minor. Releases are `MAJOR.MINOR.PATCH`, where CI counts PATCH up from the latest release with the same major/minor (bump MINOR to release `X.Y.0`). The CI run number (`BUILD_NUMBER`) is the `versionCode`.
- **Signing:** releases use the `SIGNING_*` repository secrets, or fall back to `keystore/debug.keystore`. Every release must be signed with the same key for in-app updates to install.
