# Order Check

Android app for gig delivery drivers. When a delivery offer pops up in the Uber Driver app, a read-only accessibility service reads the offer card (also Lyft, DoorDash, Instacart, Hopp, Skip, Spark and Grubhub; see `GigApps`) and shows a floating bubble with $/km, gas cost, money left and $/hour, plus a verdict: **Accept**, **OK, barely** or **Decline**. A manual checker on the home screen does the same from typed numbers.

Repo: https://github.com/Gokulraj0712/OrderCheck (branch `main`).

## Rules

- **Java only, no Kotlin.** minSdk 29, compileSdk 34 (targetSdk 34), Gradle 8.7, AGP 8.5.2. Java source/target 17.
- **OfferReaderService is read-only.** It is an accessibility service for the gig driver apps in `GigApps` (Uber Driver `com.ubercab.driver` and the others) that reads text and draws an overlay. It must never tap, click or accept anything. Never add gestures, `performAction`, `dispatchGesture`, `canPerformGestures`, or any auto-accept.
- **Keep `OfferParser` and `Verdict` pure Java**, with no `android.*` imports, so they can be unit-tested on the JVM. The same goes for what they use (`Rules`, `Fmt`) and for `FuelTable`. Android storage goes in `Prefs`.
- **Look ("Night drive", like FuelRange):** dark background with soft glows (`bg_screen`, the window background), see-through glass cards (`bg_input`), round glass buttons for the gear and back (`bg_circle_glass`), 24-unit line icons (`ic_*`, stroked, tinted in code), input cards with 14dp corners, labels in sentence case (no ALL CAPS), one mint primary button per screen (`bg_button_primary`), others outlined. The verdict is a solid colour with dark text (`verdict_*` in `colors.xml`); the same colours are in `Verdict.color()/onColor()/innerColor()` for the bubble, so change both together.
- **Format numbers with `Fmt`**, never `String.format` with a locale at the call site. Input boxes only accept `.` or `,`, so everything uses one format (`Locale.ROOT`).
- **Never commit real Uber screenshots, addresses or customer details.** Images in `docs/screenshots` are mockups with sample data. Test fixtures for the parser must use made-up offer text.
- **Never hard-code the version.** The home screen reads `versionName` from the build via `PackageManager`.
- **Build and test after every change.** Run `testDebugUnitTest` and `assembleDebug` and fix errors before saying something is done.
- **Commits are signed** with the owner's SSH key (git config handles it; don't pass flags to bypass signing). Use clear commit messages. **Ask before pushing to `main`.** A push to `main` can publish a release.

## Building

Use the Gradle wrapper (`gradlew`, Gradle 8.7) with JDK 21. The Android SDK is at `%LOCALAPPDATA%\Android\Sdk` and there is no `local.properties`, so set `ANDROID_HOME`.

Git Bash:

```bash
export JAVA_HOME="C:/Program Files/Java/jdk-21" ANDROID_HOME="$LOCALAPPDATA/Android/Sdk"
./gradlew testDebugUnitTest assembleDebug --console=plain
```

Output: `app/build/outputs/apk/debug/app-debug.apk`. Test report: `app/build/reports/tests/testDebugUnitTest/index.html`. Builds with no compiler warnings; keep it that way. `lintDebug` has only style warnings (hard-coded strings etc.) and no errors.

`gradlew` must stay executable in git (`git add --chmod=+x gradlew`) and keep LF line endings (`.gitattributes`).

CI (`.github/workflows/build-apk.yml`) uses Temurin JDK 17 and `gradle/actions/setup-gradle` (which also validates the wrapper jar), runs `./gradlew testDebugUnitTest` then `./gradlew assembleDebug` on every push to any branch (the HTML test report is uploaded as `test-report` if tests fail), and uploads `OrderCheck.apk` as a run artifact.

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
| `GigApps` | Pure Java: the gig driver apps read (package, name, short name): Uber Driver `com.ubercab.driver`, Lyft Driver `com.lyft.android.driver`, DoorDash Dasher `com.doordash.driverapp`, Instacart Shopper `com.instacart.shopper`, Hopp Driver `ee.hopp.driver`, Skip courier `com.delco.courier`, Spark Driver `com.walmart.sparkdriver`, Grubhub for Drivers `com.grubhub.driver`. Adding an app means adding it here, to `packageNames` in `offer_reader_config.xml` and to `<queries>` in the manifest. |
| `OfferReaderService` | Accessibility service. On events from a watched app (one in `GigApps` the driver hasn't turned off on the Apps screen, `appsOff` pref), it reads the screen on a background `HandlerThread` (`offer-reader`), never the main thread, which only draws the bubble and handles taps: a read starts at once, at most every 120 ms, with one more queued after a burst (`notificationTimeout` 100 ms). While the bubble is up it also reads once a second (`recheck`), since events only come from the gig apps. A read walks the node tree of every window from that app (falls back to the active window, only if `refresh()` works and it's visible to the user, since Android can keep a backgrounded app as the active window; then to the text of an event under 2 s old), collects text and content descriptions, and calls `OfferParser.parseAll`. For the offers found it builds `Verdict`s from saved `Rules` and shows a `TYPE_ACCESSIBILITY_OVERLAY` bubble: a stack of dark glass cards, one per offer (up to 3, then a "+N more" pill). Each card has a header filled with the verdict colour (icon, verdict, the app's short name, $/km, ✕, dark text), then on dark glass the money left (big), the numbers, a `BubbleScale` and the `OfferHint` line. With several offers the cards are compact (tap one to open it) and the best $/km is tagged "Best". Redraws only when the offers change. Hides 1.5 s after the offers disappear or another app comes to the front; when the gig app can't be read but no other app is in front (a heads-up notification or chat bubble covers it), it stays up to 8 s. The hide timer counts from the last offer read, so steady reads don't push it back. Hides after 45 s max (those offers then count as closed). Drag a card vertically to move the stack (Y saved as `bubbleY`); swipe a card sideways or tap its ✕ to close that offer. Closed offers are tracked by `Offer.key()` (payout and km, not minutes, which Uber updates) and forgotten only after 15 s with no offer read, so empty reads while Uber redraws or a notification is up do not bring a closed card back. Each offer seen for the first time (in-memory `recorded` set) goes into History with the verdict it got (`History.add`, saved with `Prefs.saveHistory`). Saves the last scanned text, result and time to prefs (`lastScreenText`, `lastResult`, `lastReadAt`) for the Last screen read screen. |
| `OfferParser` | Pure Java. Lines are first `normalize`d ("1 hr 5 min" → "65 min"). `$` amounts followed by `/` ("$32.40/hr") are hourly rates, never the payout; peak pay counts as extra like tips. `parseAll` cuts the text into cards (a new card starts at a `$` amount once the current one has its payout and distance, or has a `$` amount but no distance or time yet; tip / bonus lines never start one); if two or more different cards each have their own payout, distance, and a time or Accept button (DoorDash shows "Deliver by", not minutes), it returns them all, otherwise the whole screen goes through `parse`. In `parse`, a screen is an offer when it has an `Accept` / `Match` button, or a `$` amount, a distance and a time within `CARD_LINES` (6) lines of each other; a `$` amount and a distance alone (earnings, trip history) is not. Payout is the **largest** `$` amount under $300 near the distance (and the time, without a button), so a bigger earnings figure elsewhere on screen is ignored; with a button and nothing nearby, the largest anywhere. Not `+$` bonuses. Distance from `km` (or `mi` × 1.609), minutes from `min`. Picking the total from several values: a line containing "total" wins; one value is used as is; if the biggest equals the sum of the rest it's the total; two or more values labelled pickup / drop-off (on their line or the line before) are added up; otherwise the **max** (Uber's newer layout shows a bare "6.3 km"). |
| `Verdict` | Pure Java. `perKm = payout / km`, `gas = km × L/100 ÷ 100 × gas price`, `profit = payout − gas`, `perHour = profit / minutes × 60` (-1 if unknown). Decline if under `minPayout` or `minPerKm`; Accept at or above `goodPerKm`; otherwise OK. Also holds labels, colours and a summary string. Takes a `Rules` object. |
| `Rules` | Pure Java. Thresholds and car cost, with `DEFAULT_*` constants: minPerKm 1.00, goodPerKm 1.50, litresPer100 12.5, gasPrice 1.40, minPayout 0. |
| `Prefs` | The only storage class: SharedPreferences file `order_check`, its key names, `loadRules` / `saveRules`. Don't rename keys (existing installs lose that setting). |
| `Fmt` | Pure Java. Every shown number: `money` "$8.45", `perKm`, `km` "9.8 km", `minutes` "27 min" / "—", `perHour` whole dollars "$28" / "—", `number` for input boxes. |
| `Profile` | Driver name, make, model, year, trim, same prefs file. |
| `MainActivity` | Home: redirects to `RegisterActivity` until the profile is complete. The greeting shows the profile photo (or first letter; tap for Profile). Under it, chips in two rows (Decline / Accept $/km, gas price, fuel use, min payout if set) open the screen that changes each. The verdict card pops when the verdict changes; under it a card shows the offer on a read-only `RuleScaleView` and an `OfferHint` line ("$1.30 more and it's an Accept"); tap it for Rules. Manual checker (payout, km, minutes → verdict card). Before there is a verdict, the `verdictEmpty` card (`showEmpty`) shows three example offers worked out from the rules (tap one to fill the boxes), or with only km typed the payouts for Decline / OK / Accept, or with only a payout the km for each (`OfferTargets`); tapping a line fills in the missing number. auto-read status card (hidden when the service is on), a round glass gear (top right) that opens `SettingsActivity`, an "Auto-read on" pill (opens accessibility settings), version text from `versionName`. No side menu. |
| `SettingsActivity` | Settings, the FuelRange pattern: a grid of tiles, two per row, built in code. Each tile has its own colour (`tile_*` in `colors.xml`), an icon in a rounded square, a faint large copy of the icon, and its name only (no status line). Profile (shows the photo if there is one), Car, Gas price, Rules, History, Apps, Export, Auto-read, Last screen read, About. Tiles sink when pressed and rise in on open. |
| `AboutActivity` | About: app icon and name, "Version x (build n)" from `PackageManager`, a short summary, "Developed by Gokulraj V", and a GitHub card that opens the repo in the browser. |
| `ProfileActivity` | Profile, from Settings: name and an optional photo (round, with a camera badge). The car is not edited here. |
| `ProfilePhoto` | Picks a photo (system photo picker on Android 13+, file picker before), crops it to a centred square of at most 512 px, saves it as `profile_photo.jpg` in the app's own files. No storage permission. |
| `RegisterActivity` | First run (welcome card, "You": name and optional photo, "Your car", "Fuel use") and "Edit car" from the Car screen (`EXTRA_EDIT`: car and fuel use only, the name is kept). Fuel use has - / + (`NumberStepper.holdToRepeat`), a slider and a `FuelUse` rating; using them counts as the driver's own number, so a later lookup won't overwrite it. Looks up the car on fueleconomy.gov after typing pauses (600 ms) on a background executor, offers engine versions in a spinner, converts city MPG to L/100 km. Falls back to `FuelTable` when offline. Validates year 1980..next year and fuel use 2..30 L/100 km. |
| `FuelEconomyApi` | Blocking `HttpURLConnection` client for `fueleconomy.gov/ws/rest/vehicle/` (no key). Handles its quirks (single item as object, empty as `"null"`). Session cache. EV returns -1. |
| `FuelTable` | Pure Java offline estimates for ~60 common delivery cars, hybrid-aware, with year ranges. |
| `RulesActivity` | Rules: a `RuleScaleView` (red / amber / green $/km bands, drag the dot to see the verdict at any rate), then Decline under / Accept from / Minimum payout as `NumberStepper`s, a warning when Accept from ≤ Decline under, and "Back to the defaults". Reloads the saved rules before saving so it never writes back a stale gas price or fuel use. |
| `CarActivity` | Car: the car card, fuel use as a `NumberStepper` with a slider (3–20) and a rating (`FuelUse`), the gas cost card (opens Gas price), Edit car. |
| `NumberStepper` | The shared number control: an EditText with - / + (hold to repeat, haptic tick). Buttons and `pick()` (sliders) save at once; typing previews and saves on Done / Enter / focus loss / `commit()` in `onPause`, and a bad number goes back to the saved one. |
| `Motion` | Shared motion: `riseIn` (cards rise in on open), `pulse` (a number changed), `pop` (the verdict changed), `press`. Screen transitions are `res/anim/screen_*` via the theme's `windowAnimationStyle`. |
| `RuleScaleView` | The custom view on Rules (drawn in code); its maths is in `RulesScale`. |
| `BubbleScale` | The slim read-only $/km scale on each bubble card, using `RulesScale`. |
| `OfferTargets` | Pure Java: for a trip, the lowest OK and Accept payouts (up to the cent); for a payout, the longest Accept and OK trips (down to 0.1 km); minimum payout counted. |
| `OfferHint` | Pure Java: the line under the home verdict, how far an offer is from the next verdict (rounded up to the cent). |
| `RulesScale` / `FuelUse` | Pure Java: the Rules scale (end, positions, the verdict at a $/km ignoring the minimum payout); fuel-use limits, slider, rating and mpg. |
| `GasPriceActivity` | Gas price: big typed price ($/L, three decimals, with ¢/L) as a `NumberStepper` (1 cent steps), a slider ($0.50–$3.00), and the gas cost per km / 10 km / 100 km with the driver's car. Stores when it was changed (`gasPriceAt`) for the "Updated …" pill. |
| `GasPrice` | Pure Java maths for that screen: valid range, parse, slider mapping, cent steps. |
| `History` | Pure Java: the offers the bubble showed, newest first, as `Entry` (time, payout, km, minutes, verdict, $/km, gas, left, $/hour, app package; numbers only, never names, addresses or screen text). One line per entry in the `offerHistory` pref. `add` skips the same offer (payout and km) within 10 min and keeps at most 500; `since`, `summarize`. |
| `AppsActivity` | Apps, from Settings: each app in `GigApps` with a switch (on by default; off ones saved in `appsOff`) and whether it's on this phone (needs the manifest's `<queries>`). Installed apps show their own icon from `PackageManager.getApplicationIcon` (Order Check ships no third-party logos); others a coloured first letter. |
| `Export` | Pure Java: builds the export zip: `offers.csv` (History), `settings.json` (rules, car, gas price, apps; a small JSON writer), `profile_photo.jpg` if picked, and `README.txt`. Never the last screen read. `fileName` is `OrderCheck-yyyy-MM-dd.zip`. |
| `ExportActivity` | Export, from Settings: switches for offers, settings and photo; **Save to Downloads** (MediaStore, `Downloads/OrderCheck`, no storage permission) or **Choose where to save** (`ACTION_CREATE_DOCUMENT`); tap the result to share the file. Google Drive and other cloud storage are listed as "Soon". Stores `lastExportAt` / `lastExportWhere`. |
| `HistoryActivity` | History, from Settings: Today / 7 days / 30 days / All, a summary card (count, Accept / OK / Decline bar, avg $/km, avg payout, total km), then the offers grouped by day in glass cards, and Clear history (asks first). |
| `LastReadActivity` | "Last screen read": what the service last read and made of it, when, with Copy and Clear. Tells drivers to remove names and addresses before sharing. |

Accessibility config: `res/xml/offer_reader_config.xml` limits the service to the packages in `GigApps`, no gesture capability, `isAccessibilityTool="true"` (needed on Android 14+ to read text Uber marks as accessibility-data-sensitive).

Permissions: `SYSTEM_ALERT_WINDOW`, `INTERNET` (fuel lookup only). No analytics, no account; everything stays on the phone.

## Repo notes

- Unit tests (JUnit 4, JVM) are in `app/src/test/java/ca/gokul/ordercheck/`: `OfferParserTest`, `VerdictTest`, `FuelTableTest`, `FmtTest`, `GasPriceTest`, `RulesScaleTest`, `FuelUseTest`, `OfferHintTest`, `HistoryTest`, `OfferTargetsTest`, `GigAppsTest`, `ExportTest`. When the parser misreads a card, add a test with made-up text in the same shape first, then fix the parser.
- `.gitignore` excludes `*.apk`, `build/`, `local.properties`, `.idea/`.
- Docs and UI text use plain, short sentences for drivers; keep that tone in README, CHANGELOG and release notes.
