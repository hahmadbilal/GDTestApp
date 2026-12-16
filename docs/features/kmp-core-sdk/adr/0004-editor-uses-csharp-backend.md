# ADR-0004: The Unity Editor runs the C# backend

**Status:** Accepted (2026-12-16) · **Decider:** Ahmad Bilal · **Design:** [03-design.md](../03-design.md) §3.2

## Context
FR-75 needs Play mode to work with no native layer: icon, placeholder full-screen, callbacks, no exceptions. SRS Q-5 offered a replay stub or a desktop build of the core.

## Options
1. **Run the existing C# backend in the Editor** until the switch-over, then a replay stub.
2. Replay recorded bridge messages from day one.
3. Kotlin/Native desktop builds (macOS + Windows) loaded by the Editor.

## Decision
Option 1. The C# backend already draws the icon and a uGUI full-screen and talks to the real server, at no extra cost. When the C# backend is removed, a stub that replays `contracts/fixtures/valid/bridge-*.json` replaces it. Option 3 was rejected: two more native targets and Windows tooling for an Editor-only use.

## Consequences
- With `Backend = Kmp`, the Editor logs once that the KMP backend runs on device only.
- Editor behavior is the C# backend's, so device tests are the only proof of KMP behavior (Phase 6).
