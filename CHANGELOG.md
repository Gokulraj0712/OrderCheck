# Changelog

All notable changes to Order Check are listed here. Versions follow [Semantic Versioning](https://semver.org/).

## [Unreleased]

### Fixed
- Offers that list pickup and drop-off distances separately, with no total, now add the two up. Before, only the longer leg was used, so $/km looked better than it was.
- The bubble no longer pops up on Uber screens that aren't offers, like earnings or trip history. A screen needs an Accept / Match button, or a payout, distance and time together on one card.
- If today's earnings show on the map behind an offer, the bubble now uses the offer's payout, not the earnings.

### Changed
- $/hour on the home screen is shown in whole dollars, like on the bubble.
- Numbers look the same everywhere, whatever language your phone uses.

### Added
- **Last screen read** in the side menu: see what Order Check read from Uber Driver, and copy it to report a problem.
- Unit tests for the offer reader, the verdict and the built-in fuel table. GitHub Actions runs them on every push.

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

[Unreleased]: https://github.com/Gokulraj0712/OrderCheck/compare/v0.0.1...HEAD
[0.0.1]: https://github.com/Gokulraj0712/OrderCheck/releases/tag/v0.0.1
