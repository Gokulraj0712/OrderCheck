# Order Check

Android app for gig delivery drivers. When a delivery offer pops up in the Uber Driver app, a read-only accessibility service reads the offer card and shows a floating bubble with $/km, gas cost, money left and $/hour, plus a verdict: **Accept**, **OK, barely** or **Decline**. A manual checker on the home screen does the same from typed numbers.

Repo: https://github.com/Gokulraj0712/OrderCheck (branch `main`).

## Rules

- **Java only, no Kotlin.** minSdk 29, compileSdk 34 (targetSdk 34), Gradle 8.7, AGP 8.5.2. Java source/target 17.
- **OfferReaderService is read-only.** It is an accessibility service for `com.ubercab.driver` that reads text and draws an overlay. It must never tap, click or accept anything. Never add gestures, `performAction`, `dispatchGesture`, `canPerformGestures`, or any auto-accept.
- **Keep `OfferParser` and `Verdict` pure Java**, with no `android.*` imports, so they can be unit-tested on the JVM. (`FuelTable` is pure Java too; keep it that way.)
- **Never commit real Uber screenshots, addresses or customer details.** Images in `docs/screenshots` are mockups with sample data. Test fixtures for the parser must use made-up offer text.
- **Never hard-code the version.** The home screen reads `versionName` from the build via `PackageManager`.
- **Build and test after every change.** Run `assembleDebug` (and the unit tests, once they exist) and fix errors before saying something is done.
- **Commits are signed** with the owner's SSH key (git config handles it; don't pass flags to bypass signing). Use clear commit messages. **Ask before pushing to `main`.** A push to `main` can publish a release.

## Building

There is **no `gradlew`** in the repo (only `gradle/wrapper/gradle-wrapper.properties`). Locally, use the cached Gradle 8.7 and JDK 21. The Android SDK is at `%LOCALAPPDATA%\Android\Sdk` and there is no `local.properties`, so set `ANDROID_HOME`.

Git Bash:

```bash
export JAVA_HOME="C:/Program Files/Java/jdk-21" ANDROID_HOME="$LOCALAPPDATA/Android/Sdk"
G=$(ls -d ~/.gradle/wrapper/dists/gradle-8.7-bin/*/gradle-8.7)
"$G/bin/gradle" assembleDebug --console=plain
```

Output: `app/build/outputs/apk/debug/app-debug.apk`. Builds cleanly; one known deprecation note (`onBackPressed` in `MainActivity`).

CI (`.github/workflows/build-apk.yml`) uses Temurin JDK 17 and `gradle-version: 8.7` via `gradle/actions/setup-gradle`, runs `gradle assembleDebug` on every push to any branch, and uploads `OrderCheck.apk` as a run artifact.

## Releasing a version

1. Raise `versionCode` by 1 in `app/build.gradle` (it only ever goes up; v0.0.1 is `versionCode 10`).
2. Set `versionName` in `app/build.gradle`.
3. Add `.github/release-notes/v<versionName>.md`.
4. Add a `CHANGELOG.md` entry (Keep a Changelog style, with the link reference at the bottom).
5. Add a row to the README's "Release history" table.
6. Push to `main` (ask first). The workflow reads `versionName`, and if release `v<versionName>` doesn't exist yet it builds a signed `assembleRelease` APK and publishes it as `OrderCheck.apk`. If it exists, nothing is published.

### Release signing

- Releases are signed with the Order Check release key, so each version installs over the last. Pushes to other branches still upload the debug APK as a run artifact.
- The key lives only in GitHub Secrets: `ORDERCHECK_KEYSTORE_BASE64` (the `.jks`, base64) and `ORDERCHECK_KEYSTORE_PASSWORD` (store and key password). Key alias `ordercheck` (override with `ORDERCHECK_KEY_ALIAS`).
- `app/build.gradle` signs the release build only when `ORDERCHECK_KEYSTORE` (a file path) is set; otherwise `assembleRelease` gives an unsigned APK. CI fails the release, rather than publishing an unsigned or debug-signed APK, if the secrets are missing.
- Never commit a keystore or its password (`*.jks` and `*.keystore` are git-ignored). Never change the key: installs signed with the old key can't update.
- v0.0.1 was signed with a throwaway CI debug key, so drivers on v0.0.1 must uninstall once before installing v0.0.2. Say so in the v0.0.2 release notes.

## How it works

Package `ca.gokul.ordercheck`, all in `app/src/main/java/ca/gokul/ordercheck/`. Plain `android.app.Activity`, no AndroidX (`android.useAndroidX=false`), no dependencies.

| File | Role |
|---|---|
| `OfferReaderService` | Accessibility service. On events from `com.ubercab.driver` (throttled to one scan per 300 ms, with a trailing scan), it walks every Uber window's node tree (falls back to the active window, then to the event's own text), collects text and content descriptions, and calls `OfferParser.parse`. If an offer is found it builds a `Verdict` from saved `Rules` and shows a `TYPE_ACCESSIBILITY_OVERLAY` bubble. Bubble hides 1.5 s after the offer disappears, or after 45 s max. Drag vertically to move (Y saved as `bubbleY`), swipe sideways or tap ✕ to dismiss for that offer (tracked by offer signature). Saves the last scanned text and result to prefs (`lastScreenText`, `lastResult`) for debugging. |
| `OfferParser` | Pure Java. Joins the lines, requires an offer word (`accept`, `match`, `delivery`, `trip`, `min`, `km`...), takes the **largest** `$` amount under $300 as payout, distance from `km` (or `mi` × 1.609), minutes from `min`. A line containing "total" wins; otherwise one value is used as is, and several values currently resolve to the **max**. |
| `Verdict` | Pure Java. `perKm = payout / km`, `gas = km × L/100 ÷ 100 × gas price`, `profit = payout − gas`, `perHour = profit / minutes × 60` (-1 if unknown). Decline if under `minPayout` or `minPerKm`; Accept at or above `goodPerKm`; otherwise OK. Also holds labels, colours and a summary string. Takes a `Rules` object. |
| `Rules` | Thresholds and car cost, in SharedPreferences `order_check`. Defaults: minPerKm 1.00, goodPerKm 1.50, litresPer100 12.5, gasPrice 1.40, minPayout 0. Has `load`/`save(Context)`, so it imports `android.content`. |
| `Profile` | Driver name, make, model, year, trim, same prefs file. |
| `MainActivity` | Home: redirects to `RegisterActivity` until the profile is complete. Manual checker (payout, km, minutes → verdict card), auto-read status card (hidden when the service is on), side menu, version text from `versionName`. |
| `RegisterActivity` | First run and "edit profile". Looks up the car on fueleconomy.gov after typing pauses (600 ms) on a background executor, offers engine versions in a spinner, converts city MPG to L/100 km. Falls back to `FuelTable` when offline. Validates year 1980..next year and fuel use 2..30 L/100 km. |
| `FuelEconomyApi` | Blocking `HttpURLConnection` client for `fueleconomy.gov/ws/rest/vehicle/` (no key). Handles its quirks (single item as object, empty as `"null"`). Session cache. EV returns -1. |
| `FuelTable` | Pure Java offline estimates for ~60 common delivery cars, hybrid-aware, with year ranges. |
| `RulesActivity` / `CarActivity` | Edit rules / fuel use; save as you type. |

Accessibility config: `res/xml/offer_reader_config.xml` limits the service to `com.ubercab.driver`, no gesture capability, `isAccessibilityTool="true"` (needed on Android 14+ to read text Uber marks as accessibility-data-sensitive).

Permissions: `SYSTEM_ALERT_WINDOW`, `INTERNET` (fuel lookup only). No analytics, no account; everything stays on the phone.

## Repo notes

- No unit tests yet (`app/src/test` doesn't exist).
- `.gitignore` excludes `*.apk`, `build/`, `local.properties`, `.idea/`.
- Docs and UI text use plain, short sentences for drivers; keep that tone in README, CHANGELOG and release notes.
