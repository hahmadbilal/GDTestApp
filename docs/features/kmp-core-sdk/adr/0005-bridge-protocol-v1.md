# ADR-0005: Bridge protocol v1, typed calls and one message channel

**Status:** Accepted (2026-12-16) · **Decider:** Ahmad Bilal · **Design:** [03-design.md](../03-design.md) §3.5 · **Contract:** [contracts/](../../../../contracts/api.md) 1.0.0

## Context
The bridge must carry only primitives and JSON (rules), stay stable across SDK versions, and deliver callbacks on the Unity main thread (FR-07).

## Decision
- C# → native: typed static calls (`start`, `setLevel`, `setVerbose`, `iconTapped`, `stop`, `version`, `stateJson`). The only JSON is the start `options`.
- Native → C#: one `UnitySendMessage("GDPromo", "OnCoreMessage", json)` with a `type`-tagged envelope (`state`, `opened`, `closed`, `identity`, `backend`), `v: 1`.
- Both sides ignore unknown keys and types. A different major `v` makes C# use the C# backend for the session (`BRIDGE_VERSION_MISMATCH`).
- On Android, Unity calls are posted to the Android main thread where the core lives. On iOS, Unity's thread is the main thread.
- The core's own listener interface has one method, `onMessage(json)`, so new message types never change a public interface (Kotlin, Java or ObjC protocol).

## Consequences
- The spike's `OnCoreState` and flat state are replaced.
- Fixtures in `contracts/fixtures/*/bridge-*.json` are used by Kotlin and C# tests.
