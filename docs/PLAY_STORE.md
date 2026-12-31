# Publishing on Google Play

The app comes in two builds (Gradle product flavors, dimension `distribution`):

| | `github` | `play` |
|---|---|---|
| Where | APK on GitHub Releases | Bundle (`.aab`) on Google Play |
| Updates | Download a newer APK by hand | Google Play |
| Permissions | `POST_NOTIFICATIONS`, `RECEIVE_BOOT_COMPLETED` (daily reminder) | same |
| Signing | `SIGNING_*` secrets (or the committed debug key) | `PLAY_UPLOAD_*` secrets (upload key; Google re-signs with the app signing key) |
| Gradle | `assembleGithubRelease` | `bundlePlayRelease` |

The app is called **Slavdoku**. The Play build's package name is `com.nightlightstudio.slavdoku`, which can never change once a bundle is uploaded. The github build keeps `com.wesely.sudoku`, so a newer GitHub APK still installs over an existing one. Because the two builds have different package names, both can be installed on the same phone, each with its own progress.

Store listing texts and graphics are in [`fastlane/metadata/android/en-US/`](../fastlane/metadata/android/en-US/). The privacy policy is [`docs/PRIVACY.md`](PRIVACY.md) and the Terms of Service are [`docs/TERMS.md`](TERMS.md).

## 1. Create the upload key (once)

Run this on your own computer and keep the file and passwords safe, for example in a password manager:

```bash
keytool -genkeypair -v -keystore play-upload.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000
```

Run it in a folder you own: in a protected folder such as `C:\Windows\System32` (where an administrator terminal starts), keytool fails with `FileNotFoundException: play-upload.jks (Access is denied)`. On Windows (PowerShell), with `keytool` from a JDK on your `PATH`:

```powershell
keytool -genkeypair -v -keystore "$env:USERPROFILE\Documents\play-upload.jks" -alias upload -keyalg RSA -keysize 4096 -validity 10000
```

To get the base64 text for the first secret below, on Windows copy it to the clipboard:

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("$env:USERPROFILE\Documents\play-upload.jks")) | Set-Clipboard
```

Add these repository secrets (GitHub > Settings > Secrets and variables > Actions):

| Secret | Value |
|---|---|
| `PLAY_UPLOAD_KEYSTORE_BASE64` | output of `base64 -w0 play-upload.jks` (macOS: `base64 -i play-upload.jks`; Windows: the PowerShell line above) |
| `PLAY_UPLOAD_STORE_PASSWORD` | keystore password |
| `PLAY_UPLOAD_KEY_ALIAS` | `upload` |
| `PLAY_UPLOAD_KEY_PASSWORD` | key password |

From the next merge to `main`, CI adds `sudoku-play-<version>.aab` and its R8 mapping file to the `sudoku-release-<version>` artifact of the run. Without these secrets the Play bundle is skipped: Google Play rejects bundles signed with a debug key.

If you lose the upload key, Google can reset it (Play Console > Test and release > App integrity), because Google holds the app signing key.

## 2. Create the app in Play Console

You need a Google Play developer account (one-time $25 fee). The app is free with no in-app purchases, so no payments profile is needed.

**Publisher name:** set the developer name to **Nightlight Studio** (Play Console > Settings > Developer account > Account details). Play shows it under the app name. For the optional developer page (Grow users > Store presence > Developer page), use `branding/play-developer/icon.png` (512×512) and `branding/play-developer/header.png` (4096×2304).

1. **Create app:** name `Slavdoku`, default language English (United States), type *Game*, *Free*.
2. **App signing:** keep *Play App Signing* on (the default). Google generates the app signing key, and your `play-upload.jks` stays the upload key.
3. **First upload:** download the `.aab` from the CI artifact. Upload it to *Testing > Internal testing > Create new release* in Play Console. The first upload has to be done by hand.

## 3. Fill in the policy pages

Play Console > *App content* (also under Policy > App content):

| Page | Answer |
|---|---|
| Privacy policy | `https://github.com/wesely1996/sudoku/blob/main/docs/PRIVACY.md` |
| Terms of Service (trader status page, optional) | `https://github.com/wesely1996/sudoku/blob/main/docs/TERMS.md` |
| Ads | No, the app has no ads |
| App access | All functionality is available without special access (no login) |
| Content rating (IARC questionnaire) | Category *Game > Puzzle*. No violence, sexuality, language, controlled substances, gambling or user interaction. Answer *no* to "digital purchases". Expected rating: Everyone / PEGI 3 |
| Target audience | 13+ is the simplest choice. Including under-13 groups puts the app under the Families policy (it would comply: no ads and no data collection, but it needs more declarations and review) |
| Data safety | **No data collected, no data shared.** Everything is stored on the device and the Play build makes no network requests. You can offer a deletion path by explaining that uninstalling or clearing storage deletes everything |
| Government apps, financial features, health, news | Not applicable |

## 4. Store listing

Play Console > Grow users > Store presence > Main store listing. Copy from `fastlane/metadata/android/en-US/`:

| Field | File | Limit |
|---|---|---|
| App name | `title.txt` | 30 |
| Short description | `short_description.txt` | 80 |
| Full description | `full_description.txt` | 4000 |
| App icon | `images/icon.png` | 512×512 PNG |
| Feature graphic | `images/featureGraphic.png` | 1024×500 |
| Phone screenshots | `images/phoneScreenshots/*.png` | 2 to 8, 9:16 |

`tools/store_graphics.py` regenerates the icon, the feature graphic (with the "by Nightlight Studio" mark) and the developer page images from the logos.

Category: *Puzzle*. Contact email: required, and shown publicly on the listing.

## 5. Testing and going live

- **New personal developer accounts:** Google requires a **closed test with at least 12 testers who stay opted in for 14 days** before you can apply for production access. Create a closed testing track, invite testers through a Google Group or email list, and keep uploading builds during the 14 days.
- **Production:** after the closed test, apply for production access (Dashboard), then promote the tested release. The first review usually takes a few days.

## 6. Automatic uploads (optional)

To have CI upload every release to the internal testing track:

1. Google Cloud console: create a service account and a JSON key for it.
2. Play Console > Users and permissions: invite the service account's email. Give it *Release apps to testing tracks* for this app.
3. Add the JSON key's contents as the repository secret `PLAY_SERVICE_ACCOUNT_JSON`.

CI then uploads the bundle and mapping file to the *internal* track after each merge to `main`. Promote to closed testing or production in Play Console.

## Versions

Play needs a higher `versionCode` for every upload. CI uses the workflow run number, which always grows. The version name is the same as the GitHub release (`MAJOR.MINOR.PATCH`). Change the release notes in `fastlane/metadata/android/en-US/changelogs/default.txt` and copy them into the Play release.

## Requirements this build already meets

- Target API level 36, as required for new apps and updates from 31 August 2026.
- Android App Bundle, minified with R8 (the mapping file comes with each bundle for readable crash reports).
- No native code, so the 16 KB page size requirement doesn't apply.
- No `REQUEST_INSTALL_PACKAGES` and no self-updating in the Play build, as Play's Device and Network Abuse policy requires.
- Only normal permissions (notifications and boot-completed for the daily reminder), so there are no permission declarations to fill in. Exact alarms aren't used.
