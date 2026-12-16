# GDPromo contract 1.0.0

Single source of truth for what C#, Kotlin, Swift and the server agree on. Signatures and rationale live in
[03-design.md §3–§6](../docs/features/kmp-core-sdk/03-design.md); this file lists the contract items only.
Change here first, bump `VERSION` (additive → MINOR, breaking → MAJOR + ADR), add fixtures, run the validator:

    python3 .claude/skills/xpromo-contracts/scripts/validate_contracts.py contracts

## Files
| File | Covers |
|---|---|
| `schemas/config.schema.json` | `POST /v1/promo` answer a conforming server sends (FR-20–FR-28, FR-32, FR-74, FR-81, FR-82, FR-84) |
| `schemas/event.schema.json` | `POST /v1/events` body (FR-65–FR-67, FR-82) |
| `schemas/bridge-message.schema.json` | Unity ↔ native protocol v1: start options and `OnCoreMessage` envelopes (design §3.5) |
| `errors.json` | Closed list of error codes. `wire` is the `reason` sent in `error` events; `null` = logged only |
| `fixtures/valid`, `fixtures/invalid` | Must pass / must fail. Also used as conformance inputs in `commonTest` and C# tests |

## Operations (platform-neutral)
`start(appKey, serverUrl, options) → bool` · `setLevel(int)` · `setVerboseLogging(bool)` · `iconTapped() → bool` ·
`promoShown()` · `promoShowFailed(reason)` · `closeRequested(source)` · `installTapped()` · `promoDismissed()` ·
`stop()` · `state → json`. Shell-internal: `onForeground()`, `onBackground()`.

Threading: every operation on the platform main thread; listener and renderer callbacks on the main thread; Unity
receives `OnCoreMessage` on its main thread. No call throws; failures are error codes (logged) or `error` events.

## Event types
`seen` (placement `icon` or `fullscreen`), `tapped`, `closed`, `error` (+ `reason`), `holdout`. One impression
definition for both placements: `seen` is recorded when the icon becomes visible or when the native container is on
screen, never on a refresh that keeps the icon.

## Deviations from the xpromo-contracts defaults (deliberate)
- Wire names stay snake_case as the v0.1 server already uses (`schema_version`, not `schemaVersion`), and event types
  keep the v0.1 names (`seen`, `tapped`, …) so the existing server and dashboards keep working (NFR-14).
- The bridge uses typed calls plus a `type`-tagged envelope (design §3.5) instead of the generic call/result/event
  envelope: the Unity surface has no request/response pairs.
