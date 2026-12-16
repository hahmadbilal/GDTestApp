# ADR-0006: Build-time promoted-games list generates manifests and Info.plist

**Status:** Accepted (2026-12-16) · **Decider:** Ahmad Bilal · **Design:** [03-design.md](../03-design.md) §3.4b

## Context
FR-13 and FR-54: the installed check may query only the game's own list. Android 11+ needs `<queries>`; iOS needs `LSApplicationQueriesSchemes` (max 50). v0.1 hard-codes 4 games in Java, ObjC and the manifest.

## Decision
A `GDPromoSettings` asset (Project Settings → GDPromo) holds the list (package + iOS scheme). Editor build scripts generate the Android `<queries>` entries and the iOS `LSApplicationQueriesSchemes`. The iOS build fails with a clear message above 50 schemes. The list is passed to the core in the start options as `promoted_games`. Nothing is hard-coded in the SDK.

## Consequences
- No manual Gradle, manifest or Xcode edits (NFR-17).
- Studios edit one list per game; a missing entry means that game is reported as not installed.
