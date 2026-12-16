# ADR-0002: KMP core go/no-go

**Status:** Accepted (2026-12-16): **go with B1**, open criteria carried as risks (§8).
**Decider:** Ahmad Bilal
**Spike:** [spike report](../../../spikes/2026-12-kmp-core/spike.md) · time box 2026-12-16 to 2026-12-30 · prototype branch `chore/spike-kmp-core`
**Related:** [ADR-0001 layered KMP core](0001-layered-kmp-core-thin-dependencies.md) · [SRS NFR-01, NFR-02, NFR-07–NFR-10](../02-srs.md)

## 1. Question
Can the client SDK's shared core be built once with Kotlin Multiplatform and shipped inside the Unity package on Android and iOS, within the agreed budgets (iOS ≤ 1.5 MB, Android ≤ 300 KB) and platform targets (Unity 2022.3.62f2 with iOS 12.0, Unity 6000.3.6f1 with iOS 15.0, Android API 25)?

## 2. Options
| Option | Summary |
|---|---|
| A. Do nothing | Keep the C# core (Unity only). Baseline. |
| B1. KMP, thin profile | `kotlin-stdlib` only; platform HTTP; own JSON reader; main-queue scheduler (ADR-0001 §3). **The only profile built.** |
| B2. KMP, library profile | B1 + kotlinx-coroutines + kotlinx-serialization. Not built. |
| C. Write it twice | Kotlin core (Android) + Swift core (iOS), kept in step by shared fixtures. The no-go default. |

Rule from the spike's signed-off criteria: **go only if all Must criteria pass.**

## 3. Results against the criteria (2026-12-16)
"Indicative" means measured, but not with the method the criteria name; the agreed measurement is still owed. Every number links to its evidence file.

| # | Criterion (Must unless noted) | Result | Status | Evidence |
|---|---|---|---|---|
| 1 | iOS size ≤ 1.5 MB | **Unity 6000.3.6f1 sample, arm64 device Release build, option A vs B1** (unsigned; no App Thinning report: no signing identity on this Mac): **+1,079,304 bytes (1.08 MB) with symbols stripped** (`strip -x`, as App Store builds ship); +1,561,968 bytes (1.56 MB) unstripped. Stand-in app earlier: 1.14 MB. | Indicative, within budget when stripped | [ios-size-unity-6000.3-20261216-142916](../../../spikes/2026-12-kmp-core/evidence/ios-size-unity-6000.3-20261216-142916.md) |
| 2 | Android size ≤ 300 KB | **Agreed method** (Unity 6000.3.6f1 sample, IL2CPP ARM64, minify on, vs option A, `apkanalyzer`): **+37 KB APK** (37,479 bytes). Minify off: +128 KB. Stretch 150 KB met both ways. Unity 2022.3 sample (no stdlib in the game): +63 KB with R8, **+687 KB without minify**. Pre-shrunk core: +29–32 KB on both versions, minify on or off. | **Pass** | [android-size-unity-6000.3-20261216-141804](../../../spikes/2026-12-kmp-core/evidence/android-size-unity-6000.3-20261216-141804.md) · [android-size-unity-2022.3-20261216-144148](../../../spikes/2026-12-kmp-core/evidence/android-size-unity-2022.3-20261216-144148.md) · [android-size-shrunk-unity-2022.3-20261216-145119](../../../spikes/2026-12-kmp-core/evidence/android-size-shrunk-unity-2022.3-20261216-145119.md) · [android-size-shrunk-unity-6000.3-20261216-145521](../../../spikes/2026-12-kmp-core/evidence/android-size-shrunk-unity-6000.3-20261216-145521.md) |
| 3 | Profile choice | B1 meets #2 and, by the indicative measurement, #1. B2 (coroutines + serialization) was not built; it only adds code, so it cannot be smaller. By the rule (B2 kept only if shown to meet #1 and #2), the profile is **B1**. | **Pass by rule** (owner to confirm; B2 not measured) | [android-size-unity-6000.3-20261216-141804](../../../spikes/2026-12-kmp-core/evidence/android-size-unity-6000.3-20261216-141804.md), [ios-size-unity-6000.3-20261216-142916](../../../spikes/2026-12-kmp-core/evidence/ios-size-unity-6000.3-20261216-142916.md) |
| 4 | iOS 12.0 target | Framework `minos 12.0`; links at 12.0 with no warnings; Swift facade type-checks for iOS 12.0. No runtime older than iOS 27.3 installed, so loading on 12–26 is unproven. | Partial | [ios-size-and-min-version-20261216-131056](../../../spikes/2026-12-kmp-core/evidence/ios-size-and-min-version-20261216-131056.md) |
| 5 | Unity iOS build | 6000.6.11f1 and 6000.3.6f1: Xcode project with framework and bridge compiles for the simulator; 6000.6 app runs and receives live state. 2022.3.62f2 (Rosetta now installed): simulator build succeeds, not run. No signed device archive. 2022.3 iOS app cannot launch on the only installed runtime (iOS 27.3): Unity 2022.3's player lacks the scene lifecycle iOS 27 requires, a Unity issue before any game code. 6000.3 also builds an unsigned arm64 device build (size run). Still owed: signed device archive, privacy manifest check, 2022.3 run on an older iOS. | Partial | [unity-6000.6-device-runs-20261216-131209](../../../spikes/2026-12-kmp-core/evidence/unity-6000.6-device-runs-20261216-131209.md) · [unity-6000.3-builds-20261216-133352](../../../spikes/2026-12-kmp-core/evidence/unity-6000.3-builds-20261216-133352.md) · [unity-2022.3-builds-20261216-143629](../../../spikes/2026-12-kmp-core/evidence/unity-2022.3-builds-20261216-143629.md) · [unity-2022.3-ios-sim-run-blocked-20261216-152822](../../../spikes/2026-12-kmp-core/evidence/unity-2022.3-ios-sim-run-blocked-20261216-152822.md) |
| 6 | Unity Android build | **As written:** IL2CPP + R8 release builds with the core succeed on both supported versions, Unity 2022.3.62f2 (Gradle 7.5.1, AGP 7.4.2) and 6000.3.6f1 (AGP 8.10.0), plain and pre-shrunk core: R8 mapping written, 0 duplicate-class and 0 Kotlin-metadata messages. Also: 6000.6 builds; APKs from all three versions run on an arm64 emulator with live state (2022.3 and 6000.3 with the pre-shrunk core). | **Pass** | [r8-build-check-unity-20261216-152958](../../../spikes/2026-12-kmp-core/evidence/r8-build-check-unity-20261216-152958.md), [android-shrunk-core-emulator-runs-20261216-151049](../../../spikes/2026-12-kmp-core/evidence/android-shrunk-core-emulator-runs-20261216-151049.md), [unity-6000.6-device-runs-20261216-131209](../../../spikes/2026-12-kmp-core/evidence/unity-6000.6-device-runs-20261216-131209.md) |
| 7 | MAX dependency conflicts | MAX SDK download not allowed. | Not measured | — |
| 8 | Conformance | 201 test runs, 0 failed, clean tree: the same common tests (parser incl. TC-EM-01–12, sanitizer, URL rules, backoff, error reasons, variant assigner with non-ASCII ids, engine, show/close) on JVM, Android unit runner (debug and release) and iOS simulator. The FNV-1a and pick golden values are now also checked against the C# `VariantAssigner` in Unity (71/71 EditMode tests pass). | **Pass** | [tests-all-runtimes-20261216-152852](../../../spikes/2026-12-kmp-core/evidence/tests-all-runtimes-20261216-152852.md), [csharp-variant-golden-20261216-151637](../../../spikes/2026-12-kmp-core/evidence/csharp-variant-golden-20261216-151637.md) |
| 9 | Swift API quality | Hand-written facade, used by a Swift host that never sees Kotlin names. Now also `onShowPromo`, `iconTapped()`, `promoClosed()`; the iOS host app uses only the facade. Reviewer approval owed. | Awaiting review | [ios-hosts-on-simulator-20261216-131109](../../../spikes/2026-12-kmp-core/evidence/ios-hosts-on-simulator-20261216-131109.md) · [ios-host-and-crash-symbolication-20261216-152650](../../../spikes/2026-12-kmp-core/evidence/ios-host-and-crash-symbolication-20261216-152650.md) |
| 10 | Crash readability | A forced crash with core frames on the stack: Android R8-obfuscated stack retraced with the mapping, and iOS crash report (stripped binary) symbolicated with `atos` + dSYM, both give the same Kotlin file:line (`GDPromoCore.kt:63`, `PromoEngine.kt:161`, `PromoEngine.kt:144`). **Deviation:** the exception is raised in the host's callback with core frames below it, not thrown inside Kotlin. Simulator/emulator, not store crash reports. | **Met with a deviation** (owner to accept) | [android-host-and-crash-retrace-20261216-152149](../../../spikes/2026-12-kmp-core/evidence/android-host-and-crash-retrace-20261216-152149.md), [ios-host-and-crash-symbolication-20261216-152650](../../../spikes/2026-12-kmp-core/evidence/ios-host-and-crash-symbolication-20261216-152650.md) |
| 11 | Non-Unity host | Native Android app (Java) and native iOS app (Swift, UIKit) without Unity run load → show → close through the `:sdk` API (Swift via the facade): the core decides, each app shows the promo in its own full-screen container and reports the close. Run logs and screenshots on the emulator and simulator. | **Pass** | [android-host-and-crash-retrace-20261216-152149](../../../spikes/2026-12-kmp-core/evidence/android-host-and-crash-retrace-20261216-152149.md), [ios-host-and-crash-symbolication-20261216-152650](../../../spikes/2026-12-kmp-core/evidence/ios-host-and-crash-symbolication-20261216-152650.md) |
| 12–14 | Shoulds: Android container, init time, main-thread time | Not run (need the real container and device profiling). | Not run | — |
| 15 | Clean build time ≤ 5 min (Should) | AAR + XCFramework clean build: **59.1 s median** (58.2–59.4 s, 3 runs) on this Mac, Gradle and Kotlin/Native caches warm (`native/tools/clean_build.sh`). | **Pass** | [clean-build-time-run1-20261216-153014](../../../spikes/2026-12-kmp-core/evidence/clean-build-time-run1-20261216-153014.md) · [clean-build-time-run2-20261216-153112](../../../spikes/2026-12-kmp-core/evidence/clean-build-time-run2-20261216-153112.md) · [clean-build-time-run3-20261216-153212](../../../spikes/2026-12-kmp-core/evidence/clean-build-time-run3-20261216-153212.md) |

**Tally (Musts):**
- **Pass (5):** #2 Android size, #3 profile B1 (by rule), #6 Unity Android build, #8 conformance, #11 non-Unity host.
- **Waiting on the decider (2):** #9 Swift API review; #10 crash readability, met for Kotlin frames on both platforms but with the exception raised in the host callback.
- **Partial or indicative (3):** #1 iOS size (1.08 MB stripped; App Thinning report needs signing), #4 iOS 12 (builds and links at 12.0; no runtime older than iOS 27.3 to load on), #5 Unity iOS build (simulator builds on all versions; no signed device archive; 2022.3 cannot launch on iOS 27).
- **Not measured (1):** #7 MAX conflicts (MAX download not allowed).

## 4. What the evidence does show
- **One codebase runs everywhere it was tried.** The same Kotlin logic passes the same 201 test runs on JVM, Android and iOS, assigns the same variants as the C# code, runs inside Unity on Android for all three Unity versions and on iOS for 6000.6, and drives load → show → close in plain native Android and iOS apps. That is the core claim behind option B over option C.
- **The thin profile is small where it counts.** On iOS the core adds 1.08 MB stripped in the Unity 6000.3 sample (budget 1.5 MB). On Android the pre-shrunk core adds 29–32 KB on Unity 2022.3 and 6000.3 whether or not the game minifies.
- **Toolchain issues were real but fixable**, each found by the prototype rather than in production:
  - Kotlin 2.4 metadata is unreadable for D8/R8 up to build-tools 36 → build with `languageVersion`/`apiVersion` 2.2 and kotlin-stdlib 2.2.21 (0 warnings after).
  - Kotlin/Native defaults to iOS 15.0 → overridden to 12.0.
  - Unity 6 already pulls kotlin-stdlib 1.7.10 via androidx.core → a bundled stdlib jar clashes; a Gradle dependency works, and the pre-shrunk core (stdlib parts renamed into our package) removes the dependency altogether.
  - iOS 27 requires the scene lifecycle: native hosts need a `SceneDelegate`; Unity 2022.3's player traps at launch on iOS 27 (a Unity issue, not ours).
  - Android namespace clash with the existing `gdpromo.aar` → core uses `com.gamedistrict.promo.core`.

## 5. Open points and blockers
1. **Android size on Unity 2022.3 without minification: over budget with the plain core, solved by a pre-shrunk core (follow-up to criterion 2, which passed).** The Unity 2022.3.62f2 sample ships no kotlin-stdlib, so the plain core adds **+687 KB without minify** and +63 KB with R8 ([android-size-unity-2022.3-20261216-144148](../../../spikes/2026-12-kmp-core/evidence/android-size-unity-2022.3-20261216-144148.md)). Ways out:
   - (a) Require minification for Unity 2022.3 and check it at build time. Not tried.
   - (b) **Pre-shrunk core, spiked 2026-12-16:** R8 at library build over core + kotlin-stdlib, keep `UnityBridge`'s public statics, rename the rest into `com.gamedistrict.promo.z`. 182 KB AAR, no stdlib dependency, nothing outside our package. Added size **+32 KB (2022.3) / +31 KB (6000.3) without minify, +30 / +29 KB with R8** ([android-size-shrunk-unity-2022.3-20261216-145119](../../../spikes/2026-12-kmp-core/evidence/android-size-shrunk-unity-2022.3-20261216-145119.md), [android-size-shrunk-unity-6000.3-20261216-145521](../../../spikes/2026-12-kmp-core/evidence/android-size-shrunk-unity-6000.3-20261216-145521.md)); all four APKs run on the emulator and get live state ([android-shrunk-core-emulator-runs-20261216-151049](../../../spikes/2026-12-kmp-core/evidence/android-shrunk-core-emulator-runs-20261216-151049.md)). Costs: no usable Kotlin API in that AAR (fine for Unity, which uses JNI; a native Android SDK would ship the plain AAR with a stdlib dependency instead), we carry and update the stdlib parts we use, and crash stacks need our R8 mapping (criterion 10).
   - (c) Accept and document the cost. Not needed if (b) is taken.
   Recommendation for the decider: (b) for the Unity package.
2. **Signing (criteria 1, 5, and the device part of 10).** No Apple signing identity on this Mac: no App Thinning report, no signed device archive, no device crash report. Needs the owner's developer identity on this Mac.
3. **Older iOS runtimes (criteria 4, 5).** Only iOS 27.3 is installed: the iOS 12.0 build is not shown to load, and the Unity 2022.3 iOS app cannot launch at all on iOS 27 ([unity-2022.3-ios-sim-run-blocked-20261216-152822](../../../spikes/2026-12-kmp-core/evidence/unity-2022.3-ios-sim-run-blocked-20261216-152822.md)). Needs an iOS 15–18 simulator runtime installed in Xcode, or an older device.
4. **MAX conflicts (criterion 7).** Needs the owner's OK to download the AppLovin MAX SDK.
5. **Decider calls (criteria 3, 9, 10):** confirm B1 without measuring B2; review the Swift facade; accept the crash-readability deviation or ask for a throw inside Kotlin.

## 6. Recommendation (for the decider)
**Go with B1 is the likely outcome; the evidence that remains is environment-bound, not design-bound.** Everything that could be measured on this Mac without signing, older iOS runtimes or the MAX SDK has been measured, and nothing argues for option C. Under the rule "go only if all Musts pass", a decision now would still be taken with #1, #4, #5 and #7 open.

Two ways forward, for the decider:
1. **Finish the spike first (recommended if the inputs can be had by 2026-12-30):** provide a signing identity (#1, #5, #10 device), install an older iOS simulator runtime (#4, #5 on 2022.3), allow the MAX download (#7), review the facade (#9). Each is a short run with the scripts already in `native/tools/`.
2. **Decide go now with the open items stated as risks:** iOS size measured only as stripped binary delta (1.08 MB of 1.5 MB), iOS 12–26 loading unproven, signed archive and privacy manifest unproven, MAX conflicts unknown. Track each as a Phase 6 test item.

Done on 2026-12-16: criterion 2 (agreed method), Unity 2022.3 builds after Rosetta, the 2022.3 size problem and its pre-shrunk fix, C# golden values (#8), Android and iOS native hosts with show/close (#11), Android retrace and iOS dSYM symbolication (#10), IL2CPP + R8 checks (#6).

## 7. Consequences
- **If go (B1):** ADR-0001 is confirmed with these amendments: the Unity package ships a pre-shrunk core AAR with the stdlib parts renamed in (no stdlib dependency, no EDM4U entry for it); a native Android SDK ships the plain AAR with a kotlin-stdlib dependency; common JSON reader instead of platform parsers; ports defined in `:domain`; metadata level 2.2 and stdlib 2.2.21; core namespace `com.gamedistrict.promo.core`. Design sections 3–11 proceed on this basis; the prototype merges into `feature/kmp-core-sdk` as a starting point, not as production code.
- **If no-go (C):** the conformance fixtures and the ported Kotlin logic remain useful for the Android core; an iOS Swift core is written against the same fixtures; size criteria are re-measured for C.
- **Either way:** the Unity bridge protocol (state JSON v1) and the `GDPROMO_KMP` backend switch become inputs to ADR-0005 and ADR-0008.

## 8. Decision
**2026-12-16, Ahmad Bilal: Go with option B1 (thin KMP core), deciding now with the open items stated as risks** (§6, way 2).

- **Rests on:** the evidence in §3 and the [spike report](../../../spikes/2026-12-kmp-core/spike.md): Android size +29–32 KB with the pre-shrunk AAR on Unity 2022.3 and 6000.3; iOS +1.08 MB stripped on Unity 6000.3; builds on all three Unity versions; IL2CPP + R8 clean; 201 KMP tests and 71 C# tests green; native hosts on both platforms; crash frames mapped to Kotlin lines.
- **Criterion #3:** B1 is confirmed without building B2.
- **Criterion #9:** the Swift facade (`native/ios/GDPromo/GDPromo.swift`) is reviewed and accepted by the decider.
- **Criterion #10:** the deviation is accepted. The spike's exception was thrown in the host callback, not inside the core; the core's frames still mapped to Kotlin file and line on both platforms.
- **Risks carried into Phase 6 (each becomes a test item):**
  | Criterion | Risk | Closes when |
  |---|---|---|
  | #1 | iOS size known only as a stripped-binary delta, not an App Thinning report | Signed build available |
  | #4 | Loading on iOS 12–26 unproven (only the iOS 27 simulator here) | Older runtime or device available |
  | #5 | Signed archive, privacy manifest and the Unity 2022.3 iOS run unproven | Signing + older runtime |
  | #7 | AppLovin MAX dependency conflicts unknown | MAX download allowed |
- **Consequences applied:** ADR-0001 accepted with the §7 amendments; design 03-design.md v0.2 proceeds on B1.
