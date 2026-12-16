Proof for: G2.1, G2.2, G2.6 (SRS sign-off)
Date: 2026-12-16   Commit/build: branch feature/kmp-core-sdk, 02-srs.md v1.0 (based on v0.3 at 7e59004 plus the accepted edge-case requirements)   Produced by: Ahmad Bilal (approver), recorded in the working session
How to reproduce: read docs/features/kmp-core-sdk/02-srs.md v1.0

# Sign-off: Software Requirements Specification v1.0

- **Document:** `docs/features/kmp-core-sdk/02-srs.md`, version 1.0 (2026-12-16)
- **Approver:** Ahmad Bilal
- **Date:** 2026-12-16
- **Decision:** Approved
- **Scope approved:** 11 use cases (UC-01–UC-11) covering player, game developer, live-ops, brain, events endpoint, OS and stores, Unity engine and future hosts; 82 functional requirements and 17 non-functional requirements, each with an ID and acceptance criteria; the impact analysis (§6), diagrams (§7) and edge cases (§8).
- **Decisions made during review (all recorded in the SRS):**
  - Supported versions: Unity 2022.3.62f2 (iOS 12.0) and 6000.3.6f1 (iOS 15.0); Android minSdk 25.
  - Promo closes when the app goes to background (FR-45).
  - Cached promo shown offline and kept through fetch failures, at most 7 days old; latest answer fetched when the network returns; kill switch applied at once (FR-61, FR-62).
  - 20 MB image cache (FR-64); player id never lost when switching backends (FR-72); remote rollback flag (FR-74); `holdout` event (FR-82); no separate tracking-URL fields (FR-83).
  - Budgets NFR-03 (main thread) and NFR-05 (memory) confirmed.
  - Edge-case additions accepted as FR-36 (installed re-check), FR-37 (self-promotion skip), FR-38 (RTL mirroring), FR-39 (iOS top-most presentation).
  - Request/response contract owned by Ahmad Bilal with the current server; contract additions FR-80–FR-84 agreed in Phase 3.
- **Open questions at sign-off:** none unassigned. Q-5 (Editor behavior), Q-6 (Android container), Q-7 (init-time baseline) and Q-8 (EDM4U) are assigned to Ahmad Bilal for Phase 3 or later.

History: v0.1 draft → v0.2 (Q-1–Q-3 answers) → v0.3 (remaining Q-3, Q-4) → v1.0 approved with FR-36–FR-39.
