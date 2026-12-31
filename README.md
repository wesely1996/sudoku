# Slavdoku

Slavdoku is a free, simple and fully offline Sudoku game for Android by **Nightlight Studio**. No ads, no accounts, no tracking.

- **Requirements:** Android 8.0 (API 26) or newer.
- **Google Play:** the way to get Slavdoku; Google Play installs the updates. Publishing steps are in [docs/PLAY_STORE.md](docs/PLAY_STORE.md).
- **GitHub:** `sudoku-X.Y.Z.apk` is also on the [latest release](https://github.com/wesely1996/sudoku/releases/latest) for sideloading. Android asks once to allow installing apps from that source. To update, download and install the newer APK by hand: the app has no updater.
- **Privacy policy:** [docs/PRIVACY.md](docs/PRIVACY.md). **Terms of Service:** [docs/TERMS.md](docs/TERMS.md).
- **How it works inside:** [docs/FLOWS.md](docs/FLOWS.md) has diagrams of every screen flow and state machine.

## Features

- **5 variants**, picked with `<  CLASSIC  >` on the home screen:
  - **Classic**: 9×9 with rows, columns and 3×3 boxes.
  - **Mini**: 6×6 with digits 1–6 and boxes of 2 rows × 3 columns. Quick games, good for learning.
  - **Jigsaw**: 12×12 with digits 1–12 and irregular regions.
  - **Killer**: 9×9 with dashed cages. Each cage's digits add up to its sum and don't repeat.
  - **Diagonal X**: 9×9 where both shaded diagonals also hold 1–9.
- **4 difficulties × 1000 levels per variant** (Easy, Medium, Hard, Expert). Each puzzle has exactly one solution. Within a difficulty, levels get gradually harder.
- **Daily challenge**: one new puzzle each day, chosen offline. Its variant and difficulty follow how you play: what you play most comes up most often, then the neighbouring difficulties. A variant you haven't played only comes up as Easy or Medium. Today's pick is fixed once chosen. Tracks a day streak.
- **Daily reminder** (Settings → Daily reminder, on by default): a notification at the time you choose (09:00 by default) when today's daily isn't solved yet. It names today's variant and difficulty and your streak, and opens the daily when tapped. Android 13+ asks once for permission; turn it off any time in Settings.
- **Stars** (1–4, each needs the ones before): 1★ solved, 2★ no hints, 3★ no mistakes, 4★ fast enough for the variant and difficulty (set near the fastest quarter of published solve times). A mistake is a move that breaks a rule: the same number twice in a row, column, box, region or diagonal, or in Killer a repeat in a cage or a cage that can't reach its sum. A wrong number that breaks no rule isn't counted or shown. Mistakes count even when "Show mistakes" is off. The daily uses its own variant and difficulty.

  | 4★ under | Easy | Medium | Hard | Expert |
  |---|---|---|---|---|
  | Classic | 5 min | 7 min | 10 min | 15 min |
  | Diagonal X | 6 min | 8 min | 12 min | 17 min |
  | Killer | 12 min | 15 min | 20 min | 30 min |
  | Jigsaw 12×12 | 12 min | 16 min | 22 min | 30 min |
  | Mini 6×6 | 2 min | 3 min | 4 min | 5 min |
- **Once a week**: each level can be attempted once per week. Starting it locks it for 7 days; a game in progress can always be continued.
- **Daily runs count toward their variant and difficulty too**: a daily win shows up in the statistics and star totals of its variant's difficulty and Overall, as well as in the shared Daily statistics.
- **Timer**: pauses automatically when the app goes to the background, and you can pause it by hand.
- **Notes, undo, erase, hints** (Easy 7, Medium 5, Hard 3, Expert 1 per game; the counter shows how many are used), red marking of numbers that break a rule, and highlighting of the same number and of the row/column/box.
- **Fast input** (Settings, off by default): pick a number first, then tap cells to fill them. The picked number is always highlighted (filled key, and every copy on the board) and stays picked until you pick another one. If an empty cell is selected when you pick a number, it goes there too. Tap the number again to deselect it; then tapping cells only selects them. Tapping a cell that already holds the active number clears it. In notes mode it toggles notes.
- **Rules while playing**: the ⓘ button in a game shows the variant's rules, what counts as a mistake and the stars, with this game's 4th-star time. The timer pauses while it's open.
- **Statistics** per variant: Overall by default. A dropdown switches to a single difficulty or to the shared Daily challenge. Shows games started/won, win rate, perfect wins, best/average time, streaks and hints used.
- **Themes**: System, Light, Dark and Pink. Pink also switches Home's logo and the launcher icon to a pink version. Auto-save, and Continue for an unfinished game.
- **Screen readers**: TalkBack reads every cell (position, number or notes, given/hint/wrong, cage sum, diagonal) and can select it.
- **How to play**: an interactive course per variant (rules, singles, notes, pairs, X-Wing, killer cage sums and the 45 rule, jigsaw leftovers, tips; Mini has a short 5-lesson course).
  - Each step fits on one screen without scrolling, with a collapsible explanation.
  - Tasks give feedback in a popup that closes after 3 seconds or on tap. "Show me" reveals the answer.
  - You can leave at any time and continue later, or go back to any lesson you've reached.

## Privacy and data

Everything is stored on the phone, in the app's private storage: settings, statistics, solved levels, stars, attempts, saved games and tutorial progress. Nothing is sent anywhere: the app makes no network requests at all. Its only permissions are for the daily reminder: showing notifications and re-scheduling the reminder after a reboot. Uninstalling the app deletes all of its data. [docs/FLOWS.md §8](docs/FLOWS.md#8-persisted-state) lists the stored keys.

## Project layout

| Path | What |
| --- | --- |
| `app/src/main/java/com/wesely/sudoku/core/` | Game logic in plain Kotlin: puzzles, variants, game state, daily, stars, tutorial content |
| `app/src/main/java/com/wesely/sudoku/data/` | Local storage (`AppStore`) and puzzle pack loading |
| `app/src/main/java/com/wesely/sudoku/ui/` | Jetpack Compose screens |
| `fastlane/metadata/android/en-US/` | Play Store listing: texts, icon, feature graphic, screenshots |
| `tools/store_graphics.py` | Makes the store icon and feature graphic from the logo |
| `app/src/test/` | Unit tests (packs, game logic, daily, stars, tutorial) |
| `app/src/main/assets/puzzles/<variant>/` | Bundled puzzle packs, one file per difficulty |
| `tools/generate_puzzles.py` | Generates the Classic packs (`python3 tools/generate_puzzles.py`) |
| `tools/VariantGenerator.java` | Generates the Jigsaw, Killer, Diagonal X and Mini packs (`java tools/VariantGenerator.java`) |
| `branding/logo.png` | Source logo of the app; launcher icons are derived from it |
| `branding/nightlight_studio.png`, `branding/nightlight_emblem.png` | Nightlight Studio logo (with and without the name). `studio_emblem` in the app is made from the emblem |
| `.github/workflows/android.yml` | CI/CD |
| `docs/FLOWS.md` | Screen flows, state machines, stored data, release pipeline |
| `CLAUDE.md` | Conventions for working on the code |

## Build and test

You need JDK 17+ and the Android SDK (compileSdk 36); put `sdk.dir=…` in `local.properties`.

```bash
./gradlew testGithubDebugUnitTest testPlayDebugUnitTest assembleGithubDebug   # unit tests + dev APK
./gradlew assembleGithubRelease   # minified GitHub release APK
./gradlew bundlePlayRelease       # Google Play bundle (.aab)
```

The unit tests check:
- **Puzzle packs:** every pack in every variant (1000 valid, unique puzzles per difficulty, cage sums, irregular Jigsaw regions).
- **Game logic:** gameplay and the star rules.
- **Weekly locks:** levels lock for 7 days after an attempt.
- **Daily challenge:** it's deterministic, valid and weighted by how you play.
- **How to play:** every task can be deduced with the technique it teaches.

## Contributing

`main` is protected by convention: every change goes on a feature branch, into a pull request, and is merged with **squash and merge**; delete the branch afterwards. Merging to `main` publishes a release automatically (see below). To release a new minor version, bump `VERSION_MINOR` in `version.properties` in that pull request.

## CI/CD

| Trigger | Result | Kept |
| --- | --- | --- |
| Push to any feature branch | Unit tests + dev APKs (`sudoku-x.y.N-dev.apk` for GitHub, `sudoku-x.y.N-play-dev.apk` for Play; app ids `com.wesely.sudoku.dev` and `com.nightlightstudio.slavdoku.dev`, install next to the release app) as a workflow artifact | 7 days |
| Merge (push) to `main` | Unit tests + signed GitHub APK, published as GitHub Release `vX.Y.Z` and as a workflow artifact. With the `PLAY_UPLOAD_*` secrets, also the Play bundle (`sudoku-play-X.Y.Z.aab`) in the artifact. With `PLAY_SERVICE_ACCOUNT_JSON`, also an upload to the Play internal testing track | newest 3 releases and newest 3 release artifacts. Older ones are deleted automatically |

Release versions are `MAJOR.MINOR.PATCH`. Major and minor live in `version.properties`, and the patch counts up automatically from the latest release with the same major.minor, so bumping the minor releases `X.Y.0`. The workflow run number is the `versionCode`, so every build is newer than the last one.

A newer GitHub APK installs over the existing app only if every release is signed with the **same key**.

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

The Google Play bundle has its own upload key (`PLAY_UPLOAD_*` secrets), described in [docs/PLAY_STORE.md](docs/PLAY_STORE.md).
