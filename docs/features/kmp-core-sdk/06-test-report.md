# KMP core SDK: Test report (emulator and simulator pass)

**Build:** `feature/kmp-core-engine` at 68f6a35 (code), proofs at the commits named in each file. **Date:** 2026-12-16. **Tester:** local runs on the development Mac (Android emulator API 37, iOS 27 simulator).
**Scope agreed with the owner (2026-12-16):** everything that can run on an emulator or simulator now; real-device items stay open below.

## Summary: no-go for release yet, go for the device pass
- All automated suites pass: 472 KMP tests on JVM, Android unit and iOS simulator; 145 Unity EditMode tests; 38 fake-server tests.
- The Android native host passes 6 flows and 11 checks on the emulator. The Unity iOS shell (the plug-in's own `.mm` files, built for iOS 12.0) passes 3 flows and 6 checks on the simulator.
- An independent code review found 11 defects. All are fixed, with regression tests ([record](evidence/5-implementation/code-review-20261216.md)).
- Android size is within budget: the APK grows by 51–55 KB, against a budget of 300 KB and a stretch goal of 150 KB.
- iOS grows by 1.26 MB with symbols stripped (unsigned build): likely under the 1.5 MB budget, but over the 1.0 MB stretch goal.
- **Not yet shown:** iOS thinned size (needs a signed archive), real devices, the oldest OS versions, the Unity player on device, profiler numbers, and UAT. These block G6.

## Automated results
| Suite | Passed | Failed | Skipped | Proof |
|---|---|---|---|---|
| KMP: model, domain, data, sdk (JVM, Android unit debug and release, iOS simulator) | 472 | 0 | 0 | [green-all-kmp](evidence/5-implementation/green-all-kmp-20261216-183049.md) |
| Review-fix regression tests | all | 0 | 0 | [green-review-fixes](evidence/5-implementation/green-review-fixes-20261216-183157.md) |
| Unity EditMode, 6000.6.11f1 (backend selection, bridge v1, build-time game list, v0.1 suite) | 145 | 0 | 0 | [green-s6-unity-editmode](evidence/5-implementation/green-s6-unity-editmode-20261216-181333.md) |
| Fake server (hold-out, decisions, rollback, schema modes) | 38 | 0 | 0 | [green-s7-server](evidence/5-implementation/green-s7-server-20261216-174130.md) |
| Public API dump check | pass | | | [api-dump](evidence/5-implementation/api-dump-20261216-183336.md) |

## System flows on emulator and simulator
| Flow (SRS) | Android host, emulator API 37 | Unity iOS shell, simulator iOS 27 |
|---|---|---|
| Icon → full-screen opens, `opened` once (UC-02, FR-34) | PASS | PASS |
| Close ignored during countdown, then closes once (FR-43) | PASS | PASS |
| Back closes after countdown and never reaches the game (FR-43) | PASS | n/a (no back on iOS) |
| Home / app switch closes with `background` (FR-45) | PASS | PASS |
| Install → store, then closes with `install` (FR-50–FR-52) | PASS (Play intent) | PASS (App Store sheet, or `store_failed` on a simulator without the Store) |
| Kill switch while open closes with `kill_switch` (FR-48) | PASS | not scripted on iOS (covered by common tests) |
Proofs: [emulator](evidence/6-testing/emulator-android-host-flows-20261216-182626.md), [simulator](evidence/6-testing/simulator-ios-shell-flows-20261216-182857.md).

## Performance vs budget
| Metric | Baseline | This build | Budget | Status |
|---|---|---|---|---|
| NFR-02 Android APK growth, Unity 6000.3.6f1 IL2CPP ARM64, minify off / on | sample without the core | +54,588 / +51,032 bytes (download +54,809 / +49,646) | ≤ 300 KB (stretch ≤ 150 KB) | **Pass** ([proof](evidence/6-testing/size-android-unity6000.3-20261216-182626.md)) |
| NFR-01 iOS install growth, Unity 6000.3.6f1 arm64 Release, unsigned | sample without the core | +1,814,736 bytes as built; +1,262,064 bytes with symbols stripped (`strip -x`) | ≤ 1.5 MB thinned (stretch ≤ 1.0 MB) | **Likely pass, not proven**: the stripped growth is under 1.5 MB and over the stretch; the App Thinning report needs a signed archive (risk #1) ([proof](evidence/6-testing/size-ios-unity6000.3-20261216-183218.md)) |
| NFR-03 main-thread time, NFR-04 init time, NFR-05 memory | | not measured | see SRS | **Open**: profiler on the reference device; init baseline on the C# core still to be set |
| NFR-06 network | | request and answer caps covered by unit tests | see SRS | Partly shown; proxy capture open |

## Device matrix (open)
| Device / item | Needed for | Status |
|---|---|---|
| Android 7.1 (API 25) device or emulator image, plus the newest API | NFR-09 | Open; only API 37 run so far |
| iPhone on iOS 12 (Unity 2022.3 games) and iOS 15+ (Unity 6000.3 games) | NFR-10, risk #4 | Open; simulator iOS 27 only |
| Unity sample, IL2CPP, Android and iOS players with `Backend = Kmp`, on 2022.3.62f2 and 6000.3.6f1 | NFR-08 | Open; Android players build, device run not done |
| Signed iOS archive: privacy manifest, required-reason APIs (`clock_gettime_nsec_np` included), App Thinning | NFR-01, NFR-13, risk #5 | Open |
| AppLovin MAX in the same app (dependency conflicts) | risk #7 | Open; MAX download not approved |
| Audio on focus loss with the Android dialog (Unity mutes or not) | ADR-0003, spike #12 | Open |
| TalkBack / VoiceOver, text scaling, RTL | NFR-16 | Open; labels and 48 dp / 44 pt targets are in code; "Install" is English only |

## Requirement coverage
The test plan traces every FR, NFR and edge case to tests ([traceability](evidence/4-tdd/traceability-tests.md)). The automated and flow results above cover the common, Android-shell, iOS-shell, Unity and server rows. Device-only NFR rows (01, 03, 04, 05, 08–11, 13, 16) stay open until the device pass. The full per-requirement result matrix is filled then.

## Regression
The v0.1 C# suite runs inside the 145 Unity EditMode tests and stays green. The C# backend remains the default (`GDPromoSettings.Backend = CSharp`).

## UAT sign-off
| Stakeholder | Date | Result |
|---|---|---|
| Ahmad Bilal | | pending (after the device pass) |

## Open bugs
| ID | Severity | Title | Owner | Blocks release? |
|---|---|---|---|---|
| — | — | No open defects from this pass. The 11 review findings are fixed and tested. | | |
