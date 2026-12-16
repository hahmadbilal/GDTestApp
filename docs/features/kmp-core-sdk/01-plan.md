# KMP core for the GDPromo SDK — Project Plan
**Author:** Ahmad Bilal · **Date:** 2026-12-16 · **Version:** 0.3 · **Approver:** Ahmad Bilal · **Status:** Draft

Sources: [KMP conversion assessment](../../../KMP-conversion-assessment.md) and the [engine and network roadmap](diagrams/roadmap-engine-network.webp) (shared by the owner on 2026-12-16). Effort figures are estimates, not measurements. v0.3 checks v0.2 against the roadmap.

## 1. Problem & context
The roadmap has one engine (server **brain**: fixed rules → machine learning → DSP Lite → full DSP, plus a data layer) feeding two client products: the **GD Promo plug-in** (icon, GD World, rewards) in our games, and **our ad SDK** sitting in MAX mediation, first in our games and then in friendly outside apps. Measurement uses Adjust (10% hold-out) in our games and AppsFlyer/Singular in outside apps.

Today's client is a Unity-only C# plug-in with all logic in about 1,000 lines of C# and uGUI views. It cannot serve the ad SDK: MAX custom-network adapters are native Android/iOS classes, and outside apps may not use Unity. This feature builds **the center of the client SDK**: a KMP core that both client products share, native ad containers, and the Unity plug-in as its first host. The paths to the ad SDK, MAX adapters, rewards, GD World, richer creatives, data-layer signals and measurement are designed in now and built later.

**Client vs server.** The brain decides what shows where. The client core holds all *client-side* business logic: requesting and caching ads, enforcing safety rules (kill switch, caps, timeouts, hold-out), collecting allowed signals, driving native rendering, and the event pipeline. Selection logic that the client does today (A/B split, item pick) stays for parity, but the server can override it so it can move to the brain without a client release.

## 2. Goals
- One client core in KMP, shared by the Unity plug-in now and by the native ad SDK and MAX adapters later, on Android and iOS.
- Full-screen ads shown in native containers, so the same container works inside Unity, inside a MAX adapter and in a native app.
- Extension paths in place (§6.2) so later roadmap stages add modules instead of rewriting the core.
- No API change for games (`GDPromo.Init`, `SetLevel`, `OnPromoOpened`, `OnPromoClosed` keep their signatures), and no behavior change except where native containers are documented to differ.
- A thin SDK: within the size budgets, with `kotlin-stdlib` as the only required runtime dependency.

## 3. Success metrics
| Metric | Baseline | Target | Measured by | When |
|---|---|---|---|---|
| Behavior parity | 138 passing tests in the C# implementation ([06-TEST-RESULTS](../../process/06-TEST-RESULTS.md)) | 100% of conformance fixtures/scenarios pass in commonTest, on Android and on iOS | Conformance suite runs (`run_proof.py`) | Phase 6 |
| Client logic outside the core | ~1,000 lines in C# (assessment §1) | 0: no parsing, eligibility, capping, backoff, caching or event logic in C#, Swift or Android shells | Code review + file inventory | Phase 5 |
| Extension paths proven | none | Each §6.2 path has its interface in the core plus a test double that plugs in without core changes | Contract tests in commonTest | Phase 5 |
| iOS install size delta (sample app, thinned, arm64) | 0 (no framework today) | **Budget ≤ 1.5 MB**; stretch ≤ 1.0 MB | App Thinning Size Report | Spike, then each release |
| Android size delta after R8 (release APK) | AAR 4.3 KB, zero dependencies | **Budget ≤ 300 KB**; stretch ≤ 150 KB | APK diff with/without SDK + Gradle dependency report in one real game | Spike, then each release |
| Required third-party runtime dependencies | 0 | `kotlin-stdlib` only | Gradle dependency report, framework link map | Phase 5 |
| SDK init time | TBD — owner | No regression vs C# core | Device measurement, Android + iOS | Phase 6 |
Stretch targets are goals, not commitments; the spike reports whether they are reachable. A budget overrun is a no-go trigger.
### Guardrails (must not regress)
| Metric | Allowed change |
|---|---|
| Crash rate / ANR rate in pilot games | No increase (baseline TBD — no production dashboard in this repo) |
| Promo events per DAU (impression, click, install) | Within ±5% of C# core during pilot (baseline TBD) |
| Main-thread blocking | Zero blocking calls from game-facing API (today's rule U-6) |

## 4. Scope
**In scope (this feature):**
- Assessment phases 0–5 for the client: C# seams and conformance fixtures, KMP spike with go/no-go, KMP core, Android and iOS integration, flip default after pilot.
- Modular layered KMP core holding all client-side logic, with a native-first public API (`:sdk`) that does not assume Unity.
- Unified **load → show** ad lifecycle in the core (the plug-in's icon and full-screen flows run on it, and a MAX adapter will call the same API later).
- Native full-screen container for static-image creatives: Android (Activity or overlay View, decided in Phase 3) and iOS (`UIViewController`), plus native store launch and installed-app check.
- Unity layer: C# facade, bridge, main-thread dispatcher, Editor stub and the uGUI icon button.
- Versioned ad request/response contract with `sdk_version` and client capabilities (formats and creative types it can render), and server overrides for variant and hold-out.
- Interfaces and test doubles for every extension path in §6.2.

**Out of scope (built in later features on this core):** the native ad SDK product and MAX custom-network adapters; rewarded and interstitial formats; GD World placements; video and playable creatives; consent handling; attribution integrations (Adjust links, AppsFlyer/Singular, SKAdNetwork); data-layer signal collection beyond today's level and installed games; the brain, DSP and exchange integrations (server side); standalone Maven/SPM publishing.

## 5. Stakeholders
| Name/Team | Role |
|---|---|
| Ahmad Bilal | Owner, Android/Kotlin implementation, approver (plan, design, spike go/no-go) |
| TBD | Brain/server owner (request/response contract) |
| TBD | iOS reviewer (assessment open question 8) |
| TBD | Pilot game team(s) for the rollout |

## 6. Resources and technical direction
One engineer comfortable with Kotlin, iOS review help, the brain/server owner for the contract, one real game with its MAX stack for the dependency/size check, an Android device and an iPhone, a TestFlight account. **Toolchain gap (2026-12-16):** no JDK on the dev Mac; JDK 17 or 21 is needed before the spike.

### 6.1 Architecture (detailed and confirmed in Phase 3)
- **Layers:** `model` → `domain` (client rules, engine, ad lifecycle, ports) → `data` (repositories, network, storage, cache; platform actuals) → `sdk` (public API, wiring). Native containers, the Unity bridge and future MAX adapters sit outside the core and hold no logic. See [ADR-0001 (proposed)](adr/0001-layered-kmp-core-thin-dependencies.md).
- **Dependencies:** `kotlin-stdlib` only by default; platform HTTP, platform JSON parsers, key-value storage, an atomic file store. Coroutines and kotlinx-serialization are measured in the spike and kept only if they fit the budget.
- **iOS:** one static umbrella XCFramework exporting only `:sdk`, plus a hand-written Swift facade.

### 6.2 Extension paths (interfaces now, implementations later)
| Path | Roadmap stage | Built now | Added later |
|---|---|---|---|
| Hosts | Ad SDK in MAX, outside apps | Native-first `:sdk` API; Unity bridge as one host | MAX adapter modules (Android, iOS), native app integration |
| Ad formats | Rewards, GD World | Format registry; icon and full-screen | Rewarded (reward callback, server-side verification), interstitial, GD World placements |
| Creative types | DSP demand | Renderer registry in native containers; static image | Video (`MediaPlayer`/`AVPlayer`), playable/HTML (system WebView) |
| Ad decisions | Brain → ML → DSP Lite → DSP | Versioned contract; client sends capabilities; unknown fields ignored; tracking URLs carried through | Bid/billing fields, outside demand creatives, without client changes |
| Signals | Data layer, better bids | `SignalProvider` port (level, installed games, session) | More signals |
| Consent and privacy | Outside apps, outside demand | `ConsentProvider` port that gates every signal and identifier | TCF/GPP strings, ATT, COPPA/Families handling |
| Measurement | Adjust, AppsFlyer, Singular | `MeasurementHook` port on impression/click/store-open; server hold-out flag honored | Adjust tracker links, MMP adapters, SKAdNetwork |
| Events | All stages | Typed, batched, durable event pipeline | New event types (reward, billing) |

## 7. Milestones & timeline
Roadmap months counted from now (month 1 = Dec 2026): brain live on fixed rules Feb 2027 (month 3), machine learning from month 4 (Mar 2027), DSP Lite by month 13 (Dec 2027), full DSP by month 15 (Feb 2028).
| Milestone | Phase | Size | Target date | Depends on |
|---|---|---|---|---|
| Plan + SRS (parity spec, native container behavior, contract needs) | 1–2 | S | TBD | Plan sign-off |
| Prepare in C# (seams, atomic queue fix, fixtures) | 2–3 | M (1–2 wk) | TBD | SRS |
| KMP spike: size of thin vs library profile, Unity builds, MAX adapter smoke test + ADRs (go/no-go) | 3 | M (1–2 wk) | TBD | JDK |
| Design sign-off (incl. contract agreed with brain owner) | 3 | S | TBD | Spike result |
| KMP core modules + extension ports + commonTest scenarios | 4–5 | L (2–4 wk) | TBD | Design |
| Android integration + native container, opt-in | 5 | L (3–5 wk) | TBD | Core |
| iOS integration + native container, opt-in | 5 | L (3–5 wk) | TBD | Core, iOS reviewer |
| Device test pass, pilot, flip default | 6–7 | M (1–2 wk + pilot) | TBD | Pilot games |
Rough total: 12–21 weeks. The assessment's 11–17 weeks excluded native containers and extension ports; the added range is my estimate, firmed up in Phase 3. The ad SDK with MAX adapters is the next feature on this core and should start well before DSP Lite (month 13).

## 8. Risks
| Risk | Likelihood | Impact | Mitigation | Owner |
|---|---|---|---|---|
| Core API shaped for Unity blocks the MAX adapter later | M | H | Native-first `:sdk` with load → show lifecycle; MAX adapter smoke test in the spike | Ahmad Bilal |
| Request/response contract drifts from the brain | M | H | Versioned contract agreed with the brain owner in Phase 3; shared JSON fixtures | Ahmad Bilal |
| Brain goes live (Feb 2027) before this client | H | M | Keep the current C# plug-in compatible with the brain's API until the KMP client ships | Ahmad Bilal |
| Kotlin/Native size exceeds 1.5 MB on iOS | M | H | Thin profile, one static framework, small exported API; measured in spike; no-go → Kotlin + Swift cores on the same fixtures | Ahmad Bilal |
| Android delta exceeds 300 KB | L | M | No coroutines/serialization unless measured to fit; R8 with minimal keep rules | Ahmad Bilal |
| Signals or identifiers leave the device before consent exists | M | H | Every signal passes the `ConsentProvider` port from day one; nothing beyond today's data until consent is built | Ahmad Bilal |
| Hand-written JSON/HTTP/storage adds bugs | M | M | Small, fixture-tested code; conformance suite on both platforms | Ahmad Bilal |
| Android native full-screen pauses Unity (Activity) and delays `OnPromoOpened` | M | M | Compare Activity vs overlay View in the spike; document semantics | Ahmad Bilal |
| Behavior drift from the C# core | M | H | Conformance fixtures first; differential runs; C# stays default until parity | Ahmad Bilal |
| No iOS owner on the team | H | M | Name an iOS reviewer before Phase 5 iOS work | Ahmad Bilal |
| No local JDK/CI | H | M | Install JDK 17/21; local pre-merge checks | Ahmad Bilal |

## 9. Open questions
See `STATUS.md`.
