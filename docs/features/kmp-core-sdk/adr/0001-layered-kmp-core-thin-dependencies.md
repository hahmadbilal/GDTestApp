# ADR-0001: Layered KMP core with a thin dependency set

**Status:** Accepted with amendments (2026-12-16), after the spike ([ADR-0002](0002-kmp-core-go-no-go.md)).
**Decider:** Ahmad Bilal

## 1. Context
The owner's direction (2026-12-16): all client-side business logic in a KMP core, built as modular layers, as the center of the client SDK in the [engine and network roadmap](../diagrams/roadmap-engine-network.webp), where the server brain decides what shows and the same core later backs our ad SDK in MAX mediation; ads shown in native containers; Unity renders only buttons now and in-world placements later; size budget iOS ≤ 1.5 MB and Android ≤ 300 KB, thinner if possible. Today the SDK has zero third-party dependencies (4.3 KB AAR), so every library added is new weight and a new chance of a version clash in a game's Gradle build.

## 2. Layers and modules

```
┌──────────────────────────────────────────────────────────────────────────┐
│ Hosts        Unity C# (facade, bridge, dispatcher, uGUI icon button,      │
│              Editor stub)  ·  later: MAX adapters, native apps            │
├──────────────────────────────────────────────────────────────────────────┤
│ Platform     Android: gdpromo-android (full-screen container, store       │
│ shells       launcher, installed check) + gdpromo-unity-android (bridge)  │
│ (no logic)   iOS: Swift package GDPromo (Swift facade, UIViewController   │
│              container, SKStoreProductViewController) + .mm Unity bridge  │
├──────────────────────── KMP core (all business logic) ───────────────────┤
│ :sdk         Public API (GDPromoSdk, listener, state), manual wiring.     │
│              Only module exported to the iOS framework.                   │
│ :data        Repositories (config, events, assets), PromoApi, JSON        │
│              mapping, disk cache, atomic file store.                      │
│              expect/actual: HTTP, key-value, files, JSON reader, clock,   │
│              logger, scheduler                                            │
│ :domain      PromoEngine state machine, load → show ad lifecycle, format  │
│              registry, sanitizer, eligibility (level, installed, kill     │
│              switch, hold-out), A/B assigner (server can override),       │
│              session cap, backoff, watchdog, event rules. Repository and  │
│              port interfaces (InstalledAppChecker, StoreLauncher,         │
│              AdRenderer, SignalProvider, ConsentProvider,                 │
│              MeasurementHook). Pure Kotlin, no platform code.             │
│ :model       DTOs and domain types. Pure Kotlin.                          │
└──────────────────────────────────────────────────────────────────────────┘
```

**Dependency rule:** `sdk → data → domain → model`, and `sdk → domain`. `domain` depends only on `model` and declares interfaces; `data` and the platform shells implement them. Nothing in a shell or in C# makes a decision: shells render what the core says and report user actions back (icon tapped, close, install). The core in turn follows the server: the brain decides what to show, the core enforces client-side rules (caps, timeouts, kill switch, hold-out, consent) and executes.

**How a promo flows:** core decides an icon is eligible → tells Unity (via bridge) the icon file path and placement → Unity button shows it → tap → core → core asks the native container to show the full-screen promo → Install → core → native store launcher → events recorded in core.

**Why module boundaries cost no size:** on iOS all modules link into one static umbrella framework (one Kotlin/Native runtime). On Android they become classes in the same dex, shrunk by R8. The modules are a compile-time rule, not runtime weight. If four Gradle modules prove too slow to build, `model` and `domain` can merge without changing the rule.

## 3. Library choices

| Need | Proposed (thin profile) | Rejected / optional | Why |
|---|---|---|---|
| Concurrency | No coroutines in the core. A `Scheduler` port (`post`, `postDelayed`, `cancel`) on one serial thread; platform actuals (Android `Handler`/`HandlerThread`, iOS dispatch queue). Tests use a virtual-time fake scheduler. | **Optional:** `kotlinx-coroutines-core` (never `-android`; our own main dispatcher if used). Kept only if the spike shows it fits the budget. | The engine is a single-threaded state machine with a few timers (timeouts, watchdog, backoff), which a scheduler covers. Coroutines add the most weight of the candidates, and on iOS their runtime is compiled into our framework. |
| HTTP | `expect/actual` `HttpClient`: `HttpURLConnection` (Android), `NSURLSession` (iOS). Total timeout enforced in common code; response size cap (256 KB, as today). | Ktor, OkHttp | Ktor pulls coroutines, kotlinx-io and an engine. OkHttp versions clash with ad SDKs that bundle their own. Our needs are one POST JSON and image GETs. |
| JSON | Parse with the **platform parser** (`org.json` on Android, `NSJSONSerialization` on iOS) into a small common `JsonValue` tree, then map to DTOs in common code. A ~100-line common writer for event payloads. | **Optional:** `kotlinx-serialization-json` (needs the compiler plugin and its runtime). | Platform parsers are in the OS: zero added bytes and well tested. The sanitizer already maps field by field with defaults, so generated serializers save little. Care points: `NSNumber` booleans vs numbers, `org.json` number coercion; covered by shared fixtures. |
| Database | None. `KeyValueStore` port (`SharedPreferences` own file / `NSUserDefaults(suiteName:)`) for player id, variant, session data. | SQLDelight, Room (KMP) | Data is a handful of keys and an event queue capped at 500 entries. A database runtime would be the largest item in the SDK for no gain. Revisit only if roadmap caps/attribution need queries. |
| Event queue | Atomic file store port: write temp file, then atomic rename (`File.renameTo` within one directory / `NSFileManager replaceItemAtURL`); recover from temp on load. Writes off the main thread, batched. | — | Fixes assessment §4.1 (non-atomic replace) and §4.2 (main-thread rewrite per event). |
| Cache | Last good config on disk with expiry (gives the offline launch that is missing today). Image cache: files in the SDK cache dir with size cap and LRU eviction, size/dimension checks in common code. Decoding stays native (`BitmapFactory`, `UIImage`); Unity loads the icon from the file path. | Coil, Kingfisher, SDWebImage | Decoding is platform work, the rules (cap, expiry, eviction) are core logic. |
| Dependency injection | Manual constructor wiring in `:sdk`. | Koin, kotlin-inject | A dozen objects; a DI library adds weight and reflection or codegen. |
| Time, logging, IDs | `Clock` port (epoch ms, monotonic), `Logger` port (Logcat / `os_log`), random UUID via platform. | kotlinx-datetime, Kermit, Napier | Each is a few lines per platform. |
| Swift API | Hand-written Swift facade over the exported `:sdk` API. | SKIE | No version lock-in, no extra generated code; keeps Kotlin types out of the Swift surface. |

## 4. Size tactics
- Android: Java 11 bytecode, low `apiVersion`, no AndroidX, `kotlin-stdlib` as the only dependency, minimal consumer keep rules so R8 can strip the stdlib to what we use. Many games already ship `kotlin-stdlib` (to be confirmed with a dependency report on one real game), which would make that part of the delta near zero.
- iOS: release build, one **static** umbrella framework, only `:sdk` exported, everything else `internal`, so fewer Objective-C bridges are generated. No second Kotlin framework.
- The spike builds the **thin profile** and a **library profile** (thin + coroutines + serialization), measures both against the budgets and the stretch targets, and this ADR records the numbers.

## 5. Consequences
- More code we own (HTTP, JSON mapping, scheduler, file store), all small and tested through the shared conformance fixtures.
- No transitive dependency except `kotlin-stdlib`, so little chance of Gradle conflicts in games.
- Native containers mean Android full-screen behavior depends on the Activity vs overlay choice (open: ADR-0002 in Phase 3).
- Standalone Android/iOS SDKs later reuse `:sdk` plus the platform shells unchanged.

## 6. Extension paths
Each later roadmap stage plugs into a port defined now, so it adds a module instead of changing the core. The full table is in [01-plan.md §6.2](../01-plan.md).
- **Hosts:** `:sdk` exposes a native-first load → show API. A MAX custom-network adapter (Android class, iOS class) later calls the same API the Unity bridge uses.
- **Formats:** a format registry in `:domain` (icon, full-screen now; rewarded, interstitial, GD World later).
- **Creatives:** an `AdRenderer` registry in the native containers keyed by creative type (static image now; video via `MediaPlayer`/`AVPlayer`, playables via the system WebView later, so no player library is added).
- **Contract:** versioned request with `sdk_version` and capabilities; responses may carry fields the client ignores, so brain → DSP changes don't need a client release.
- **Signals, consent, measurement:** `SignalProvider`, `ConsentProvider` (gates every signal and identifier) and `MeasurementHook` ports, with test doubles in commonTest proving they plug in without core changes.

## 7. Open points for Phase 3
- Android container: separate Activity (pauses Unity) vs overlay View in Unity's Activity.
- Whether the measured cost of coroutines/serialization fits the budget.
- Exact Swift facade shape and callback threading.
- Minimum targets set on 2026-12-16 (iOS 12.0, Android API 25, Unity 2022.3.62f2 and 6000.3.6f1): the spike must confirm the chosen Kotlin version can target iOS 12.0 and that the AAR builds with Unity 2022.3's older Gradle/AGP and R8.

## 8. Amendments on acceptance (2026-12-16)
From the spike results ([ADR-0002 §7](0002-kmp-core-go-no-go.md)):
- The Unity package ships a **pre-shrunk core AAR** (R8 at library build time, stdlib parts renamed in under `com.gamedistrict.promo.z`): no `kotlin-stdlib` Gradle dependency and no EDM4U entry for games. A future native Android SDK ships the plain AAR with a normal `kotlin-stdlib` dependency.
- JSON is read by a **strict common JSON reader** in `:data`, not by platform parsers; this removes the `org.json` / `NSJSONSerialization` differences (SRS X-6).
- **Ports live in `:domain`**; `:data` and the shells implement them.
- Kotlin compiler 2.4 with **language/API level 2.2** and stdlib 2.2.21, so Unity's D8/R8 can read the metadata.
- Open points of §7 are settled in [03-design.md](../03-design.md): Android container → ADR-0003; coroutines/serialization not used (B1); Swift facade accepted (ADR-0002 #9), Unity iOS shell in ObjC++ → ADR-0009; iOS 12.0 and Unity 2022.3 toolchain confirmed for building, iOS 12 loading carried as risk #4.
