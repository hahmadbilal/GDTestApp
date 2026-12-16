# KMP core for the GDPromo SDK — Technical Design
**Version:** 0.1 · **Date:** 2026-12-16 · **Traces to:** [02-srs.md](02-srs.md) v1.0 · **Status:** Draft (skeleton; sections 3–11 filled during Phase 3) · **Reviewers:** Ahmad Bilal

## 1. Overview
All client-side logic of GDPromo moves into a layered Kotlin Multiplatform core (`model → domain → data → sdk`). Native shells on Android and iOS render the full-screen promo, open the store and check installed games; the Unity package keeps its C# API, a bridge, a main-thread dispatcher and the uGUI icon. The C# core stays as a selectable backend until parity. The approach is decided by the [KMP spike](../../spikes/2026-12-kmp-core/spike.md) (ADR-0002); if it is a no-go, the same layout is kept with a Kotlin core on Android and a Swift core on iOS.

## 2. Architecture approach & layer placement
Approach: **kmp-core**, pending spike go/no-go ([ADR-0001](adr/0001-layered-kmp-core-thin-dependencies.md) proposed, ADR-0002 to record the decision).

| Component | Owner layer | Notes / SRS |
|---|---|---|
| Public API for games | C# facade (`GDPromo`), unchanged signatures | FR-01–FR-07 |
| Native-first public API (hosts) | Kotlin `:sdk` + Swift facade | FR-90 |
| Unity bridge | C# + Kotlin (`gdpromo-unity-android`) + ObjC++ `.mm` | Primitives and JSON only |
| Main-thread dispatch to Unity | C# dispatcher | FR-07 |
| Icon view | C# uGUI, driven by core state | FR-33–FR-35 |
| Full-screen container | Kotlin/Android View or Activity (ADR-0003), Swift/UIKit | FR-38–FR-47 |
| Creative decoding | Native (`BitmapFactory`, `UIImage`) | FR-41, FR-63 |
| Networking (promo, events, images) | Kotlin `:data` with platform actuals (`HttpURLConnection`, `NSURLSession`) | FR-10–FR-16, FR-63 |
| JSON parsing | Platform parsers via actuals, mapping in common code | FR-20–FR-28 |
| Config sanitize, eligibility, selection | Kotlin `:domain` | FR-20–FR-37 |
| Session, A/B, caps, hold-out | Kotlin `:domain` | FR-47, FR-55–FR-58, FR-82 |
| Kill switch, settings application | Kotlin `:domain` | FR-48, FR-49 |
| Fallback, timeouts, retries, watchdog | Kotlin `:domain` (scheduler port) | FR-14, FR-16, FR-60 |
| Answer and image cache | Kotlin `:data` (files), rules in `:domain` | FR-61, FR-62, FR-64 |
| Events (queue, sender, de-dup) | Kotlin `:domain` + atomic file store in `:data` | FR-65–FR-69a |
| Store launch | Android shell (Kotlin), iOS shell (Swift, `SKStoreProductViewController`) | FR-50–FR-53 |
| Installed check | Android shell (`PackageManager`), iOS shell (`canOpenURL`), list from build config | FR-13, FR-36, FR-54 |
| Identity (player id) | Kotlin `:domain` + key-value actual; legacy import | FR-12, FR-70, FR-72 |
| Consent, signals, measurement | Kotlin `:domain` ports, no implementation yet | FR-93–FR-95 |
| Backend selection and rollback | C# facade + core flag | FR-73, FR-74 |
| Build-time game list, manifests, Info.plist | C# Editor scripts | FR-54 |
| Editor behavior | C# stub (ADR-0004) | FR-75 |
| Promo decisions (later ML, DSP) | Backend (brain) | Plan §1 |

## 2b. Architecture
```mermaid
flowchart LR
    subgraph Game["Unity game (host)"]
        GC[Game code] --> F[GDPromo C# facade]
        F --> D[Main-thread dispatcher]
        F --> IC[uGUI icon]
        F --> CB[C# backend, default until parity]
    end
    subgraph Android["Android"]
        UBA[Unity bridge, Kotlin] --> SDKA[":sdk"]
        SHA[Android shell: container, store, installed] --> SDKA
    end
    subgraph iOS["iOS"]
        UBI[Unity bridge, .mm] --> SW[Swift facade]
        SW --> SDKI[":sdk in GDPromoCore.xcframework"]
        SHI[iOS shell: container, store sheet, canOpenURL] --> SW
    end
    subgraph Core["KMP core (same code on both)"]
        SDKA --- DOM[":domain rules and engine"]
        SDKI --- DOM
        DOM --- DATA[":data repositories and platform actuals"]
        DOM --- MOD[":model"]
    end
    F -- "JSON + primitives" --> UBA
    F -- "JSON + primitives" --> UBI
    DATA -- "HTTPS /v1/promo, /v1/events" --> B[(Brain / current server)]
    SHA --> PS[Play Store]
    SHI --> AS[App Store]
    FH[Future hosts: MAX adapter, native app] -.-> SDKA
    FH -.-> SW
```
Trust boundaries: the network (server answers are untrusted input, sanitized in `:domain`), the bridge (payloads validated on both sides), and the OS (store and installed checks may fail).

## 3. Public API contract
Pending: operations, callbacks, error codes and event names defined once, then C#, Kotlin (+ Java) and Swift (+ ObjC) signatures and bridge JSON payloads in shared fixtures (`xpromo-contracts`). Compatibility target: additive for C#.

## 4. Data model & storage
Pending: key-value keys, file layout (answer cache, images, event store), size limits, versioning and the legacy import (FR-70–FR-72).

## 5. Remote config schema
Pending: today's answer schema with defaults and clamps (FR-22, FR-23) plus `schema_version`, server decision (`variant`, `holdout`), rollback flag (FR-74).

## 6. Backend contracts
Pending: `/v1/promo` request additions (FR-80) and `/v1/events` (`holdout` event), agreed by the contract owner and implemented in `server/fake_server.py`.

## 7. Threading & lifecycle
Pending: core serial thread and scheduler port, platform main threads for UI, Unity main thread for callbacks, lifecycle signals (foreground, background, session) per platform.

## 8. Caching, retries, timeouts
Pending detail; rules fixed by FR-14, FR-16, FR-60–FR-64, FR-69.

## 9. Security & privacy
Pending: PII inventory (player UUID only), HTTPS policy (fake server is HTTP for local tests), config tampering, privacy manifest, Data safety impact, consent port.

## 10. Observability
Pending: events (`seen`, `tapped`, `closed`, `error`, `holdout`), logs, flags (backend selection, rollback, kill switch).

## 11. UI/UX
Pending: lo-fi layouts for the native container (countdown, closable, RTL, landscape creative on portrait), reusing the existing lo-fi/hi-fi set in `docs/process/02-visualization/`.

## 12. Performance budget
| NFR | Budget | How design meets it |
|---|---|---|
| NFR-01 | iOS ≤ 1.5 MB | Thin profile, one static framework, only `:sdk` exported (spike #1) |
| NFR-02 | Android ≤ 300 KB | `kotlin-stdlib` only, R8 consumer rules (spike #2) |
| NFR-03 | ≤ 1 ms avg, ≤ 4 ms worst frame | Core on its own thread; main thread only marshals state (spike #14) |
| NFR-04 | Init ≤ C# + 10 % | Lazy start, cached answer read off main thread (spike #13) |
| NFR-05 | ≤ 2 × creative + 5 MB | Decode sampled to screen size, release on close |

## 13. Alternatives & ADRs
| ADR | Decision | Status |
|---|---|---|
| [0001](adr/0001-layered-kmp-core-thin-dependencies.md) | Layered KMP core, thin dependency set | Proposed |
| 0002 | KMP core go/no-go (spike result), thin vs library profile | To write after spike |
| 0003 | Android full-screen container: Activity vs overlay View | To write after spike #12 |
| 0004 | Unity Editor behavior: replayed core messages vs desktop core | To write |
| 0005 | Bridge protocol (typed calls + JSON callbacks) and threading | To write |
| 0006 | Build-time promotable-games list and manifest/plist generation | To write |
| 0007 | Dependency resolution for games (EDM4U or bundled local Maven repo) | To write |
| 0008 | Backend selection, remote rollback and legacy-state import | To write |

## 14. Traceability
Pending: every FR/NFR → design element, saved as `evidence/3-design/traceability-design.md`.

## 15. Rollout & migration
C# backend default; KMP backend opt-in per game; pilot; flip default; remote rollback flag (FR-73, FR-74). Detail pending.

## 16. Future / deferred
Ad SDK and MAX adapters, rewarded/interstitial, GD World, video/playable renderers, consent, attribution, batching events, desktop core for the Editor.
