# ADR-0002: KMP core go/no-go

**Status:** Proposed (2026-12-16). Not decided: 1 of 11 Must criteria has passed (see §3).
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
| 3 | Profile choice | B2 not built. | Not measured | — |
| 4 | iOS 12.0 target | Framework `minos 12.0`; links at 12.0 with no warnings; Swift facade type-checks for iOS 12.0. No runtime older than iOS 27.3 installed, so loading on 12–26 is unproven. | Partial | [ios-size-and-min-version-20261216-131056](../../../spikes/2026-12-kmp-core/evidence/ios-size-and-min-version-20261216-131056.md) |
| 5 | Unity iOS build | 6000.6.11f1 and 6000.3.6f1: Xcode project with framework and bridge compiles for the simulator; 6000.6 app runs and receives live state. 2022.3.62f2 (Rosetta now installed): simulator build succeeds, not run. No signed device archive. | Partial | [unity-6000.6-device-runs-20261216-131209](../../../spikes/2026-12-kmp-core/evidence/unity-6000.6-device-runs-20261216-131209.md) · [unity-6000.3-builds-20261216-133352](../../../spikes/2026-12-kmp-core/evidence/unity-6000.3-builds-20261216-133352.md) · [unity-2022.3-builds-20261216-143629](../../../spikes/2026-12-kmp-core/evidence/unity-2022.3-builds-20261216-143629.md) |
| 6 | Unity Android build | 6000.6 and 6000.3: APK builds; 6000.6 runs on an arm64 emulator with live state. 6000.3 IL2CPP + R8 build (AGP 8.10.0) succeeds with 0 duplicate-class or Kotlin-metadata messages (in the size run). 2022.3.62f2 (AGP 7.4.2): APK builds with and without IL2CPP + R8, 0 duplicate/metadata messages. 2022.3 and 6000.3 APKs with the pre-shrunk core run on an arm64 emulator with live state, minify on and off. No physical device. | Partial | [unity-6000.6-device-runs-20261216-131209](../../../spikes/2026-12-kmp-core/evidence/unity-6000.6-device-runs-20261216-131209.md) · [unity-6000.3-builds-20261216-133352](../../../spikes/2026-12-kmp-core/evidence/unity-6000.3-builds-20261216-133352.md) · [unity-2022.3-builds-20261216-143629](../../../spikes/2026-12-kmp-core/evidence/unity-2022.3-builds-20261216-143629.md) · [android-size-unity-2022.3-20261216-144148](../../../spikes/2026-12-kmp-core/evidence/android-size-unity-2022.3-20261216-144148.md) · [android-shrunk-core-emulator-runs-20261216-151049](../../../spikes/2026-12-kmp-core/evidence/android-shrunk-core-emulator-runs-20261216-151049.md) |
| 7 | MAX dependency conflicts | MAX SDK download not allowed. | Not measured | — |
| 8 | Conformance | 146 test runs, 0 failed (47 common tests × JVM, Android unit runner, iOS simulator + 5 socket tests). FNV-1a golden values not cross-checked against the C# code in Unity. | Partial | [tests-all-runtimes-20261216-131009](../../../spikes/2026-12-kmp-core/evidence/tests-all-runtimes-20261216-131009.md) |
| 9 | Swift API quality | Hand-written facade, used by a Swift host that never sees Kotlin names. Reviewer approval owed. | Awaiting review | [ios-hosts-on-simulator-20261216-131109](../../../spikes/2026-12-kmp-core/evidence/ios-hosts-on-simulator-20261216-131109.md) |
| 10 | Crash readability | — | Not measured | — |
| 11 | Non-Unity host | iOS ObjC and Swift hosts run on the simulator against a local server. Android host not run. Show/close not built. | Partial | [ios-hosts-on-simulator-20261216-131109](../../../spikes/2026-12-kmp-core/evidence/ios-hosts-on-simulator-20261216-131109.md) |
| 12–15 | Shoulds (container, init time, main-thread time, build time) | — | Not measured | — |

**Tally:** Musts passed 1 of 11 (#2); partial or indicative 6; not measured 4 (3, 7, 10, plus the Android host and device parts of 11).

## 4. What the evidence does show
- **One codebase runs everywhere it was tried.** The same Kotlin logic passes the same tests on JVM, Android and iOS, and runs inside Unity 6000.6 on both platforms through thin bridges (C# → `UnityBridge` / `.mm` → core → platform HTTP → `UnitySendMessage`). That is the core claim behind option B over option C.
- **The thin profile is small where it counts.** On iOS the core adds 1.08 MB stripped in the Unity 6000.3 sample (budget 1.5 MB). On Android the pre-shrunk core adds 29–32 KB on Unity 2022.3 and 6000.3 whether or not the game minifies.
- **Toolchain issues were real but fixable**, each found by the prototype rather than in production:
  - Kotlin 2.4 metadata is unreadable for D8/R8 up to build-tools 36 → build with `languageVersion`/`apiVersion` 2.2 and kotlin-stdlib 2.2.21 (0 warnings after).
  - Kotlin/Native defaults to iOS 15.0 → overridden to 12.0.
  - Unity 6 already pulls kotlin-stdlib 1.7.10 via androidx.core → the core's stdlib must be a Gradle dependency (duplicate classes otherwise).
  - Android namespace clash with the existing `gdpromo.aar` → core uses `com.gamedistrict.promo.core`.

## 5. What blocks a decision
1. **Android size on Unity 2022.3 without minification: over budget with the plain core, solved by a pre-shrunk core (follow-up to criterion 2, which passed).** The Unity 2022.3.62f2 sample ships no kotlin-stdlib, so the plain core adds **+687 KB without minify** and +63 KB with R8 ([android-size-unity-2022.3-20261216-144148](../../../spikes/2026-12-kmp-core/evidence/android-size-unity-2022.3-20261216-144148.md)). Ways out:
   - (a) Require minification for Unity 2022.3 and check it at build time. Not tried.
   - (b) **Pre-shrunk core, spiked 2026-12-16:** R8 at library build over core + kotlin-stdlib, keep `UnityBridge`'s public statics, rename the rest into `com.gamedistrict.promo.z`. 182 KB AAR, no stdlib dependency, nothing outside our package. Added size **+32 KB (2022.3) / +31 KB (6000.3) without minify, +30 / +29 KB with R8** ([android-size-shrunk-unity-2022.3-20261216-145119](../../../spikes/2026-12-kmp-core/evidence/android-size-shrunk-unity-2022.3-20261216-145119.md), [android-size-shrunk-unity-6000.3-20261216-145521](../../../spikes/2026-12-kmp-core/evidence/android-size-shrunk-unity-6000.3-20261216-145521.md)); all four APKs run on the emulator and get live state ([android-shrunk-core-emulator-runs-20261216-151049](../../../spikes/2026-12-kmp-core/evidence/android-shrunk-core-emulator-runs-20261216-151049.md)). Costs: no usable Kotlin API in that AAR (fine for Unity, which uses JNI; a native Android SDK would ship the plain AAR with a stdlib dependency instead), we carry and update the stdlib parts we use, and crash stacks need our R8 mapping (criterion 10).
   - (c) Accept and document the cost. Not needed if (b) is taken.
   Recommendation for the decider: (b) for the Unity package.
2. **Unity 2022.3 builds on both platforms and runs on the Android emulator (criteria 5, 6).** Rosetta was installed on 2026-12-16; Android and iOS (simulator) builds succeed. IL2CPP + R8 Android build also succeeds (AGP 7.4.2, 0 metadata messages). Android APKs with the pre-shrunk core also run on the emulator. Still owed: a physical device, and an iOS run on 2022.3.
3. **iOS 12 runtime not shown (criterion 4).** Needs a device on iOS 12–14 or an older simulator runtime.
4. **Not yet measured:** B2 (3), MAX conflicts (7), crash readability (10), Android non-Unity host and show/close (11), the device archive (5).

## 6. Recommendation (for the decider)
**Continue the spike to the time box (2026-12-30) toward a B1 go; do not decide now.** Nothing measured so far argues for option C, and the problems found had fixes. But the rule is "go only if all Musts pass": criterion 2 now passes, ten Musts are still open.

To reach a decision by 2026-12-30, in this order:
1. ~~Measure criterion 2 the agreed way~~: done 2026-12-16, passes (+37 KB with R8, +128 KB without).
2. ~~Install Rosetta and build on 2022.3.62f2~~: done 2026-12-16, both platforms build. IL2CPP + R8 build and the size matrix also done (§5 item 1). Run on the emulator also done with the pre-shrunk core.
3. iOS App Thinning report on the Unity sample (criterion 1), signed device archive (5), crash symbolication and retrace (10).
4. Android non-Unity host; container stub for show/close (11).
5. Swift facade review (9); C# cross-check of FNV-1a golden values (8).
6. Build B2 only if B1 fails a size criterion (3); otherwise record B2 as not needed.
7. MAX conflicts (7) once the download is allowed, or record the risk if the decision is taken without it.

If the time box ends with Musts still open, the spike rules say to report what is known and either decide with that risk stated here or propose a short extension. Neither is assumed.

## 7. Consequences
- **If go (B1):** ADR-0001 is confirmed with these amendments: the Unity package ships a pre-shrunk core AAR with the stdlib parts renamed in (no stdlib dependency, no EDM4U entry for it); a native Android SDK ships the plain AAR with a kotlin-stdlib dependency; common JSON reader instead of platform parsers; ports defined in `:domain`; metadata level 2.2 and stdlib 2.2.21; core namespace `com.gamedistrict.promo.core`. Design sections 3–11 proceed on this basis; the prototype merges into `feature/kmp-core-sdk` as a starting point, not as production code.
- **If no-go (C):** the conformance fixtures and the ported Kotlin logic remain useful for the Android core; an iOS Swift core is written against the same fixtures; size criteria are re-measured for C.
- **Either way:** the Unity bridge protocol (state JSON v1) and the `GDPROMO_KMP` backend switch become inputs to ADR-0005 and ADR-0008.

## 8. Decision
Pending: to be filled by the decider with the outcome, date and the evidence it rests on.
