# Sudoku

A free, simple and fully offline Sudoku game for Android. No ads, no accounts, no tracking.

## Features

- **4 variants**, picked with `<  CLASSIC  >` on the home screen:
  - **Classic**: 9×9 with rows, columns and 3×3 boxes.
  - **Jigsaw**: 12×12 with digits 1–12 and irregular regions.
  - **Killer**: 9×9 with dashed cages. Each cage's digits add up to its sum and don't repeat.
  - **Diagonal X**: 9×9 where both shaded diagonals also hold 1–9.
- **4 difficulties × 1000 levels per variant** (Easy, Medium, Hard, Expert). Each puzzle has exactly one solution. Within a difficulty, levels get gradually harder.
- **Daily challenge**: one new puzzle each day, chosen offline. Its variant and difficulty follow how you play: what you play most comes up most often, then the neighbouring difficulties. A variant you haven't played only comes up as Easy or Medium. Today's pick is fixed once chosen. Tracks a day streak.
- **Stars** (1–4, each needs the ones before): 1★ solved, 2★ no hints, 3★ no mistakes, 4★ under 5 minutes. Mistakes always count, even when "Show mistakes" is off.
- **Once a week**: each level can be attempted once per week. Starting it locks it for 7 days; a game in progress can always be continued.
- **Daily runs count toward their difficulty too**: a daily win shows up in the statistics and star totals of its difficulty as well as in Overall and Daily.
- **Timer**: pauses automatically when the app goes to the background, and you can pause it by hand.
- **Notes, undo, erase, hints**, mistake highlighting, and highlighting of the same number and of the row/column/box.
- **Statistics** per variant: Overall by default. A dropdown switches to a single difficulty or to the shared Daily challenge. Shows games started/won, win rate, perfect wins, best/average time, streaks and hints used.
- **Light/dark theme**, auto-save, and Continue for an unfinished game.
- **How to play**: an interactive course per variant (rules, singles, notes, pairs, X-Wing, killer cage sums and the 45 rule, jigsaw leftovers, tips). Each lesson ends in a small task with instant feedback and a "Show me" button. You can leave at any time and continue later, or go back to any lesson you've reached.
- **In-app updates** (Settings → Check for updates): downloads the latest GitHub release APK and opens the system installer. This is the only time the app goes online.

## Project layout

| Path | What |
| --- | --- |
| `app/` | Android app (Kotlin, Jetpack Compose) |
| `app/src/main/assets/puzzles/<variant>/` | Bundled puzzle packs, one file per difficulty |
| `tools/generate_puzzles.py` | Generates the Classic packs (`python3 tools/generate_puzzles.py`) |
| `tools/VariantGenerator.java` | Generates the Jigsaw, Killer and Diagonal X packs (`java tools/VariantGenerator.java`) |
| `branding/logo.png` | Source logo; launcher icons are derived from it |
| `.github/workflows/android.yml` | CI/CD |

## Build

```bash
./gradlew testDebugUnitTest assembleDebug
```

## CI/CD

| Trigger | Result | Kept |
| --- | --- | --- |
| Push to any feature branch | Unit tests + dev APK (`sudoku-x.y.N-dev.apk`, app id `com.wesely.sudoku.dev`, installs next to the release app) as a workflow artifact | 7 days |
| Merge (push) to `main` | Unit tests + signed release APK, published as GitHub Release `vX.Y.Z` and as a workflow artifact | newest 3 releases and newest 3 release artifacts. Older ones are deleted automatically |

Release versions are `MAJOR.MINOR.PATCH`. Major and minor live in `version.properties`, and the patch counts up automatically from the latest release with the same major.minor, so bumping the minor releases `X.Y.0`. The workflow run number is the `versionCode`, so every build is newer than the last one.

The in-app updater reads the latest GitHub Release of this repository. Updates install over the existing app only if every release is signed with the **same key**.

### Release signing key (recommended)

Until these secrets are set, release builds are signed with the debug key committed in `keystore/`. That works, but it is public. Create your own key once and keep it safe:

```bash
keytool -genkeypair -v -keystore release.jks -alias sudoku -keyalg RSA -keysize 4096 -validity 10000
base64 -w0 release.jks > release.jks.b64
```

Then add these repository secrets (Settings → Secrets and variables → Actions):

- `SIGNING_KEYSTORE_BASE64`: contents of `release.jks.b64`
- `SIGNING_STORE_PASSWORD`, `SIGNING_KEY_ALIAS` (`sudoku`), `SIGNING_KEY_PASSWORD`

Switching from the debug key to your own key means you have to uninstall and reinstall the app once.
