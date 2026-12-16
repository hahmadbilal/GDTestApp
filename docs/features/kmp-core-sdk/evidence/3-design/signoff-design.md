Proof for: G3.1–G3.10 (design sign-off and decision records)
Date: 2026-12-16   Commit/build: branch docs/kmp-core-design at 5ed5e3d, 03-design.md v1.0 (= v0.2 content at 8d9c9df plus the accepted proposals, ADR links and traceability)   Produced by: Ahmad Bilal (approver), recorded in the working session
How to reproduce: read docs/features/kmp-core-sdk/03-design.md v1.0 and adr/0001–0009

# Sign-off: Technical Design v1.0

- **Document:** `docs/features/kmp-core-sdk/03-design.md`, version 1.0 (2026-12-16), with ADR-0001 to ADR-0009 and `contracts/` 1.0.0
- **Approver:** Ahmad Bilal (also contract owner for `/v1/promo` and `/v1/events`, SRS Q-4)
- **Date:** 2026-12-16
- **Decision:** Approved
- **How it was given:** answers in the working session on 2026-12-16 to four questions:
  1. KMP go/no-go → "Go now, risks noted" (recorded in ADR-0002 §8).
  2. Design v0.2 proposals (Dialog container on Android, C# backend in the Unity Editor, no EDM4U, Objective-C++ iOS shell for Unity, 5 MB image cap, optional `sdk_version`/`platform`/`backend` on events, FR-80 request fields sent without consent) → "Accept all".
  3. Spike #9 Swift facade review and #10 crash deviation → "Accept both".
  4. Scope of the remaining cycle → "Through Phase 5 + emulator QA" (Phase 6 device items and Phase 7 publishing stay open).
- **Scope approved:** architecture approach and layer placement (§2), architecture diagram (§2b), public API contract and signatures for C#, Kotlin, Swift/ObjC and the bridge (§3), storage (§4), config schema (§5), backend contract additions FR-80–FR-84 (§6), threading and lifecycle (§7), caching/retries/timeouts (§8), security and privacy review (§9), observability (§10), lo-fi layouts (§11), ADR-0001–ADR-0009.
- **Risks accepted with the design (closed in Phase 6 when the inputs exist):** ADR-0002 #1 App Thinning size, #4 iOS 12–26 loading, #5 signed archive + privacy manifest + Unity 2022.3 iOS run, #7 MAX conflicts; ADR-0003 audio on focus loss (spike #12).
