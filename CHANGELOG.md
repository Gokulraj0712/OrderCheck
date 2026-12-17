# Changelog

All notable changes to Order Check are listed here. Versions follow [Semantic Versioning](https://semver.org/).

## [Unreleased]

## [0.0.3] - 2026-12-16

### Fixed
- The bubble shows up faster. Order Check now reads the offer screen in the background, so it no longer holds up the bubble, or your taps on it, on busy screens like Uber's map.
- A text or other notification no longer makes the bubble disappear while the offer is still on screen, and ✕ works while the notification is showing. A closed offer stays closed until it has been gone for 15 seconds.
- The bubble now goes away within a couple of seconds when you switch to another app or go to the home screen. Before, it could stay up for 45 seconds.

## [0.0.2] - 2026-12-16

If you have v0.0.1, uninstall it once before installing this version. v0.0.1 was signed with a test key, so Android won't update it in place. Your settings start fresh. From now on, new versions install over the old one.

### Added
- **Export** (Settings → Export): save your offers as a spreadsheet (CSV), your settings and your profile photo in one zip file, to Downloads/OrderCheck or wherever you pick. Tap the result to share it. Last screen read is never exported. Google Drive and other cloud storage are coming later.
- **More gig apps.** Besides Uber Driver, Order Check now reads offers in Lyft Driver, DoorDash Dasher, Instacart Shopper, Hopp Driver, Skip courier, Spark Driver and Grubhub for Drivers. The bubble and History say which app an offer came from. Settings → **Apps** turns each one on or off and shows which are on your phone.
- Offers that show "1 hr 5 min" are read as 65 minutes, and an hourly rate like "$32.40/hr" is no longer taken for the payout.
- **History** (Settings → History): every offer the bubble showed, grouped by day, with the Accept / OK / Decline split, average $/km, average payout and total km for today, the last 7 or 30 days, or all. Only the numbers and the time are saved, on your phone. Clear it any time.
- **About** screen in Settings: the app version, what Order Check does, who made it, and a link to the code on GitHub. Before, the About tile opened GitHub straight away.
- **Gas price** screen in Settings: type the price, tap − / + by a cent (hold to go faster), or slide it. It shows the price in ¢/L like the pump sign, when you last changed it, and what gas costs you per km, per 10 km and per 100 km with your car.
- **Profile** screen in Settings: your name and a profile photo you can choose. The photo stays on your phone and shows on the Profile tile.
- **Last screen read** in Settings: see what Order Check read from Uber Driver, and copy it to report a problem.
- Unit tests for the offer reader, the verdict and the built-in fuel table. GitHub Actions runs them on every push.

### Changed
- Home's empty verdict card is now useful: try one of three example offers, or type just the km to see the payouts that make it OK or an Accept, or just the payout to see how far you can drive for it. Tap a line to fill in the missing number.
- New bubble: the verdict and $/km sit in a green, amber or red header you can read at a glance; below it, on a dark card, the money left after gas in big numbers, a small $/km scale and a line like "$1.30 more and it's an Accept".
- When Uber shows several matched orders, the bubble shows each one as its own card, stacked, with the best $/km tagged. Close one to see the next.
- The side menu is gone. A gear at the top right opens a new **Settings** screen: colourful tiles with icons for your profile, rules, car, auto-read, last screen read and about.
- Rules has a colour scale: drag the dot to see the verdict at any $/km. Each rule has − / + buttons (hold to go faster), and there is a button to go back to the defaults.
- Car shows how thirsty your car is, with − / +, a slider and a rough mpg. Tap the gas cost to change the gas price.
- Home shows your rules, gas price and fuel use as chips under the greeting; tap one to change it. Under the verdict, a scale shows where the offer sits, with a line like "$1.30 more and it's an Accept".
- Setup has a welcome card, an optional photo, and the new fuel use card with − / +, a slider and a rating.
- Your photo (or first letter) is next to the greeting on the home screen; tap it to open your profile. The verdict card pops when the verdict changes.
- Screens slide in and out, cards rise in when a screen opens, and Edit car has a back button.
- Settings tiles show just their name. Gas price moved out of Rules to its own screen.
- Profile and Car are now separate. **Edit car** is on the Car screen and only asks about the car.
- Softer backgrounds with a mint glow, see-through cards, and small touches of motion: tiles sink when pressed and rise in when Settings opens.
- New "Night drive" look: the verdict is a big solid green, amber or red card with an icon, on the home screen and in the bubble. Rounder cards, easier-to-read labels, a mint button for the main action, and an "Auto-read on" pill at the top (tap it to open accessibility settings).
- $/hour on the home screen is shown in whole dollars, like on the bubble.
- Numbers look the same everywhere, whatever language your phone uses.

### Fixed
- Tapping ✕ on the bubble now keeps it closed. Before, it could come straight back while Uber redrew the screen or updated the trip time.
- Offers that list pickup and drop-off distances separately, with no total, now add the two up. Before, only the longer leg was used, so $/km looked better than it was.
- The bubble no longer pops up on Uber screens that aren't offers, like earnings or trip history. A screen needs an Accept / Match button, or a payout, distance and time together on one card.
- If today's earnings show on the map behind an offer, the bubble now uses the offer's payout, not the earnings.
- Setup no longer says "No internet" when fueleconomy.gov itself is down (for example for maintenance). It now says the site isn't answering, and uses the built-in estimate.

## [0.0.1] - 2026-12-01

First public release.

### Added
- Auto-read: an accessibility service reads delivery offers in the Uber Driver app (read-only) and shows a floating verdict bubble: green **Accept**, orange **OK, barely**, red **Decline**
- Bubble shows payout, distance, time, gas cost, money left over and $/hour; swipe or tap ✕ to hide it for that offer
- Manual checker on the home screen for any offer card
- First-run registration with driver name and car; city fuel use from fueleconomy.gov, with built-in estimates for common delivery cars when offline
- Rules screen: decline below $/km, easy accept at $/km, minimum payout, gas price
- Car screen to fine-tune fuel use (L/100 km)
- Version number on the home screen, read from the build

[Unreleased]: https://github.com/Gokulraj0712/OrderCheck/compare/v0.0.3...HEAD
[0.0.3]: https://github.com/Gokulraj0712/OrderCheck/compare/v0.0.2...v0.0.3
[0.0.2]: https://github.com/Gokulraj0712/OrderCheck/compare/v0.0.1...v0.0.2
[0.0.1]: https://github.com/Gokulraj0712/OrderCheck/releases/tag/v0.0.1
