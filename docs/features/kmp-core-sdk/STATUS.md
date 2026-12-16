# KMP core for the GDPromo SDK — Status
**Current phase:** 6. Testing (emulator/simulator pass done; device pass open)   **Last updated:** 2026-12-16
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
| 2 Requirements & Analysis | ✅ Done | [02-srs.md](02-srs.md) | v1.0 approved 2026-12-16 |
| 3 Design | ✅ Done | [03-design.md](03-design.md) | v1.0 approved 2026-12-16; ADR-0001–0009 accepted; contracts 1.0.0 |
| 4 TDD | ✅ Done | [04-test-plan.md](04-test-plan.md) | v1.0; slices S1–S9; red proof for S1 |
| 5 Implementation | ✅ Done | branch `feature/kmp-core-engine` | S1–S7 done; review approved 2026-12-16; PRs into `feature/kmp-core-sdk` |
| 6 Testing | 🟡 In progress | [06-test-report.md](06-test-report.md) | Emulator + simulator pass; device items open |
| 7 Deployment & Maintenance | 🟡 Draft only | [07-release.md](07-release.md) | Changelog 0.2.0 drafted; nothing published |

## Gate items
### G1 Planning
- ✅ G1.1 Goal + measurable success metrics (parity, logic placement, extension paths, size budgets; init-time baseline tracked as open question). Proof: [plan sign-off](evidence/1-planning/signoff-plan.md)
- ✅ G1.2 In/out of scope. Proof: [plan sign-off](evidence/1-planning/signoff-plan.md)
- ✅ G1.3 Stakeholders & approver named (approver Ahmad Bilal; iOS reviewer, contract owner, pilot games tracked as open questions). Proof: [plan sign-off](evidence/1-planning/signoff-plan.md)
- ✅ G1.4 Resources and timeline (milestones with sizes and dependencies; calendar dates set at design sign-off). Proof: [plan sign-off](evidence/1-planning/signoff-plan.md)
- ✅ G1.5 Top risks with mitigations and owners. Proof: [plan sign-off](evidence/1-planning/signoff-plan.md)
### G2 Requirements
- ✅ G2.1 Every FR/NFR has an ID and acceptance criteria ([02-srs.md](02-srs.md) v1.0). Proof: [SRS sign-off](evidence/2-requirements/signoff-srs.md)
- ✅ G2.2 Use cases cover all actors (UC-01–UC-11). Proof: [SRS sign-off](evidence/2-requirements/signoff-srs.md)
- ✅ G2.3 Impact analysis on existing flows done (02-srs.md §6, 23 rows). Proof: [impact search](evidence/2-requirements/impact-search-20261216-114215.md)
- ✅ G2.4 Flowchart + sequence diagram(s) present (1 flowchart, 4 sequence, 2 state). Proof: [render check](evidence/2-requirements/diagrams-render.md)
- ✅ G2.5 Edge-case checklist walked. Proof: [edge-case walk](evidence/2-requirements/edge-cases-walk.md)
- ✅ G2.6 Open questions = 0 or assigned (Q-1–Q-4 resolved; Q-5–Q-8 assigned to Ahmad Bilal). Proof: [SRS sign-off](evidence/2-requirements/signoff-srs.md)
### G3 Design
- ✅ G3.1 Architecture approach decided: kmp-core, B1 thin profile, go with risks carried. Proof: [ADR-0002 §8](adr/0002-kmp-core-go-no-go.md), [design sign-off](evidence/3-design/signoff-design.md)
- ✅ G3.2 Layer-placement table filled ([03-design.md](03-design.md) §2). Proof: [design sign-off](evidence/3-design/signoff-design.md)
- ✅ G3.3 Public API contract in C#, Kotlin and Swift (§3, `contracts/` 1.0.0). Proof: [design sign-off](evidence/3-design/signoff-design.md), [contracts check](evidence/3-design/contracts-check-20261216-171356.md)
- ✅ G3.4 Architecture diagram (§2b). Proof: [render check](evidence/3-design/diagram-render.md)
- ✅ G3.5 Public API signatures (§3.2–§3.5). Proof: [design sign-off](evidence/3-design/signoff-design.md)
- ✅ G3.6 Data/config schema (§4–§6; contract owner agreed FR-80–FR-84). Proof: [design sign-off](evidence/3-design/signoff-design.md), [contracts check](evidence/3-design/contracts-check-20261216-171356.md)
- ✅ G3.7 Threading & lifecycle model (§7; audio on focus loss carried as risk). Proof: [design sign-off](evidence/3-design/signoff-design.md)
- ✅ G3.8 Security/privacy review (§9; signed privacy-manifest check carried as ADR-0002 risk #5). Proof: [design sign-off](evidence/3-design/signoff-design.md)
- ✅ G3.9 Lo-fi layouts for the native container (§11). Proof: [design sign-off](evidence/3-design/signoff-design.md)
- ✅ G3.10 ADR for each major decision (ADR-0001–0009 accepted). Proof: [design sign-off](evidence/3-design/signoff-design.md)
- ✅ G3.11 Every FR/NFR maps to a design element (99 of 99). Proof: [traceability](evidence/3-design/traceability-design.md)
- ✅ G3.12 Contracts check output (all valid fixtures pass, all invalid fail). Proof: [contracts check](evidence/3-design/contracts-check-20261216-171356.md)
### G4 TDD
- ✅ G4.1 Test plan traces every FR/NFR/edge case to ≥1 test at the owning layer, plus bridge contract tests (133 TCs, 99 requirements, 12 edge cases). Proof: [test traceability](evidence/4-tdd/traceability-tests.md)
- ✅ G4.2 Failing tests committed for the first slice (S1 engine, 40 tests). Proof: [red S1](evidence/4-tdd/red-s1-engine-20261216-171947.md)
- ✅ G4.3 Fakes for ports and third-party SDKs defined. Proof: [fakes](evidence/4-tdd/fakes-defined.md)
### G5 Implementation
- ✅ G5.1 All planned tests green: 472 KMP tests, 145 Unity EditMode, 38 server. Proof: [KMP](evidence/5-implementation/green-all-kmp-20261216-183049.md), [Unity](evidence/5-implementation/green-s6-unity-editmode-20261216-181333.md), [server](evidence/5-implementation/green-s7-server-20261216-174130.md), [review fixes](evidence/5-implementation/green-review-fixes-20261216-183157.md)
- ✅ G5.2 Code review approved by Ahmad Bilal on 2026-12-16; 11 findings fixed with tests ([record](evidence/5-implementation/code-review-20261216.md)). Proof: [sign-off](evidence/5-implementation/signoff-code-review.md)
- ✅ G5.3 Local pre-merge check passed on the final commit. Proof: [pre-merge](evidence/5-implementation/pre-merge-feature_kmp-core-engine-20261216-183657.md)
- ✅ G5.4 Public API dump updated (`api/`, `native/tools/api_dump.sh`). Proof: [api-dump](evidence/5-implementation/api-dump-20261216-183336.md)
- ✅ G5.5 No TODOs without ticket. Proof: [todo-scan](evidence/5-implementation/todo-scan-20261216-183303.md)
### G6 Testing
- ❌ G6.1 Results for Android and iOS builds of the Unity sample. Done: native host on the emulator ([proof](evidence/6-testing/emulator-android-host-flows-20261216-182626.md)) and the Unity iOS shell on the simulator ([proof](evidence/6-testing/simulator-ios-shell-flows-20261216-182857.md)). Missing: Unity players on devices, oldest OS versions, UAT.
- ❌ G6.2 NFR budgets met. Android size passes ([proof](evidence/6-testing/size-android-unity6000.3-20261216-182626.md)). iOS unsigned growth is +1.26 MB stripped ([proof](evidence/6-testing/size-ios-unity6000.3-20261216-183218.md)). Missing: iOS App Thinning report (signed archive), profiler, init time, memory.
- ❌ G6.3 No open blocker/critical bugs. None open after this pass; stays open until the device pass.
- ❌ G6.4 Traceability matrix complete. Missing: per-requirement results for the device-only rows.
### G7 Release
- ❌ G7.1–G7.7 Not started. Draft plan and changelog prepared ([07-release.md](07-release.md), `unity/Packages/com.gamedistrict.promo/CHANGELOG.md`); nothing published.

## Open questions
- [x] Oldest Unity version to support — resolved 2026-12-16: 2022.3.62f2 (iOS 12.0) and 6000.3.6f1 (iOS 15.0)
- [x] Android minSdk — resolved 2026-12-16: API 25 (Android 7.1)
- [x] SRS Q-3 edge-case additions — accepted 2026-12-16 as FR-36–FR-39
- [x] Android full-screen container — resolved 2026-12-16: full-screen Dialog (ADR-0003)
- [ ] SDK init-time baseline on the current C# core — Ahmad Bilal, before Phase 6
- [x] EDM4U — resolved 2026-12-16: not needed, pre-shrunk AAR (ADR-0007)
- [x] Who owns the brain/server request-response contract? — resolved 2026-12-16: Ahmad Bilal, with the current server
- [ ] Who reviews iOS work? — Ahmad Bilal, before Phase 5 iOS
- [ ] Which game(s) pilot the native core, and which crash reporter do they use? — Ahmad Bilal, before Phase 6
- [x] JDK for Gradle — decided 2026-12-16: JDK 17 via Homebrew
- [x] Spike criteria confirmed 2026-12-16 ([sign-off](../../spikes/2026-12-kmp-core/evidence/criteria-signoff.md))
- [x] Spike downloads allowed 2026-12-16 except the AppLovin MAX SDK
- [ ] Allow the AppLovin MAX SDK download to measure spike criterion 7 (Must) — Ahmad Bilal, before the spike decision

## Decisions & overrides
- 2026-12-16 Feature started on branch `feature/kmp-core-sdk` from `main` (fd20be5). Plan drafted from `KMP-conversion-assessment.md`.
- 2026-12-16 Ahmad Bilal is the approver for plan, design and spike go/no-go. Gates are followed in order (no override). Size budgets left TBD; they must be set before the spike.
- 2026-12-16 Plan v0.2 (owner's change request): Unity renders only buttons (icon) now, in-world placements later; full-screen ads use native containers (moved into scope); all business logic in a modular layered KMP core; size budgets iOS ≤ 1.5 MB, Android ≤ 300 KB, stretch 1.0 MB / 150 KB; thin dependency set proposed in ADR-0001.
- 2026-12-16 Plan v0.3 after checking the engine and network roadmap: this feature builds the center of the client SDK (shared KMP core + native containers + Unity plug-in) and designs extension paths for the ad SDK in MAX, rewards, GD World, richer creatives, signals, consent and measurement; those are built in later features. The roadmap is a future goal, so this feature is not tied to the Feb 2027 brain launch. Roadmap month 1 = Dec 2026.
- 2026-12-16 G1 closed: plan v0.3 approved by Ahmad Bilal. Phase 2 started.
- 2026-12-16 SRS v0.1 drafted. Diagrams checked with Mermaid 11 in the built-in browser (no Node on this Mac).
- 2026-12-16 SRS v0.2 with the owner's answers: Unity 2022.3.62f2 (iOS 12.0) and 6000.3.6f1 (iOS 15.0); Android minSdk 25; promo closes when the app goes to background; cached promo shown offline and kept through fetch failures, latest answer fetched when the network returns, kill switch applied at once; 20 MB image cache; player id never lost when switching backends; remote rollback flag; `holdout` event; no separate tracking URLs (reading to confirm).
- 2026-12-16 SRS v0.3: cache maximum age 7 days; FR-83 reading confirmed (no separate tracking URLs); NFR-03 and NFR-05 budgets confirmed; Ahmad Bilal owns the request/response contract with the current server.
- 2026-12-16 G2 closed: SRS v1.0 approved by Ahmad Bilal with FR-36–FR-39 added. Phase 3 started.
- 2026-12-16 Phase 3 started: design skeleton and KMP spike plan written. Spike prototype will live on `chore/spike-kmp-core` (the push hook does not allow `spike/` branches).
- 2026-12-16 Design v0.2: sections 3–11 drafted on `docs/kmp-core-design` (proposals for the owner: Dialog container (Q-6), C# backend in the Editor (Q-5), no EDM4U thanks to the pre-shrunk AAR (Q-8), ObjC++ iOS shell for Unity, 5 MB image cap, optional backend fields on events).
- 2026-12-16 Spike criteria confirmed; JDK 17 via Homebrew; downloads allowed except AppLovin MAX (criterion 7 not measured for now). Spike time box 2026-12-16 to 2026-12-30.
- 2026-12-16 Branching (owner decision): `feature/kmp-core-sdk` is the integration branch for this feature. Every branch for this feature (spike, slices, fixes) is cut from it and merges back into it by PR; `feature/kmp-core-sdk` merges into `main` once at release. This overrides the git-workflow default of short-lived branches off `main`. The spike branch `chore/spike-kmp-core` also merges into it, so its prototype is kept rather than thrown away.
- 2026-12-16 G3 closed: KMP go with B1 (ADR-0002, risks #1, #4, #5, #7 carried to Phase 6), design v1.0 and ADR-0001–0009 approved by Ahmad Bilal; contracts 1.0.0. Owner scope for the rest of the cycle: through Phase 5 plus emulator/simulator QA; device items and publishing stay open. Phase 4 started.
- 2026-12-16 G4 closed: test plan v1.0 (133 test cases), red proof for slice S1. Phase 5 started on `feature/kmp-core-engine` (stacked on `docs/kmp-core-design`).
- 2026-12-16 Owner's go for Phase 5 with risks noted; design proposals and spikes #9/#10 accepted; this run goes through Phase 5 plus emulator/simulator QA, with Phase 7 prepared but not published.
- 2026-12-16 `backend_next` can only roll back to the C# backend; a stored "kmp" is ignored (ADR-0008 amendment, design §3.3).
- 2026-12-16 The Unity bridge's `iconTapped` returns whether the tap was accepted; `SetLevel`/`SetVerbose` before `Start` are kept by both native bridges.
- 2026-12-16 Code review: 11 findings fixed in 419c3b3 with regression tests; `FileStore` writes now return false instead of throwing; `GDPromoCore.canStart` added (API dump updated).
- 2026-12-16 Android size on Unity 6000.3.6f1: +51.0 KB (minify on) / +54.6 KB (off), inside the 300 KB budget and the 150 KB stretch.
- 2026-12-16 iOS size on Unity 6000.3.6f1 (unsigned, arm64): +1.81 MB as built, +1.26 MB stripped; App Thinning still to measure on a signed archive.
- 2026-12-16 G5 closed: code review approved by Ahmad Bilal. PRs opened into `feature/kmp-core-sdk` (spike, design, engine, stacked).
