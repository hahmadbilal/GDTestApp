# KMP core for the GDPromo SDK — Status
**Current phase:** 2. Requirements & Analysis   **Last updated:** 2026-12-16
## Platform profile
- Approach: kmp-core, all client-side business logic in a layered KMP core (`model → domain → data → sdk`) shared by the Unity plug-in now and the ad SDK / MAX adapters later; server brain decides what shows; native full-screen containers; Unity renders buttons only ([ADR-0001, proposed](adr/0001-layered-kmp-core-thin-dependencies.md)). Confirmed by the spike in Phase 3; fallback: Kotlin + Swift cores on the same fixtures
- Deliverables now: Unity package `com.gamedistrict.promo` (Android + iOS) on a KMP core with native containers; C# core kept as default until parity
- Later (next features on this core, see [roadmap](diagrams/roadmap-engine-network.webp)): ad SDK + MAX custom-network adapters, rewarded/interstitial, GD World placements, video/playable creatives, consent, attribution (Adjust, AppsFlyer, Singular, SKAdNetwork), standalone Maven/SPM SDKs
- Unity: 2022.3.62f2 (oldest) and 6000.3.6f1 supported; 6000.6.11f1 (sample project) kept in the build matrix · IL2CPP
- Android: minSdk 25 (Android 7.1) · compileSdk latest · Kotlin, stdlib-only target
- iOS: min iOS 12.0 (Unity 2022.3 games) and 15.0 (Unity 6000.3 games), so the framework targets iOS 12.0 · Kotlin/Native XCFramework + Swift facade (ObjC-compatible)

| Phase | State | Doc | Notes |
|---|---|---|---|
| 1 Planning | ✅ Done | [01-plan.md](01-plan.md) | v0.3 approved 2026-12-16 |
| 2 Requirements & Analysis | 🟡 In progress | [02-srs.md](02-srs.md) | v0.3 draft; awaiting the edge-case additions and sign-off |
| 3 Design | ⬜ Not started | 03-design.md | Includes KMP spike + approach ADR |
| 4 TDD | ⬜ Not started | 04-test-plan.md | |
| 5 Implementation | ⬜ Not started | | |
| 6 Testing | ⬜ Not started | 06-test-report.md | |
| 7 Deployment & Maintenance | ⬜ Not started | 07-release.md | |

## Gate items
### G1 Planning
- ✅ G1.1 Goal + measurable success metrics (parity, logic placement, extension paths, size budgets; init-time baseline tracked as open question). Proof: [plan sign-off](evidence/1-planning/signoff-plan.md)
- ✅ G1.2 In/out of scope. Proof: [plan sign-off](evidence/1-planning/signoff-plan.md)
- ✅ G1.3 Stakeholders & approver named (approver Ahmad Bilal; iOS reviewer, contract owner, pilot games tracked as open questions). Proof: [plan sign-off](evidence/1-planning/signoff-plan.md)
- ✅ G1.4 Resources and timeline (milestones with sizes and dependencies; calendar dates set at design sign-off). Proof: [plan sign-off](evidence/1-planning/signoff-plan.md)
- ✅ G1.5 Top risks with mitigations and owners. Proof: [plan sign-off](evidence/1-planning/signoff-plan.md)
### G2 Requirements
- ❌ G2.1 Every FR/NFR has an ID and acceptance criteria. Draft done ([02-srs.md](02-srs.md) v0.2). Missing: SRS sign-off; edge-case additions in Q-3
- ❌ G2.2 Use cases cover all actors (UC-01–UC-11). Missing: SRS sign-off
- ✅ G2.3 Impact analysis on existing flows done (02-srs.md §6, 23 rows). Proof: [impact search](evidence/2-requirements/impact-search-20261216-114215.md)
- ✅ G2.4 Flowchart + sequence diagram(s) present (1 flowchart, 4 sequence, 2 state). Proof: [render check](evidence/2-requirements/diagrams-render.md)
- ✅ G2.5 Edge-case checklist walked. Proof: [edge-case walk](evidence/2-requirements/edge-cases-walk.md)
- ❌ G2.6 Open questions = 0 or assigned. Q-1, Q-2, Q-4 resolved; all others assigned to Ahmad Bilal. Missing: SRS sign-off (edge-case additions in Q-3 decided at sign-off)
### G3 Design
- ❌ G3.1–G3.12 Not started
### G4 TDD
- ❌ G4.1–G4.3 Not started
### G5 Implementation
- ❌ G5.1–G5.5 Not started
### G6 Testing
- ❌ G6.1–G6.4 Not started
### G7 Release
- ❌ G7.1–G7.7 Not started

## Open questions
- [x] Oldest Unity version to support — resolved 2026-12-16: 2022.3.62f2 (iOS 12.0) and 6000.3.6f1 (iOS 15.0)
- [x] Android minSdk — resolved 2026-12-16: API 25 (Android 7.1)
- [ ] SRS Q-3 edge-case additions: RTL mirroring, installed re-check before showing, skip self-promotion, top-most view controller — Ahmad Bilal, before SRS sign-off
- [ ] Android full-screen container: separate Activity (pauses Unity) or overlay View? — Ahmad Bilal, Phase 3
- [ ] SDK init-time baseline on the current C# core — Ahmad Bilal, before Phase 6
- [ ] Is EDM4U acceptable as a hard requirement for games? — Ahmad Bilal, before G3
- [x] Who owns the brain/server request-response contract? — resolved 2026-12-16: Ahmad Bilal, with the current server
- [ ] Who reviews iOS work? — Ahmad Bilal, before Phase 5 iOS
- [ ] Which game(s) pilot the native core, and which crash reporter do they use? — Ahmad Bilal, before Phase 6
- [ ] Install JDK 17/21 on the dev Mac — Ahmad Bilal, before the spike

## Decisions & overrides
- 2026-12-16 Feature started on branch `feature/kmp-core-sdk` from `main` (fd20be5). Plan drafted from `KMP-conversion-assessment.md`.
- 2026-12-16 Ahmad Bilal is the approver for plan, design and spike go/no-go. Gates are followed in order (no override). Size budgets left TBD; they must be set before the spike.
- 2026-12-16 Plan v0.2 (owner's change request): Unity renders only buttons (icon) now, in-world placements later; full-screen ads use native containers (moved into scope); all business logic in a modular layered KMP core; size budgets iOS ≤ 1.5 MB, Android ≤ 300 KB, stretch 1.0 MB / 150 KB; thin dependency set proposed in ADR-0001.
- 2026-12-16 Plan v0.3 after checking the engine and network roadmap: this feature builds the center of the client SDK (shared KMP core + native containers + Unity plug-in) and designs extension paths for the ad SDK in MAX, rewards, GD World, richer creatives, signals, consent and measurement; those are built in later features. The roadmap is a future goal, so this feature is not tied to the Feb 2027 brain launch. Roadmap month 1 = Dec 2026.
- 2026-12-16 G1 closed: plan v0.3 approved by Ahmad Bilal. Phase 2 started.
- 2026-12-16 SRS v0.1 drafted. Diagrams checked with Mermaid 11 in the built-in browser (no Node on this Mac).
- 2026-12-16 SRS v0.2 with the owner's answers: Unity 2022.3.62f2 (iOS 12.0) and 6000.3.6f1 (iOS 15.0); Android minSdk 25; promo closes when the app goes to background; cached promo shown offline and kept through fetch failures, latest answer fetched when the network returns, kill switch applied at once; 20 MB image cache; player id never lost when switching backends; remote rollback flag; `holdout` event; no separate tracking URLs (reading to confirm).
- 2026-12-16 SRS v0.3: cache maximum age 7 days; FR-83 reading confirmed (no separate tracking URLs); NFR-03 and NFR-05 budgets confirmed; Ahmad Bilal owns the request/response contract with the current server.
