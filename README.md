# Sudoku

A simple, fully offline Sudoku game for Android. No ads, no accounts, no tracking.

- **Requirements:** Android 8.0 (API 26) or newer.
- **Google Play:** Classic and Killer are free. Jigsaw and Diagonal X unlock together with a one-time €1 purchase. Google Play installs the updates. Publishing steps are in [docs/PLAY_STORE.md](docs/PLAY_STORE.md).
- **GitHub:** download `sudoku-X.Y.Z.apk` from the [latest release](https://github.com/wesely1996/sudoku/releases/latest) and open it on your phone. Android asks once to allow installing apps from that source. This build has every variant unlocked and updates itself (Settings → Check for updates).
- **Privacy policy:** [docs/PRIVACY.md](docs/PRIVACY.md).
- **How it works inside:** [docs/FLOWS.md](docs/FLOWS.md) has diagrams of every screen flow and state machine.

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
- **Daily runs count toward their variant and difficulty too**: a daily win shows up in the statistics and star totals of its variant's difficulty and Overall, as well as in the shared Daily statistics.
- **Timer**: pauses automatically when the app goes to the background, and you can pause it by hand.
- **Notes, undo, erase, hints**, mistake highlighting, and highlighting of the same number and of the row/column/box.
- **Statistics** per variant: Overall by default. A dropdown switches to a single difficulty or to the shared Daily challenge. Shows games started/won, win rate, perfect wins, best/average time, streaks and hints used.
- **Light/dark theme**, auto-save, and Continue for an unfinished game.
- **Screen readers**: TalkBack reads every cell (position, number or notes, given/hint/wrong, cage sum, diagonal) and can select it.
- **How to play**: an interactive course per variant (rules, singles, notes, pairs, X-Wing, killer cage sums and the 45 rule, jigsaw leftovers, tips).
  - Each step fits on one screen without scrolling, with a collapsible explanation.
  - Tasks give feedback in a popup that closes after 3 seconds or on tap. "Show me" reveals the answer.
  - You can leave at any time and continue later, or go back to any lesson you've reached.
- **Premium variants** (Google Play build): Jigsaw and Diagonal X show a lock and an "Unlock for €1" card. One one-time purchase unlocks both, and Settings → Premium variants restores it on another device. A locked variant still has its How to play course, and the daily challenge only picks unlocked variants. The unlock works offline once bought.
- **In-app updates** (GitHub build, Settings → Check for updates): downloads the latest GitHub release APK and opens the system installer. This is the only time that build goes online.

## Privacy and data

Everything is stored on the phone, in the app's private storage: settings, statistics, solved levels, stars, attempts, saved games, tutorial progress and, on Google Play, whether you own the unlock. Nothing is sent anywhere. The GitHub build's only network request is the update check you start yourself, which reads this repository's latest GitHub release. The Google Play build only talks to the Play Store app on the phone, to buy or restore the unlock. Uninstalling the app deletes all of its data. [docs/FLOWS.md §9](docs/FLOWS.md#9-persisted-state) lists the stored keys.

## Project layout

| Path | What |
| --- | --- |
| `app/src/main/java/com/wesely/sudoku/core/` | Game logic in plain Kotlin: puzzles, variants, game state, daily, stars, tutorial content |
| `app/src/main/java/com/wesely/sudoku/data/` | Local storage (`AppStore`) and puzzle pack loading |
| `app/src/main/java/com/wesely/sudoku/ui/` | Jetpack Compose screens |
| `app/src/main/java/com/wesely/sudoku/billing/` | `PremiumAccess`: is the premium unlock owned, buy, restore |
| `app/src/github/` | GitHub build: everything unlocked, the user-triggered in-app updater (`update/`) and its permissions |
| `app/src/play/` | Google Play build: Play Billing (`billing/PlayPremium.kt`) |
| `fastlane/metadata/android/en-US/` | Play Store listing: texts, icon, feature graphic, screenshots |
| `tools/store_graphics.py` | Makes the store icon and feature graphic from the logo |
| `app/src/test/` | Unit tests (packs, game logic, daily, stars, tutorial) |
| `app/src/main/assets/puzzles/<variant>/` | Bundled puzzle packs, one file per difficulty |
| `tools/generate_puzzles.py` | Generates the Classic packs (`python3 tools/generate_puzzles.py`) |
| `tools/VariantGenerator.java` | Generates the Jigsaw, Killer and Diagonal X packs (`java tools/VariantGenerator.java`) |
| `branding/logo.png` | Source logo; launcher icons are derived from it |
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
- **Premium:** which variants are free, and that the daily only picks unlocked variants.

## Contributing

`main` is protected by convention: every change goes on a feature branch, into a pull request, and is merged with **squash and merge**; delete the branch afterwards. Merging to `main` publishes a release automatically (see below). To release a new minor version, bump `VERSION_MINOR` in `version.properties` in that pull request.

## CI/CD

| Trigger | Result | Kept |
| --- | --- | --- |
| Push to any feature branch | Unit tests + dev APKs (`sudoku-x.y.N-dev.apk` for GitHub, `sudoku-x.y.N-play-dev.apk` for Play; app id `com.wesely.sudoku.dev`, installs next to the release app) as a workflow artifact | 7 days |
| Merge (push) to `main` | Unit tests + signed GitHub APK, published as GitHub Release `vX.Y.Z` and as a workflow artifact. With the `PLAY_UPLOAD_*` secrets, also the Play bundle (`sudoku-play-X.Y.Z.aab`) in the artifact. With `PLAY_SERVICE_ACCOUNT_JSON`, also an upload to the Play internal testing track | newest 3 releases and newest 3 release artifacts. Older ones are deleted automatically |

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

The Google Play bundle has its own upload key (`PLAY_UPLOAD_*` secrets), described in [docs/PLAY_STORE.md](docs/PLAY_STORE.md).
