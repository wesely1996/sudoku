# CLAUDE.md

Free, simple, **fully offline** Sudoku app for Android (Kotlin + Jetpack Compose).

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

You need an Android SDK (compileSdk 35) in `local.properties` (`sdk.dir=...`), which is git-ignored. Run the unit tests before opening a PR.

## Project layout

- `app/src/main/java/com/wesely/sudoku/`
  - `core/`: pure Kotlin game logic: `Puzzle`, `GameState` (immutable; actions return a new state), `Daily`, `Version`. Unit-tested in `app/src/test`.
  - `data/`: `AppStore` (all persisted state, SharedPreferences + kotlinx.serialization JSON), `PuzzleRepository` (loads the packs from assets).
  - `ui/`: Compose screens (Home, Levels, Game, Statistics, Settings), `GameViewModel`, `Board` (Canvas), `theme/`.
  - `update/UpdateManager.kt`: user-triggered updater reading the latest GitHub Release.
- `app/src/main/assets/puzzles/{easy,medium,hard,expert}.txt`: 1000 lines each, `puzzle,solution` (81 digits each, `0` = empty).
- `tools/generate_puzzles.py`: regenerates the packs deterministically (`python3 tools/generate_puzzles.py`). Every puzzle must have a unique solution. The packs are sorted from most to fewest clues.
- `branding/logo.png`: source logo. Launcher icons and `logo_full`/`logo_emblem` drawables are derived from it.

## Rules for the app

- **Offline first:** no analytics, ads, accounts or background network calls. The only network access is the update check that the player starts in Settings.
- The daily challenge must stay deterministic for a given date. It uses `kotlin.random.Random(seed)` with symmetry transforms of a bundled puzzle, so don't change the seed or the transform order without a reason.
- Persisted JSON models in `data/Models.kt` must stay backward compatible: add fields with defaults and don't rename them.
- **Stars:** `core/Rules.kt` `Stars.forResult`: 1 solved, 2 no hints, 3 no mistakes, 4 under 5 minutes (cumulative). Best stars per puzzle are stored in `AppStore.stars`.
- **Weekly attempts:** starting a level records it in `AppStore.attempts` and locks it for 7 days (`Attempts.availableFrom`); the game in progress stays playable.
- Daily wins count for the Daily bucket, their difficulty and Overall in the statistics.
- The colour palette comes from the logo: navy `#1B2A48`, red `#D12732`, cream `#F3E9D2`.

## CI/CD (`.github/workflows/android.yml`)

- **Push to a feature branch:** unit tests plus a dev APK (`.dev` app id, `-dev` version) uploaded as an artifact kept for 7 days.
- **Push to `main`** (i.e. a merged PR): unit tests plus a signed release APK published as GitHub Release `v<major>.<minor>.<patch>`. Only the newest 3 releases and the newest 3 `sudoku-release-*` artifacts are kept.
- **Versioning:** `version.properties` holds major/minor. Releases are `MAJOR.MINOR.PATCH`, where CI counts PATCH up from the latest release with the same major/minor (bump MINOR to release `X.Y.0`). The CI run number (`BUILD_NUMBER`) is the `versionCode`.
- **Signing:** releases use the `SIGNING_*` repository secrets, or fall back to `keystore/debug.keystore`. Every release must be signed with the same key for in-app updates to install.
