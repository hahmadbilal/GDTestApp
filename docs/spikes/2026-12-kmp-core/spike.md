# Spike: KMP shared core for the GDPromo client SDK
**Question:** Can the client SDK's shared core be built once with Kotlin Multiplatform and shipped inside the Unity package on Android and iOS within the agreed budgets and platform targets?
**Time box:** 10 working days, 2026-12-16 to 2026-12-30 · **Owner:** Ahmad Bilal · **Status:** Running
**Feature:** [kmp-core-sdk](../../features/kmp-core-sdk/STATUS.md) · Traces to [plan §3](../../features/kmp-core-sdk/01-plan.md), [SRS NFR-01, NFR-02, NFR-07–NFR-10](../../features/kmp-core-sdk/02-srs.md), [ADR-0001](../../features/kmp-core-sdk/adr/0001-layered-kmp-core-thin-dependencies.md)

## Options
| Option | Summary |
|---|---|
| A. Do nothing | Keep the C# core (Unity-only). Baseline for size and init time. |
| B1. KMP, thin profile | `kotlin-stdlib` only: platform HTTP and JSON parsers, own scheduler (ADR-0001 §3) |
| B2. KMP, library profile | B1 + `kotlinx-coroutines-core` + `kotlinx-serialization-json` |
| C. Write it twice (no-go default) | Kotlin core (Android) + Swift core (iOS), kept in step by the shared conformance fixtures |

## Pass/fail criteria (fixed before building; confirmed by Ahmad Bilal on 2026-12-16, [sign-off](evidence/criteria-signoff.md))
"Unity matrix" means **2022.3.62f2** and **6000.3.6f1** (the supported versions); 6000.6.11f1 is also built but is not a pass/fail input.

| # | Criterion | Must/Should | Threshold | How measured |
|---|---|---|---|---|
| 1 | iOS size delta | Must | ≤ 1.5 MB thinned install size, arm64, vs option A (stretch ≤ 1.0 MB reported, not pass/fail) | Unity 6000.3.6f1 iOS sample, Release, App Thinning Size Report with and without the framework; size does not vary, 1 run |
| 2 | Android size delta | Must | ≤ 300 KB release APK after R8, vs option A (stretch ≤ 150 KB reported) | Unity 6000.3.6f1 sample, IL2CPP ARM64, minify on; `apkanalyzer` diff |
| 3 | Profile choice | Must | B2 is kept only if it also meets #1 and #2; otherwise B1 | Same as #1, #2 for both profiles |
| 4 | iOS deployment target | Must | Framework and Swift facade build with minimum iOS 12.0 and load on the oldest iOS runtime available | `vtool -show` / `otool -l` (`minos`), run on the oldest simulator runtime Xcode 27 offers; note the gap to 12.0 if none |
| 5 | Unity iOS build | Must | Unity matrix: Simulator build and device archive succeed with no manual Xcode edits (framework embedded, signed, privacy manifest included) | Build logs per Unity version |
| 6 | Unity Android build | Must | Unity matrix: IL2CPP + R8 release build succeeds; no duplicate-class or Kotlin metadata errors with Unity 2022.3's Gradle/AGP | Build logs per Unity version |
| 7 | Dependency conflicts (**not measured for now**: MAX SDK download not allowed on 2026-12-16) | Must | Build #6 with AppLovin MAX SDK added: no duplicate classes, no forced downgrades | Gradle dependency report + build log |
| 8 | Conformance | Must | Parser, sanitizer and variant-assigner fixtures (incl. FNV-1a golden vectors from the C# code, non-ASCII ids) pass on JVM, Android and iOS simulator | Test output via `run_proof.py` |
| 9 | Swift API quality | Must | Swift facade exposes no `Kotlin*` types, `__` names or coroutine types; reviewer approves | Facade source review (Ahmad Bilal; an iOS reviewer if named) |
| 10 | Crash readability | Must | A forced Kotlin exception is shown with Kotlin file:line: iOS crash log symbolicated with the framework's dSYM; Android stack trace retraced with the R8 mapping | Crash log + retrace output |
| 11 | Non-Unity host | Must | A minimal native test app (no Unity) on Android and iOS calls load → show → close through the `:sdk` API | Test app run log + screenshot |
| 12 | Android container | Should (decides ADR-0003) | Measure for Activity and overlay View on the Unity matrix: Unity paused or not, delay from tap to `OnPromoOpened`, back key, rotation | Device run, 3 runs each, median and range |
| 13 | Init time | Should | KMP `Init` → first request sent ≤ option A + 10 % (NFR-04) | 10 cold starts each on one Android device and one iPhone, median and range |
| 14 | Main-thread time | Should | ≤ 1 ms average, ≤ 4 ms worst frame (NFR-03) over a 5 min session | Unity Profiler capture |
| 15 | Clean build time | Should | XCFramework + AAR clean build ≤ 5 min on this Mac | `run_proof.py` duration, 3 runs, median |

**Go** if every Must passes. **No-go** → option C, keeping the module boundaries, bridge and fixtures (plan risk table). A Should that fails is recorded as a risk with follow-up work.

## Out of scope
Production-quality code, the event pipeline, disk cache, A/B persistence migration, full native container UI (a stub with Close and Install is enough), publishing, Unity Editor stub, MAX adapter itself (only #7's dependency check and #11's non-Unity host).

## Prototype (planned)
Branch: `chore/spike-kmp-core` from `feature/kmp-core-sdk`, not merged. (The skill suggests `spike/<slug>`, but the repo's push hook only allows `feature|bugfix|release|hotfix|support|chore|docs/…`.)
- `native/` Gradle build: `:model`, `:domain` (parser, sanitizer, variant assigner), `:data` (HTTP + JSON + key-value actuals), `:sdk` (facade); `commonTest` with fixtures.
- Android: `gdpromo-android` (store launcher, installed check, container stub as Activity and as overlay View), `gdpromo-unity-android` (bridge).
- iOS: static XCFramework of `:sdk`, Swift package with facade and container stub, `.mm` Unity bridge.
- Unity: sample project switched to the KMP backend behind the `GDPROMO_KMP` scripting define; fetches from the fake server and shows the icon.
- Native test apps (Android, iOS) for #11.

## Preconditions (need the owner)
- JDK 17 from Homebrew (owner's choice, 2026-12-16).
- Network downloads allowed: Gradle, Kotlin/AGP plugins, `kotlin-stdlib`, coroutines, serialization. AppLovin MAX SDK not allowed for now (#7 not measured).
- Devices: an Android phone (owner has a Galaxy A57) and an iPhone with a signing team for #5 device archive, #10, #13.

## Results
Status on 2026-12-16. **Criterion 2 passes** with the agreed method; every other criterion is still open: several measurements are close stand-ins for the agreed method, and the owner has not reviewed them. "Indicative" = measured another way than the agreed method; the agreed measurement is still owed.

| # | Criterion | Result | Status | Evidence |
|---|---|---|---|---|
| 1 | iOS size ≤ 1.5 MB | **Unity 6000.3.6f1 sample, arm64 device Release build, option A vs B1** (unsigned; no App Thinning report: no signing identity on this Mac): **+1,079,304 bytes (1.08 MB) with symbols stripped** (`strip -x`, as App Store builds ship); +1,561,968 bytes (1.56 MB) unstripped. Stand-in app earlier: 1.14 MB. Spike-scope core only. Stretch 1.0 MB not met. | Indicative, within budget when stripped (App Thinning report owed) | [ios-size-unity-6000.3-20261216-142916](evidence/ios-size-unity-6000.3-20261216-142916.md), [ios-size-and-min-version-20261216-131056](evidence/ios-size-and-min-version-20261216-131056.md) |
| 2 | Android size ≤ 300 KB | **Agreed method:** Unity 6000.3.6f1 sample, IL2CPP ARM64, minify on, vs option A, `apkanalyzer`: **+37,479 bytes APK** (+34,290 download). Minify off: +127,883 bytes APK (+124,986 download). Stretch ≤ 150 KB met both ways. Option A already ships kotlin-stdlib (via androidx.core), so the delta is the core plus the stdlib upgrade 1.7.10 → 2.2.21. Unity 2022.3.62f2 sample, same method: **+63 KB with R8, +687 KB without minify** (no kotlin-stdlib in option A there). Earlier Java-probe numbers kept for reference. | **Pass** (1 run; size does not vary) | [android-size-unity-6000.3-20261216-141804](evidence/android-size-unity-6000.3-20261216-141804.md), [android-size-20261216-131130](evidence/android-size-20261216-131130.md), [android-size-unity-2022.3-20261216-144148](evidence/android-size-unity-2022.3-20261216-144148.md) |
| 3 | Profile choice | Only B1 (thin) built. B2 not built. | Not run | — |
| 4 | iOS 12.0 target | Framework `minos 12.0`; links into an app at `-mios-version-min=12.0` with no linker warnings; Swift facade type-checks for `arm64-apple-ios12.0`. Kotlin 2.4's default is iOS 15.0 and is overridden. Only the iOS 27.3 simulator runtime is installed, so loading on iOS 12–26 is **not shown**. | Partial | [ios-size-and-min-version-20261216-131056](evidence/ios-size-and-min-version-20261216-131056.md) |
| 5 | Unity iOS build | 6000.6.11f1 and 6000.3.6f1: Xcode project generated with the XCFramework and `.mm` bridge, compiles for the simulator; 6000.6 app runs on the simulator and gets live state. **2022.3.62f2** (after Rosetta was installed): Xcode project generated with the XCFramework and bridge, simulator build succeeds; not run on a simulator. No signed device archive yet. | Partial | [unity-6000.6-device-runs-20261216-131209](evidence/unity-6000.6-device-runs-20261216-131209.md), [unity-6000.3-builds-20261216-133352](evidence/unity-6000.3-builds-20261216-133352.md), [unity-2022.3-builds-20261216-143629](evidence/unity-2022.3-builds-20261216-143629.md) |
| 6 | Unity Android build | 6000.6.11f1 and 6000.3.6f1: APK builds with the core; 6000.6 APK runs on an arm64 emulator and gets live state. 6000.3 also builds IL2CPP + R8 (minify on, AGP 8.10.0) with 0 duplicate-class or Kotlin-metadata messages (size run). **2022.3.62f2** (Gradle 7.5.1, AGP 7.4.2): APK builds with minify off and with IL2CPP + R8, 0 duplicate-class or Kotlin-metadata messages; not run. | Partial (builds shown on all three versions; runs only on 6000.6) | [unity-6000.6-device-runs-20261216-131209](evidence/unity-6000.6-device-runs-20261216-131209.md), [unity-6000.3-builds-20261216-133352](evidence/unity-6000.3-builds-20261216-133352.md), [unity-2022.3-builds-20261216-143629](evidence/unity-2022.3-builds-20261216-143629.md), [android-size-unity-2022.3-20261216-144148](evidence/android-size-unity-2022.3-20261216-144148.md) |
| 7 | MAX dependency conflicts | Not measured: MAX SDK download not allowed. | Not run | — |
| 8 | Conformance | 146 test runs, 0 failed: the same 47 common tests on JVM, Android unit runner and iOS simulator, plus 5 JVM socket tests. Ports of TC-EM-01–12, error reasons, URL rules, backoff, variant assigner (incl. removed-variant case). FNV-1a golden values not yet cross-checked against the C# code in Unity. | Partial | [tests-all-runtimes-20261216-131009](evidence/tests-all-runtimes-20261216-131009.md) |
| 9 | Swift API quality | Hand-written facade (`GDPromo`, `GDPromoState`) used by a Swift host that never imports Kotlin names; no `Kotlin*`, `__` or coroutine types in it. Reviewer approval still owed. | Awaiting review | [ios-hosts-on-simulator-20261216-131109](evidence/ios-hosts-on-simulator-20261216-131109.md), `native/ios/GDPromo/GDPromo.swift` |
| 10 | Crash readability | Not run. | Not run | — |
| 11 | Non-Unity host | iOS: ObjC and Swift hosts start the core, fetch over NSURLSession from a local server and receive state on the simulator. Android: probe app builds and calls the bridge, not run. Show/close are not built (container is out of this spike's code so far). | Partial | [ios-hosts-on-simulator-20261216-131109](evidence/ios-hosts-on-simulator-20261216-131109.md) |
| 12–15 | Shoulds | Not run. | Not run | — |

### Progress log
| Date | Slice | Result | Evidence |
|---|---|---|---|
| 2026-12-16 | Gradle build (`:model`, `:domain`), Kotlin 2.4.0, AGP 8.12.3, Gradle 8.14.3, JDK 17; package-name rule, FNV-1a variant pick | 5 tests pass on JVM and iOS simulator; release AARs build | [tests-domain-jvm-ios-20261216-122435.md](evidence/tests-domain-jvm-ios-20261216-122435.md) |
| 2026-12-16 | `:data` with strict common JSON reader, answer-to-DTO mapping, sanitizer port | 26 tests (ports of TC-EM-01–TC-EM-12 incl. TC-EM-08, TC-EM-10, plus JSON reader cases) pass on JVM, Android unit runner (host JVM) and iOS simulator | [tests-parser-jvm-android-ios-20261216-123019.md](evidence/tests-parser-jvm-android-ios-20261216-123019.md) |
| 2026-12-16 | Domain rules (server URL, backoff, error reasons, variant assigner), JSON writer, platform ports in `:domain` with Android/iOS/JVM actuals (HttpURLConnection, NSURLSession, SharedPreferences, NSUserDefaults, main-thread queues, installed-app checks), engine and `:sdk` facade | 146 test runs pass on three runtimes | [tests-all-runtimes-20261216-131009](evidence/tests-all-runtimes-20261216-131009.md) |
| 2026-12-16 | iOS: static XCFramework `GDPromoCore` (ObjC names `GDPCore`, `GDPListener`, `GDPIos`), Swift facade, ObjC and Swift hosts | Size and min-iOS measured; both hosts run on the simulator against a local server | [ios-size-and-min-version-20261216-131056](evidence/ios-size-and-min-version-20261216-131056.md), [ios-hosts-on-simulator-20261216-131109](evidence/ios-hosts-on-simulator-20261216-131109.md) |
| 2026-12-16 | Android: merged Unity AAR (4 layers, stdlib not bundled), R8 size probe, d8 check | Sizes measured; d8 reads the core's metadata with 0 warnings | [android-size-20261216-131130](evidence/android-size-20261216-131130.md) |
| 2026-12-16 | Unity: C# `KmpCore` behind `GDPROMO_KMP`, `UnityBridge` (Android), `GDPromoCoreBridge.mm` (iOS, stubs when not staged), Gradle stdlib post-processor, build scripts | 6000.6: builds and runs on Android emulator and iOS simulator; 6000.3: builds both; 2022.3: blocked | [unity-6000.6-device-runs-20261216-131209](evidence/unity-6000.6-device-runs-20261216-131209.md), [unity-6000.3-builds-20261216-133352](evidence/unity-6000.3-builds-20261216-133352.md), [unity-2022.3-blocked-20261216-131715](evidence/unity-2022.3-blocked-20261216-131715.md) |
| 2026-12-16 | Size on the Unity 6000.3 sample: Android (IL2CPP ARM64, apkanalyzer, minify on/off) and iOS (arm64 device Release, unsigned) | Android +37 KB (R8) / +128 KB (no minify): criterion 2 passes. iOS +1.08 MB stripped / +1.56 MB unstripped | [android-size-unity-6000.3-20261216-141804](evidence/android-size-unity-6000.3-20261216-141804.md), [ios-size-unity-6000.3-20261216-142916](evidence/ios-size-unity-6000.3-20261216-142916.md) |
| 2026-12-16 | Unity 2022.3.62f2 after Rosetta install | First run: Android and iOS project OK, simulator link failed on legacy Unity Ads (script bug). Rerun with the editor version pinned: Android, iOS project and xcodebuild all succeed | [unity-2022.3-builds-20261216-142840](evidence/unity-2022.3-builds-20261216-142840.md), [unity-2022.3-builds-20261216-143629](evidence/unity-2022.3-builds-20261216-143629.md) |
| 2026-12-16 | Size on the Unity 2022.3.62f2 sample, same method as criterion 2 | +63 KB with R8, +687 KB without minify; R8 build has 0 Kotlin-metadata messages on AGP 7.4.2 | [android-size-unity-2022.3-20261216-144148](evidence/android-size-unity-2022.3-20261216-144148.md) |

### Findings so far (inputs to ADR-0002, not results of a criterion)
- **JSON approach changed from ADR-0001's proposal.** Platform parsers (`org.json`, `NSJSONSerialization`) were replaced by a ~200-line strict JSON reader in common Kotlin: no dependencies, identical behavior on every platform (removes edge case X-6), and testable on plain JVM where `org.json` is not available. Its size is part of criteria 1 and 2.
- **Wrong JSON types are treated as missing** (DTO default applies), fractions truncate, out-of-range numbers saturate before clamping. No C# test pins JsonUtility's behavior for these, so a cross-check in Unity EditMode is still to do (criterion 8).
- **Golden FNV-1a values** come from a Python port of the C# algorithm; the published FNV-1a vector for `"a"` matches. Cross-check against the C# code in Unity is still to do.
- **Android tests so far run on the host JVM** (Android unit-test runner), not on a device. Device runs come with the Android shell.
- **Toolchain warnings:** Kotlin 2.4.0 asks for Gradle ≥ 8.14.4; AGP 8.12.3 is tested up to compileSdk 36 while only platform 37 is installed. iOS x64 tests cannot run on this Apple Silicon Mac.
- **One unexplained failure:** the first combined build on 2026-12-16 failed without a captured reason; every run since, including forced reruns, passed.
- **Kotlin 2.4 metadata is unreadable for D8/R8 up to build-tools 36** (they read up to 2.2) and for AGP 8.12's lint. Fixed by building with Kotlin 2.4 but `languageVersion`/`apiVersion` 2.2 and `coreLibrariesVersion` 2.2.21: 0 d8 warnings after. Unity's bundled R8 versions still need checking in an R8 build (criterion 6).
- **kotlin-stdlib must be a Gradle dependency, not a jar.** Unity 6 already gets kotlin-stdlib 1.7.10 through `androidx.core:1.9.0`; a bundled jar fails with duplicate classes. `Editor/KmpGradleDependency.cs` adds `kotlin-stdlib:2.2.21` to `unityLibrary` only when the core AAR is staged; Gradle then resolves one version. EDM4U is the long-term route (ADR-0007).
- **Android namespace clash:** the C# backend's `gdpromo.aar` uses namespace `com.gamedistrict.promo`; the core now uses `com.gamedistrict.promo.core` (Kotlin packages unchanged).
- **Unminified Android cost depends on the game, not the core.** In the Java probe app (no Kotlin of its own) the core adds 683 KB APK without R8. In the Unity 6000.3 sample it adds only 128 KB without R8 and 37 KB with R8, because Unity 6's androidx.core already brings kotlin-stdlib. Measured on the Unity 2022.3.62f2 sample, which has no kotlin-stdlib of its own: **+687 KB without minify (over the 300 KB budget), +63 KB with R8** ([android-size-unity-2022.3-20261216-144148](evidence/android-size-unity-2022.3-20261216-144148.md)). So a 2022.3 game that does not minify pays the whole stdlib.
- **The core upgrades the game's kotlin-stdlib** from 1.7.10 to 2.2.21 (Gradle picks the higher version; visible as larger `kotlin/*.kotlin_builtins` in the APK). An upgrade, not a downgrade, but a game or another SDK pinned to an older stdlib would see it. Input for criterion 7.
- **Unity 2022.3.62f2 needs Rosetta on Apple Silicon:** its Package Manager server is x86_64; without Rosetta the editor hangs at start ([blocked run](evidence/unity-2022.3-blocked-20261216-131715.md)). The owner installed Rosetta on 2026-12-16; 2022.3 then builds both platforms.
- **Do not delete `ProjectVersion.txt` in build copies.** Unity 2022.3 then treats the copy as a new project and adds its default packages, including legacy Unity Ads 4.4.2, whose framework has no arm64 simulator slice: the simulator link failed for that reason, not because of the core ([failed run](evidence/unity-2022.3-builds-20261216-142840.md)). The scripts now write the target version instead; the rerun passed.
- **Kotlin/Native's default minimum iOS is 15.0** in Kotlin 2.4; overridden to 12.0 with `-Xoverride-konan-properties`. Whether the runtime really loads on iOS 12–14 needs a device or an older simulator runtime.
- **ObjC names:** without `@ObjCName(exact = true)` every class gets the `GDPromoCore` prefix (`GDPromoCoreGDPromoCore`); the header still carries Kotlin's base types (`KotlinBase`, `KotlinNumber`…), which the Swift facade hides.
- **Engine scope is minimal:** fetch, parse, sanitize, variant, item choice, refresh, backoff, watchdog and the 7-day cached answer (FR-61). Permanent 4xx waits the 900 s maximum (C# behavior not checked). Events, images, the full-screen container and store launch are not ported.
- **Bridge sends state twice at start** on Unity (the bridge publishes once after start and the listener may already have published the cached state). Harmless for C#, to tidy in the real bridge.
- **One flaky Unity start:** the first 6000.3 batch run exited at once without a log; the rerun passed.

## Decision
Pending · Decision record: [ADR-0002 KMP core go/no-go](../../features/kmp-core-sdk/adr/0002-kmp-core-go-no-go.md), Proposed 2026-12-16 with the results so far. It recommends continuing to the time box toward a B1 go; no Must criterion has passed yet, so no go/no-go is taken.

## Remaining risks and follow-up work
To be filled after the spike.
