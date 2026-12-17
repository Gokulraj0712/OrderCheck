# Order Check

**Know if a delivery order is worth it before you accept.**

Order Check is an Android app for gig delivery drivers. When a delivery offer pops up, it shows a floating bubble with the pay per km, your gas cost, what's left over and your hourly rate, plus a clear call: **Accept**, **OK, barely** or **Decline**.

[![Latest release](https://img.shields.io/github/v/release/Gokulraj0712/OrderCheck?label=latest)](https://github.com/Gokulraj0712/OrderCheck/releases/latest)
![Android 10+](https://img.shields.io/badge/Android-10%2B-3DDC84)
![Java](https://img.shields.io/badge/Java-17-orange)

![Order Check bubble: Accept, OK and Decline](docs/screenshots/overlay-all.png)

<sub>Screenshots are mockups with sample data.</sub>

## Supported apps

| App | Status |
|---|---|
| Uber Driver (rides and Uber Eats deliveries) | ✅ Supported, tested on real offers |
| Lyft Driver | 🧪 New: reads offers, not yet tested on real offers |
| DoorDash Dasher | 🧪 New: reads offers, not yet tested on real offers |
| Instacart Shopper | 🧪 New: reads offers, not yet tested on real offers |
| Hopp Driver | 🧪 New: reads offers, not yet tested on real offers |
| Skip courier (SkipTheDishes) | 🧪 New: reads offers, not yet tested on real offers |
| Spark Driver | 🧪 New: reads offers, not yet tested on real offers |
| Grubhub for Drivers | 🧪 New: reads offers, not yet tested on real offers |

Amazon Flex isn't supported: it offers blocks of hours, not trips with a distance, so $/km doesn't apply.

## Features

- **Offer bubble.** When an offer appears in one of your gig apps, a card shows over it with the verdict and $/km in a coloured header, then the money left after gas, a small $/km scale and how far the offer is from the next verdict. If the app shows several offers at once, you get one card each, stacked, with the best one tagged:
  - 🟢 **Accept**: at or above your "easy yes" $/km
  - 🟠 **OK, barely**: above your minimum but not great
  - 🔴 **Decline**: below your minimum $/km or minimum payout
- **The numbers that matter.** Payout, total distance, time, gas cost, money left after gas, and $/hour.
- **History.** Every offer the bubble showed, grouped by day, with how many were Accept, OK or Decline and your average $/km for today, 7 days, 30 days or all. Only the numbers and the time are kept, on your phone.
- **Works with your gig apps.** Uber Driver (rides and Uber Eats), Lyft, DoorDash, Instacart, Hopp, Skip, Spark and Grubhub. Turn any of them off in Settings → Apps.
- **Export.** Save your offers (as a spreadsheet), settings and profile photo in one zip file, to Downloads or wherever you pick, then share it. Settings → Export. Google Drive is coming later.
- **Manual checker.** Type the payout and km from any offer card and get the same verdict.
- **Your car, your costs.** Set up your car once. City fuel use is looked up on [fueleconomy.gov](https://www.fueleconomy.gov), with built-in estimates for common delivery cars when you're offline. You can always type your own number.
- **Your rules.** Decline below $/km, easy accept at $/km and minimum payout, all saved on your phone.
- **Gas price.** Its own screen: type the price, tap − / + by a cent, or slide it, and see what gas costs you per km with your car.
- **Read-only.** Order Check never taps Accept or Decline for you. You stay in control.
- **Private.** Everything stays on your phone. No account, no tracking. The only network call is the optional fuel economy lookup during setup.

## How the verdict works

```
$/km   = payout ÷ total km
gas    = total km × (L/100 km ÷ 100) × gas price
left   = payout − gas
$/hour = left ÷ minutes × 60
```

Defaults: decline under **$1.00/km**, easy accept at **$1.50/km**, gas **$1.40/L**.

## Setup guide

### 1. Install the app
1. On your Android phone, open the [latest release](https://github.com/Gokulraj0712/OrderCheck/releases/latest) and download **OrderCheck.apk**.
2. Tap the downloaded file. If asked, allow **Install unknown apps** for your browser or Files app.
3. If Play Protect warns you, tap **More details → Install anyway**. (This appears for any app installed outside the Play Store.)

> **Updating?** From v0.0.2 on, every release is signed with the same Order Check key, so a new version installs over the old one and keeps your settings.
>
> **On v0.0.1, or on a copy you built yourself?** Uninstall it first, once. Those builds were signed with a different key, so Android won't install a release over them.

### 2. Set up your profile
Open Order Check and enter your name and car (make, model, year). Pick your engine if it's listed. Fuel use fills in automatically; change it if you know your real number.

### 3. Turn on auto-read
1. On the home screen, tap **Turn on auto-read**.
2. Find **Order Check offer reader** and switch it on.
3. **Greyed out with "Restricted setting"?** Go to **Settings → Apps → Order Check → ⋮ (top right) → Allow restricted settings**, then try again. Android 13+ does this for every app installed outside the Play Store.

### 4. Drive
Go online in your gig app. When an offer pops up, the bubble appears near the top. Swipe a card away or tap its ✕ to close that offer; it stays closed while the offer is on screen. With several offers, tap a card to see all its numbers.

### 5. Adjust your rules
Tap the gear (⚙) at the top right → **Rules** to change your $/km limits and minimum payout. Drag the dot on the scale to see what any $/km would get. Tap the gear → **Gas price** when the price changes at your station.

## Troubleshooting

| Problem | Fix |
|---|---|
| No bubble appears | Check auto-read is on (step 3). Some phones turn accessibility services off after an update; switch it on again. |
| Bubble shows wrong numbers, or no bubble on an offer | The app may have changed its offer card wording, or it may be new to Order Check. Tap the gear (⚙) → **Last screen read** to see what Order Check read. Tap **Copy**, remove any names and addresses, and paste it into a [new issue](https://github.com/Gokulraj0712/OrderCheck/issues). |
| "App not installed" | Uninstall any older Order Check first, then install again. |

## Build from source

Requirements: Android Studio (recent), JDK 17 or 21, Android SDK 34.

```bash
git clone https://github.com/Gokulraj0712/OrderCheck.git
```

1. In Android Studio: **File → Open** and pick the `OrderCheck` folder (the one with `settings.gradle`).
2. If asked, set **Gradle JDK** to JDK 17 or 21 (Settings → Build, Execution, Deployment → Build Tools → Gradle).
3. **Build → Build App Bundle(s) / APK(s) → Build APK(s)**.

From the command line: `./gradlew assembleDebug` (or `gradlew.bat assembleDebug` on Windows). No separate Gradle install needed.

GitHub Actions also runs the unit tests and builds the APK on every push. To run the tests yourself: `./gradlew testDebugUnitTest`, or right-click `app/src/test` in Android Studio → **Run 'Tests'**.

**Publishing a new version:** raise `versionCode` and `versionName` in `app/build.gradle`, add `.github/release-notes/v<versionName>.md` and a CHANGELOG entry, then push to `main`. The workflow builds a signed release APK and publishes release `v<versionName>` with `OrderCheck.apk` attached.

**Release signing:** the release key is kept in the repo's GitHub Secrets, never in the repo: `ORDERCHECK_KEYSTORE_BASE64` (the `.jks` file, base64-encoded) and `ORDERCHECK_KEYSTORE_PASSWORD`. The key alias is `ordercheck`. Keep a backup of the keystore and its password: if it's lost, future versions can't update existing installs. To sign a release locally, set `ORDERCHECK_KEYSTORE` (path to the `.jks`) and `ORDERCHECK_KEYSTORE_PASSWORD`, then run `assembleRelease`.

### Project layout

| File | What it does |
|---|---|
| `OfferParser.java` | Finds payout, km and minutes in the offer card text |
| `Verdict.java` | Works out $/km, gas, profit and the Accept / OK / Decline call |
| `Export.java`, `ExportActivity.java` | The export zip and the Export screen |
| `GigApps.java`, `AppsActivity.java` | The gig apps Order Check reads, and the Apps screen |
| `History.java`, `HistoryActivity.java` | Saved offers and the History screen |
| `OfferReaderService.java`, `BubbleScale.java` | Accessibility service: reads the offers and draws the bubble |
| `MainActivity.java` | Home screen and manual checker; the gear opens Settings |
| `SettingsActivity.java` | Settings: tiles for profile, car, gas price, rules, auto-read, last screen read, about |
| `AboutActivity.java` | About: version, what the app does, who made it, GitHub link |
| `ProfileActivity.java`, `ProfilePhoto.java` | Profile screen: your name and photo (kept on the phone) |
| `RegisterActivity.java` | First-run profile and car setup |
| `FuelEconomyApi.java` / `FuelTable.java` | Fuel use from fueleconomy.gov, with offline estimates |
| `RulesActivity.java` / `CarActivity.java` | Rules and car settings |
| `GasPriceActivity.java`, `GasPrice.java` | Gas price screen and its maths |
| `NumberStepper.java`, `Motion.java` | The shared − / + number control, and the shared animations |
| `RuleScaleView.java`, `RulesScale.java`, `FuelUse.java` | The $/km scale on Rules and Home, and the maths for Rules and Car |
| `OfferTargets.java` | The payouts and distances shown on Home before the verdict |
| `OfferHint.java` | The "$x more and it's an Accept" line under the home verdict |
| `LastReadActivity.java` | "Last screen read": what the offer reader saw last |
| `Rules.java` / `Prefs.java` / `Fmt.java` | Your rules, how they're saved on the phone, number formatting |

## Release history

See [Releases](https://github.com/Gokulraj0712/OrderCheck/releases) and [CHANGELOG.md](CHANGELOG.md).

| Version | Date | Notes |
|---|---|---|
| [v0.0.3](https://github.com/Gokulraj0712/OrderCheck/releases/tag/v0.0.3) | 2026-12-16 | Faster bubble. Stays up and closes properly when a notification comes in, and goes away when you leave the app. |
| [v0.0.2](https://github.com/Gokulraj0712/OrderCheck/releases/tag/v0.0.2) | 2026-12-16 | Lyft, DoorDash, Instacart, Hopp, Skip, Spark and Grubhub. History, Export, Settings, new bubble with stacked offers. Uninstall v0.0.1 first. |
| [v0.0.1](https://github.com/Gokulraj0712/OrderCheck/releases/tag/v0.0.1) | 2026-12-01 | First public release. Uber Driver support. |

## Disclaimer

Order Check is an independent personal project. It is not affiliated with, endorsed by or connected to Uber, Lyft, DoorDash, Instacart, Hopp, SkipTheDishes, Walmart, Grubhub or any other delivery platform. Using third-party tools with a driver app may be against that platform's terms; use it at your own risk. Fuel and profit figures are estimates.
