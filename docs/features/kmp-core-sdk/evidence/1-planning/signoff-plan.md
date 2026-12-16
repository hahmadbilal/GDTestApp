Proof for: G1.1, G1.2, G1.3, G1.4, G1.5 (plan sign-off)
Date: 2026-12-16   Commit/build: branch feature/kmp-core-sdk, 01-plan.md v0.3 (uncommitted at sign-off)   Produced by: Ahmad Bilal (approver), recorded in the working session
How to reproduce: read docs/features/kmp-core-sdk/01-plan.md v0.3

# Sign-off: Project Plan v0.3

- **Document:** `docs/features/kmp-core-sdk/01-plan.md`, version 0.3 (2026-12-16)
- **Approver:** Ahmad Bilal
- **Date:** 2026-12-16
- **Decision:** Approved
- **Scope approved:** the center of the client SDK: a modular layered KMP core holding all client-side logic, native full-screen containers (Android, iOS), the Unity plug-in as the first host, and extension paths (plan §6.2) for the ad SDK in MAX, rewarded/interstitial, GD World, video/playable creatives, signals, consent and measurement. Size budgets iOS ≤ 1.5 MB, Android ≤ 300 KB (stretch 1.0 MB / 150 KB). Dependency direction per ADR-0001 (proposed; confirmed in Phase 3).
- **Approved with these items still open:** calendar target dates (durations approved; dates set at design sign-off), SDK init-time baseline, iOS reviewer, brain contract owner, pilot games, JDK installation. All are listed in `STATUS.md` with owner and due phase.

History: v0.1 changes requested (native containers, layered core, libraries, budgets) → v0.2; v0.2 rechecked against the engine and network roadmap → v0.3 approved.
