# ADR-0008: Backend selection, remote rollback and legacy-state import

**Status:** Accepted (2026-12-16) · **Decider:** Ahmad Bilal · **Design:** [03-design.md](../03-design.md) §3.2, §4

## Context
FR-70–FR-74: choose the C# or KMP backend, roll back remotely, and never lose the player id or the assignment when switching, in either direction.

## Decision
- **Selection:** a build setting `GDPromoSettings.Backend` (default `CSharp` until the switch-over). Only one backend runs per process.
- **Rollback:** the answer's `client.legacy_backend` flag. The core sends a `backend` message, C# stores `gdpromo.backend_next` in PlayerPrefs, and the next launch uses it. The C# backend also reads the flag so it can hand back.
- **Identity:** PlayerPrefs stays the source of truth for Unity hosts. C# passes the player id and assignment in the start options; the core sends `identity` back and C# mirrors it. Native code never parses PlayerPrefs files.
- **Events:** at every start the core imports the v0.1 `events.json` when it exists, de-duplicates by `event_id`, then deletes the file.
- **Core keys:** prefixed `gdpromo.core.`, because iOS PlayerPrefs share `NSUserDefaults`.

## Consequences
- Small additive change in the C# backend (`ResponseParser`, PlayerPrefs mirror).
- Events queued by one backend are delivered when that backend runs again; none are sent twice.

## Amendment (2026-12-16, Phase 5)
`gdpromo.backend_next` only rolls back. A stored `csharp` makes a `Kmp` build run the C# backend; a stored `kmp` is ignored when the build setting is `CSharp`. Without this, a value left by an earlier Kmp build would switch a game its studio set back to `CSharp` onto KMP. Test: `BackendSelectionTests.BackendNextOverridesTheAssetOnDevice(CSharp,"kmp",CSharp)`.
