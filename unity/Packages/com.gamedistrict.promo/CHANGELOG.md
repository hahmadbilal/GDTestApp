# Changelog

All notable changes to the GDPromo Unity package. Versions follow semantic versioning; the Unity package,
the Android core and the iOS core share one version.

## [0.2.0] - Unreleased

### Added
- Shared Kotlin Multiplatform core for Android and iOS, selected per build with the `GDPromoSettings` asset
  (Assets > Create > GDPromo > Settings, in a `Resources` folder). `Backend` stays `CSharp` by default, so
  existing games keep the C# backend until they switch.
- Native full-screen promo on device: a full-screen dialog on Android and an over-full-screen view controller
  on iOS, with countdown, Close and Install. Unity keeps drawing only the icon.
- In-app App Store sheet on iOS, Play app (or Play web page) on Android.
- Promoted-games list in `GDPromoSettings`. The build generates the Android `<queries>` entries and the iOS
  `LSApplicationQueriesSchemes`; an iOS build with more than 50 schemes fails with a clear message.
- Durable event queue with retry and de-duplication; events queued by 0.1.0 are imported once on first launch.
- Disk image cache (20 MB, least recently used first).
- Remote rollback: when the server answers `client.legacy_backend: true`, the next launch uses the C# backend.

### Changed
- When the app goes to the background with the full-screen promo open, the promo now closes and
  `OnPromoClosed` is raised once (it used to stay open).
- On iOS the 50-scheme limit now fails the build instead of logging a warning.

### Unchanged
- The game-facing API: `GDPromo.Init`, `SetLevel`, `Level`, `IsPromoOpen`, `VerboseLogging`,
  `OnPromoOpened`, `OnPromoClosed`. Game code written for 0.1.0 compiles without changes.
- The Unity Editor always runs the C# backend; the native core runs on device only.

### Migration
- No code changes. To try the native core, create the `GDPromoSettings` asset, set `Backend` to `Kmp`, and list
  the promoted games. Remove any manual `LSApplicationQueriesSchemes` or `<queries>` edits made for 0.1.0.
- Minimum versions: Unity 2022.3.62f2 (iOS 12.0) or 6000.3.6f1 (iOS 15.0); Android 7.1 (API 25).
