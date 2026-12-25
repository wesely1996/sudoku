# Publishing on Google Play

The app comes in two builds (Gradle product flavors, dimension `distribution`):

| | `github` | `play` |
|---|---|---|
| Where | APK on GitHub Releases | Bundle (`.aab`) on Google Play |
| Variants | All free | Classic and Killer free; Jigsaw and Diagonal X unlocked by a one-time purchase |
| Updates | In-app updater (Settings > Check for updates) | Google Play |
| Permissions | `INTERNET`, `REQUEST_INSTALL_PACKAGES` (updater) | `com.android.vending.BILLING`, plus `INTERNET` and `ACCESS_NETWORK_STATE` from the Play Billing library |
| Signing | `SIGNING_*` secrets (or the committed debug key) | `PLAY_UPLOAD_*` secrets (upload key; Google re-signs with the app signing key) |
| Gradle | `assembleGithubRelease` | `bundlePlayRelease` |

Both builds use the same application id, `com.wesely.sudoku`. They are signed with different keys, so a phone can't switch from one to the other without uninstalling first, and uninstalling deletes the progress.

Store listing texts and graphics are in [`fastlane/metadata/android/en-US/`](../fastlane/metadata/android/en-US/). The privacy policy is [`docs/PRIVACY.md`](PRIVACY.md).

## 1. Create the upload key (once)

Run this on your own computer and keep the file and passwords safe, for example in a password manager:

```bash
keytool -genkeypair -v -keystore play-upload.jks -alias upload -keyalg RSA -keysize 4096 -validity 10000
```

Add these repository secrets (GitHub > Settings > Secrets and variables > Actions):

| Secret | Value |
|---|---|
| `PLAY_UPLOAD_KEYSTORE_BASE64` | output of `base64 -w0 play-upload.jks` |
| `PLAY_UPLOAD_STORE_PASSWORD` | keystore password |
| `PLAY_UPLOAD_KEY_ALIAS` | `upload` |
| `PLAY_UPLOAD_KEY_PASSWORD` | key password |

From the next merge to `main`, CI adds `sudoku-play-<version>.aab` and its R8 mapping file to the `sudoku-release-<version>` artifact of the run. Without these secrets the Play bundle is skipped: Google Play rejects bundles signed with a debug key.

If you lose the upload key, Google can reset it (Play Console > Test and release > App integrity), because Google holds the app signing key.

## 2. Create the app in Play Console

You need a Google Play developer account (one-time $25 fee). To sell the unlock you also need a payments profile: Play Console > Settings > Payments profile.

1. **Create app:** name `Sudoku: Classic, Killer & more` (or your choice), default language English (United States), type *Game*, *Free*. "Free" is correct for an app with in-app purchases.
2. **App signing:** keep *Play App Signing* on (the default). Google generates the app signing key, and your `play-upload.jks` stays the upload key.
3. **First upload:** download the `.aab` from the CI artifact. Upload it to *Testing > Internal testing > Create new release* in Play Console. The first upload has to be done by hand, and the in-app product can only be created after a bundle that includes the billing library has been uploaded.

## 3. Create the in-app product

Play Console > Monetize with Play > Products > One-time products > *Create one-time product*:

- **Product ID:** `premium_variants`. It must match `PREMIUM_PRODUCT_ID` in `app/build.gradle.kts`, and it can't be changed or reused later.
- **Name:** `Premium variants`
- **Description:** `Unlocks Jigsaw 12×12 and Diagonal X.`
- **Purchase option:** buy, **non-consumable** (bought once, owned forever).
- **Price:** €1.00. Let Play convert it into the other currencies, or set them yourself.
- **Activate** the product.

The app shows the localised price from Play. It shows "€1" only until Play answers.

## 4. Fill in the policy pages

Play Console > *App content* (also under Policy > App content):

| Page | Answer |
|---|---|
| Privacy policy | `https://github.com/wesely1996/sudoku/blob/main/docs/PRIVACY.md` |
| Ads | No, the app has no ads |
| App access | All functionality is available without special access (no login) |
| Content rating (IARC questionnaire) | Category *Game > Puzzle*. No violence, sexuality, language, controlled substances, gambling or user interaction. Answer *yes* to "digital purchases". Expected rating: Everyone / PEGI 3 |
| Target audience | 13+ is the simplest choice. Including under-13 groups puts the app under the Families policy (it would comply: no ads and no data collection, but it needs more declarations and review) |
| Data safety | **No data collected, no data shared.** Everything is stored on the device, and the purchase is processed by Google Play, which is not counted as collection by the app. You can offer a deletion path by explaining that uninstalling or clearing storage deletes everything |
| Government apps, financial features, health, news | Not applicable |

## 5. Store listing

Play Console > Grow users > Store presence > Main store listing. Copy from `fastlane/metadata/android/en-US/`:

| Field | File | Limit |
|---|---|---|
| App name | `title.txt` | 30 |
| Short description | `short_description.txt` | 80 |
| Full description | `full_description.txt` | 4000 |
| App icon | `images/icon.png` | 512×512 PNG |
| Feature graphic | `images/featureGraphic.png` | 1024×500 |
| Phone screenshots | `images/phoneScreenshots/*.png` | 2 to 8, 9:16 |

`tools/store_graphics.py` regenerates the icon and feature graphic from the logo.

Category: *Puzzle*. Contact email: required, and shown publicly on the listing.

## 6. Testing and going live

- **Testing purchases:** add your Google account under Settings > License testing. License testers can buy the unlock with test cards and aren't charged. Install the app from the internal testing link: a sideloaded build can't buy, because Play only sells to the build it distributes.
- **New personal developer accounts:** Google requires a **closed test with at least 12 testers who stay opted in for 14 days** before you can apply for production access. Create a closed testing track, invite testers through a Google Group or email list, and keep uploading builds during the 14 days.
- **Production:** after the closed test, apply for production access (Dashboard), then promote the tested release. The first review usually takes a few days.

## 7. Automatic uploads (optional)

To have CI upload every release to the internal testing track:

1. Google Cloud console: create a service account and a JSON key for it.
2. Play Console > Users and permissions: invite the service account's email. Give it *Release apps to testing tracks* for this app.
3. Add the JSON key's contents as the repository secret `PLAY_SERVICE_ACCOUNT_JSON`.

CI then uploads the bundle and mapping file to the *internal* track after each merge to `main`. Promote to closed testing or production in Play Console.

## Versions

Play needs a higher `versionCode` for every upload. CI uses the workflow run number, which always grows. The version name is the same as the GitHub release (`MAJOR.MINOR.PATCH`). Change the release notes in `fastlane/metadata/android/en-US/changelogs/default.txt` and copy them into the Play release.

## Requirements this build already meets

- Target API level 36, as required for new apps and updates from 31 August 2026.
- Play Billing Library 8.
- Android App Bundle, minified with R8 (the mapping file comes with each bundle for readable crash reports).
- No native code, so the 16 KB page size requirement doesn't apply.
- No `REQUEST_INSTALL_PACKAGES` and no self-updating in the Play build, as Play's Device and Network Abuse policy requires.
- Purchases are acknowledged, so Play doesn't refund them after 3 days. Refunds remove the unlock at the next start.
