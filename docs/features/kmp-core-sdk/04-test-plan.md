# KMP core for the GDPromo SDK — Test Plan
**Version:** 1.0 · **Date:** 2026-12-16 · **Traces to:** [02-srs.md](02-srs.md) v1.0, [03-design.md](03-design.md) v1.0 · **Status:** Active

## 1. Approach
- Logic is tested where it lives (design §2): almost all of it in Kotlin `commonTest`, which runs on JVM, Android host and iOS simulator, so one test covers both platforms.
- Shells (Android Dialog, iOS ObjC++), the Unity facade and the server get their own tests at their layer; full flows are checked on the emulator and simulator.
- No sleeps: virtual time through `ManualQueue`. One behavior per test; names describe the behavior.
- The `contracts/` fixtures are inputs for Kotlin and C# conformance tests (NFR-15).
- Every bug found later gets a regression test first.

## 2. Test seams
| Seam (port) | Fake in tests | Used by |
|---|---|---|
| `HttpClient` | `FakeHttp`: records requests, replies on demand | S1–S3 |
| `MainQueue` (scheduling + monotonic clock) | `ManualQueue`: virtual time | all common tests |
| `WorkQueue` | runs inline | S2, S3 |
| `KeyValueStore` | in-memory map | S1, S2 |
| `FileStore` | in-memory files with injectable crash points | S2, S3 |
| `InstalledApps` | settable set | S1 |
| `StoreLauncher` | records items, completes on demand | S1, S2 |
| `ImageProbe` | returns configured sizes / failures | S3 |
| `GDPromoListener`, `GDPromoRenderer` | record messages and show/dismiss calls | S1 |
| Wall clock, random | lambdas | S1, S2 |
| Unity `INativeCore` (C#) | fake that replays `contracts/fixtures/valid/bridge-*.json` | S6 |
| `ConsentProvider`, `MeasurementHook` | test doubles | S8 |

## 3. Slices
| Slice | Demo-able result | Layer | Test command |
|---|---|---|---|
| S1 Engine | Core decides icon, full-screen open/close, kill switch, sessions, caps, hold-out, server decision, schema version, identity and rollback messages; envelope v1 | Kotlin common | `./gradlew :sdk:allTests :domain:allTests :data:allTests` |
| S2 Events | Durable append log, sender with retry/drop rules, de-dup, pause on kill switch, v0.1 import | Kotlin common | same |
| S3 Images | Disk image store, 20 MB LRU, size rules, prefetch, `icon_path` in state | Kotlin common + actuals | same |
| S4 Android shell | Dialog container, store launcher, lifecycle, Unity bridge v1 on the emulator | Kotlin Android | `:sdk:testDebugUnitTest` + emulator run |
| S5 iOS shell | ObjC++ container, store sheet, bridge v1 on the simulator | ObjC++ + Kotlin iOS | `:sdk:iosSimulatorArm64Test` + simulator run |
| S6 Unity | `IPromoBackend`, KMP backend on `OnCoreMessage`, settings asset, manifest/plist generation, identity mirror, rollback | C# | Unity EditMode tests |
| S7 Server | Fake server accepts FR-80 fields, `holdout` events, new modes | Python | `python3 -m unittest test_fake_server` |
| S8 Extension paths | Test-only format, renderer, consent, signal and measurement doubles | Kotlin common | same as S1 |
| S9 Build & size | Pre-shrunk AAR + xcframework staged, size re-measured, dependency report, build matrix | Build | `native/tools/unity/*.sh` |
| Phase 6 | Device, performance, accessibility, signed builds | Device | manual + scripts |

## 4. Test cases
Given/When/Then is the SRS acceptance criterion, checked at the named layer. 133 test cases for 99 requirements.

| TC | Req | Layer | Level | Slice | Given / When / Then |
|---|---|---|---|---|---|
| TC-001 | FR-01 | C# | unit | S6 | Given a game compiled against v0.1, when it is rebuilt against the new package, then it compiles and runs without code changes. |
| TC-002 | FR-02 | Kotlin common | unit | S1 | Given a server that answers after 3 s, when `Init` and `SetLevel` are called, then each returns in < 100 ms and frames keep advancing. |
| TC-003 | FR-02 | C# | unit | S6 | Given a server that answers after 3 s, when `Init` and `SetLevel` are called, then each returns in < 100 ms and frames keep advancing. |
| TC-004 | FR-03 | Kotlin common | unit | S1 | Given any failure inside the SDK, when the game calls the API, then no exception reaches the caller; given a throwing `OnPromoOpened` handler, then other handlers still run. |
| TC-005 | FR-03 | C# | unit | S6 | Given any failure inside the SDK, when the game calls the API, then no exception reaches the caller; given a throwing `OnPromoOpened` handler, then other handlers still run. |
| TC-006 | FR-04 | Kotlin common | unit | S1 | Given `ftp://x`, `""`, `null` or `not a url`, when `Init` is called, then no request is sent and nothing throws. |
| TC-007 | FR-05 | Kotlin common | unit | S1 | Given `Init(k,u1)` then `Init(k,u2)`, then the next request goes to u2 and a late answer from u1 is discarded. |
| TC-008 | FR-06 | Kotlin common | unit | S1 | Given `SetLevel(4)` then `Init`, then the first request carries `level: 4`. |
| TC-009 | FR-07 | Kotlin common | unit | S1 | Given a promo opens and closes, then each event fires once, and the handler runs on the main thread (assert thread id). |
| TC-010 | FR-07 | C# | unit | S6 | Given a promo opens and closes, then each event fires once, and the handler runs on the main thread (assert thread id). |
| TC-011 | FR-10 | Kotlin common | unit | S1 | Given `refresh_seconds: 60`, then requests are sent at init and about every 60 s (virtual time). |
| TC-012 | FR-11 | Kotlin common | unit | S1 | Given init with key `k`, then the body has the four fields with correct values. |
| TC-013 | FR-12 | Kotlin common | unit | S1 | Given the SDK is restarted, then `player` is unchanged; it matches the UUID format. |
| TC-014 | FR-12 | C# | unit | S6 | Given the SDK is restarted, then `player` is unchanged; it matches the UUID format. |
| TC-015 | FR-13 | Kotlin common | unit | S1 | Given `com.example.game1` is installed and in the game's list, then `installed` contains it; a package not in the list is never queried. |
| TC-016 | FR-13 | Kotlin Android | unit/emulator | S4 | Given `com.example.game1` is installed and in the game's list, then `installed` contains it; a package not in the list is never queried. |
| TC-017 | FR-13 | ObjC++ | simulator | S5 | Given `com.example.game1` is installed and in the game's list, then `installed` contains it; a package not in the list is never queried. |
| TC-018 | FR-14 | Kotlin common | unit | S1 | Given a server that answers after 10 s, then the request is abandoned at 5 s ± 0.5 s and counts as `timeout`. |
| TC-019 | FR-15 | Kotlin common | unit | S1 | Given a 300 KB body, then the answer is rejected and no promo shows. |
| TC-020 | FR-16 | Kotlin common | unit | S1 | Given the first answer is held 3 s and the watchdog is set to 1 s, then a new fetch starts and the late answer starts no extra fetch. |
| TC-021 | FR-20 | Kotlin common | unit | S1 | Given each of `""`, `[]`, `null`, cut-off JSON, HTML, then rejected. |
| TC-022 | FR-21 | Kotlin common | unit | S1 | Given extra top-level and nested fields, then parsing succeeds and values are unchanged. |
| TC-023 | FR-22 | Kotlin common | unit | S1 | Given an answer with no `config` and no timing fields, then these defaults apply. |
| TC-024 | FR-23 | Kotlin common | unit | S1 | Given `refresh_seconds: 1` and a cap of 10 000, then 30 and 100 are used. |
| TC-025 | FR-24 | Kotlin common | unit | S1 | Given items with a bad package, no icon, only a video creative, `http://evil/x` store URL, then the first three are dropped and the fourth keeps no store URL. |
| TC-026 | FR-25 | Kotlin common | unit | S1 | Given 25 valid items, then the first 20 remain in order. |
| TC-027 | FR-26 | Kotlin common | unit | S1 | Given `com.example.game2` → valid; `com..x`, `1com.x`, `com`, `com.ex-ample` → invalid. |
| TC-028 | FR-27 | Kotlin common | unit | S1 | Given that answer, then no promo is eligible. |
| TC-029 | FR-28 | Kotlin common | unit | S1 | Given `"middle"`, then top-right. |
| TC-030 | FR-30 | Kotlin common | unit | S1 | Given each condition false in turn, then no icon. |
| TC-031 | FR-31 | Kotlin common | unit | S1 | Given items A (installed) and B, then B is shown. |
| TC-032 | FR-32 | Kotlin common | unit | S1 | Given an answer with a server-chosen variant, then the server's variant is used and stored. |
| TC-033 | FR-36 | Kotlin common | unit | S1 | Given item B shown, when B is installed while the game runs and the player taps the icon, then B's promo does not open and the next non-installed item (or no icon) is used. |
| TC-034 | FR-37 | Kotlin common | unit | S1 | Given the host `com.example.game2` and an item for `com.example.game2`, then that item is never shown. |
| TC-035 | FR-33 | Kotlin common | unit | S3 | Given an eligible icon with position `top_left`, then the icon appears top-left inside the safe area. |
| TC-036 | FR-33 | C# | unit | S6 | Given an eligible icon with position `top_left`, then the icon appears top-left inside the safe area. |
| TC-037 | FR-34 | Kotlin common | unit | S1 | Given an eligible icon, when tapped, then the full-screen promo opens. |
| TC-038 | FR-35 | Kotlin common | unit | S3 | Given a visible icon, when the kill switch or `show:false` arrives, then it is removed by the next frame after the answer is applied. |
| TC-039 | FR-35 | C# | unit | S6 | Given a visible icon, when the kill switch or `show:false` arrives, then it is removed by the next frame after the answer is applied. |
| TC-040 | FR-40 | Kotlin common | unit | S1 | Given the icon is tapped, then a native view covers the screen and taps do not reach the game. |
| TC-041 | FR-40 | Kotlin Android | emulator | S4 | Given the icon is tapped, then a native view covers the screen and taps do not reach the game. |
| TC-042 | FR-40 | ObjC++ | simulator | S5 | Given the icon is tapped, then a native view covers the screen and taps do not reach the game. |
| TC-043 | FR-41 | Kotlin common | unit | S1 | Given a 16:9 creative on a portrait phone, then the full image is visible with its aspect ratio intact. |
| TC-044 | FR-41 | Kotlin Android | emulator | S4 | Given a 16:9 creative on a portrait phone, then the full image is visible with its aspect ratio intact. |
| TC-045 | FR-41 | ObjC++ | simulator | S5 | Given a 16:9 creative on a portrait phone, then the full image is visible with its aspect ratio intact. |
| TC-046 | FR-42 | Kotlin common | unit | S1 | Visual check against the hi-fi layout. |
| TC-047 | FR-42 | Kotlin Android | emulator | S4 | Visual check against the hi-fi layout. |
| TC-048 | FR-42 | ObjC++ | simulator | S5 | Visual check against the hi-fi layout. |
| TC-049 | FR-43 | Kotlin common | unit | S1 | Given `close_delay_seconds: 2`, then Close does nothing at 1 s and closes at 2 s. |
| TC-050 | FR-44 | Kotlin common | unit | S1 | Given a rotation while open, then the promo stays open, countdown continues, no second `seen`. |
| TC-051 | FR-44 | Kotlin Android | emulator | S4 | Given a rotation while open, then the promo stays open, countdown continues, no second `seen`. |
| TC-052 | FR-44 | ObjC++ | simulator | S5 | Given a rotation while open, then the promo stays open, countdown continues, no second `seen`. |
| TC-053 | FR-38 | Kotlin Android | emulator | S4 | Given an Arabic or Hebrew device locale, then Close is on the opposite side to the left-to-right layout and the image is unchanged. |
| TC-054 | FR-38 | ObjC++ | simulator | S5 | Given an Arabic or Hebrew device locale, then Close is on the opposite side to the left-to-right layout and the image is unchanged. |
| TC-055 | FR-39 | Kotlin common | unit | S1 | Given another view controller on screen, then the promo appears above it; given one being dismissed, then nothing opens and the icon remains. |
| TC-056 | FR-39 | ObjC++ | simulator | S5 | Given another view controller on screen, then the promo appears above it; given one being dismissed, then nothing opens and the icon remains. |
| TC-057 | FR-45 | Kotlin common | unit | S1 | Given an open promo, when the player presses Home and returns after 5 s, then the game is shown, one `closed` event, one `OnPromoClosed`; given the notification shade is pulled down, then the promo stays open. |
| TC-058 | FR-45 | Kotlin Android | emulator | S4 | Given an open promo, when the player presses Home and returns after 5 s, then the game is shown, one `closed` event, one `OnPromoClosed`; given the notification shade is pulled down, then the promo stays open. |
| TC-059 | FR-45 | ObjC++ | simulator | S5 | Given an open promo, when the player presses Home and returns after 5 s, then the game is shown, one `closed` event, one `OnPromoClosed`; given the notification shade is pulled down, then the promo stays open. |
| TC-060 | FR-46 | Kotlin common | unit | S1 | Integration guide states it; device test confirms it. |
| TC-061 | FR-46 | Kotlin Android | emulator | S4 | Integration guide states it; device test confirms it. |
| TC-062 | FR-46 | ObjC++ | simulator | S5 | Integration guide states it; device test confirms it. |
| TC-063 | FR-47 | Kotlin common | unit | S1 | Given cap 1, when one promo has been opened and closed, then the icon is gone for the session. |
| TC-064 | FR-50 | Kotlin common | unit | S2 | Given Install, then `tapped` is queued and the store launcher is asked for that item. |
| TC-065 | FR-51 | Kotlin common | unit | S1 | Given no Play app, then the browser opens `https://play.google.com/store/apps/details?id=<pkg>`. |
| TC-066 | FR-51 | Kotlin Android | unit/emulator | S4 | Given no Play app, then the browser opens `https://play.google.com/store/apps/details?id=<pkg>`. |
| TC-067 | FR-52 | Kotlin common | unit | S1 | Given a sheet, then the promo closes only after Done. |
| TC-068 | FR-52 | ObjC++ | simulator | S5 | Given a sheet, then the promo closes only after Done. |
| TC-069 | FR-53 | Kotlin common | unit | S1 | Given an invalid package, then the result is "failed", the promo closes, no exception. |
| TC-070 | FR-53 | Kotlin Android | unit/emulator | S4 | Given an invalid package, then the result is "failed", the promo closes, no exception. |
| TC-071 | FR-54 | C# | Editor build test | S6 | Given a list of 3 games, then the merged manifest has 3 `<queries>` packages and Info.plist 3 schemes; given 51 schemes, then the build fails with a clear message. |
| TC-072 | FR-55 | Kotlin common | unit | S1 | Background 29 min → same session; 31 min → new session, cap reset, new request. |
| TC-073 | FR-56 | Kotlin common | unit | S1 | Golden vectors from the C# implementation match bit-for-bit; 20 000 ids split within ±2 % of weights. |
| TC-074 | FR-57 | Kotlin common | unit | S1 | Per TC-EM-14 to TC-EM-17. |
| TC-075 | FR-58 | Kotlin common | unit | S1 | Per TC-EM-09, TC-EM-10. |
| TC-076 | FR-48 | Kotlin common | unit | S1 | Promo open, answer with `enabled:false` → container closes, `OnPromoClosed` once; queued events not sent. |
| TC-077 | FR-49 | Kotlin common | unit | S1 | Per TC-PM-23. |
| TC-078 | FR-60 | Kotlin common | unit | S1 | Delays grow and are capped; each within ±20 % of nominal. |
| TC-079 | FR-61 | Kotlin common | unit | S1 | Good answer, then server down for 3 refreshes → icon still shown; server back with `enabled:false` → icon hidden on that answer; answer older than the maximum age → no promo. |
| TC-080 | FR-62 | Kotlin common | unit | S1 | Good answer cached, app killed, relaunched offline → icon shows when eligible; network returns with changed settings → new settings applied after the next fetch; with `enabled:false` → icon hidden, open promo closed. |
| TC-081 | FR-63 | Kotlin common | unit | S3 | Given a 404 icon, then no icon and one `error` event with the item id. |
| TC-082 | FR-64 | Kotlin common | unit | S3 | Given a full cache, when a new image is stored, then the oldest unused file is removed; a corrupt file is re-downloaded. |
| TC-083 | FR-65 | Kotlin common | unit | S2 | Every event has all fields; `event_id` unique; `ts` within 5 s of creation, in Unix seconds. |
| TC-084 | FR-66 | Kotlin common | unit | S2 | Per TC-PM-20, TC-PM-21. |
| TC-085 | FR-67 | Kotlin common | unit | S2 | Per TC-EM-31–36, TC-PM-32–37. |
| TC-086 | FR-68 | Kotlin common | unit | S2 | Kill the process between temp write and replace → on restart all previously stored events are present. |
| TC-087 | FR-69 | Kotlin common | unit | S2 | Per TC-EM-28, TC-PM-24–26. |
| TC-088 | FR-69a | Kotlin common | unit | S2 | Main-thread time per event < 0.5 ms on the reference device (NFR-03). |
| TC-089 | FR-70 | Kotlin common | unit | S2 | Given values written by v0.1, when the KMP backend starts, then requests use the same player id and events the same variant. |
| TC-090 | FR-70 | C# | unit | S6 | Given values written by v0.1, when the KMP backend starts, then requests use the same player id and events the same variant. |
| TC-091 | FR-71 | Kotlin common | unit | S2 | Given 3 queued v0.1 events, then 3 events with the same ids reach the server once. |
| TC-092 | FR-71 | C# | unit | S6 | Given 3 queued v0.1 events, then 3 events with the same ids reach the server once. |
| TC-093 | FR-72 | Kotlin common | unit | S1 | KMP backend used, then C# selected, then KMP again → the same `player` in every request and the same variant in every event. |
| TC-094 | FR-72 | C# | unit | S6 | KMP backend used, then C# selected, then KMP again → the same `player` in every request and the same variant in every event. |
| TC-095 | FR-73 | C# | unit | S6 | Given the setting, then the selected backend runs; only one runs at a time. |
| TC-096 | FR-74 | Kotlin common | unit | S1 | Given the flag, then the next launch uses the C# backend with the same player id; flag removed → KMP backend on the launch after. |
| TC-097 | FR-74 | C# | unit | S6 | Given the flag, then the next launch uses the C# backend with the same player id; flag removed → KMP backend on the launch after. |
| TC-098 | FR-75 | C# | unit | S6 | Play mode with no device: icon appears for the sample server, tap shows the placeholder, callbacks fire. |
| TC-099 | FR-76 | C# | unit | S6 | Given verbose off, then only errors are logged. |
| TC-100 | FR-80 | Kotlin common | unit | S1 | Request body contains the four fields; server ignoring them changes nothing. |
| TC-101 | FR-80 | Server (Python) | unit | S7 | Request body contains the four fields; server ignoring them changes nothing. |
| TC-102 | FR-81 | Kotlin common | unit | S1 | Given `schema_version: 2` on a v1 client → no promo, one `bad_answer`. |
| TC-103 | FR-82 | Kotlin common | unit | S1 | Given `holdout: true`, then no icon, one `holdout` event per session. |
| TC-104 | FR-83 | Kotlin common | unit | S3 | Given an item, then only its provided URLs are requested; Install opens its store URL per FR-51/FR-52. |
| TC-105 | FR-84 | Kotlin common | unit | S1 | Given an item with only a `video` creative and one with `still`, then the `still` item is shown. |
| TC-106 | FR-90 | Kotlin common | unit | S8 | A test host (no Unity) loads and shows through the API and gets ready/failed/opened/closed callbacks. |
| TC-107 | FR-91 | Kotlin common | unit | S8 | A test format added in tests only registers and runs; existing tests unchanged. |
| TC-108 | FR-92 | Kotlin common | unit | S8 | A test renderer registered in a shell test is chosen for its creative type. |
| TC-109 | FR-93 | Kotlin common | unit | S8 | A test consent provider that denies → request has no fields beyond today's; one that allows → test signal included. |
| TC-110 | FR-94 | Kotlin common | unit | S8 | A test provider adds `session_count`; an undeclared key is dropped. |
| TC-111 | FR-95 | Kotlin common | unit | S8 | A test hook receives all three for one flow, in order, with the same ids. |
| TC-112 | FR-96 | Kotlin common | unit | S2 | A test event type is queued and sent by the existing pipeline. |
| TC-113 | NFR-01 | Build | measurement | S9 | Thinned install size of the sample app grows ≤ 1.5 MB (stretch ≤ 1.0 MB), arm64 |
| TC-114 | NFR-02 | Build | measurement | S9 | Release APK grows ≤ 300 KB after R8 (stretch ≤ 150 KB) |
| TC-115 | NFR-03 | Device | performance | Phase 6 | Game-facing calls return in < 100 ms (parity); SDK main-thread work ≤ 1 ms per frame on average and ≤ 4 ms worst frame (confirmed 2026-12-16) on the reference device |
| TC-116 | NFR-04 | Device | performance | Phase 6 | `Init` to first request sent ≤ current C# value + 10 % (baseline TBD, open question) |
| TC-117 | NFR-05 | Device | performance | Phase 6 | Peak SDK memory with a full-screen promo open ≤ 2 × decoded creative size + 5 MB (confirmed 2026-12-16) |
| TC-118 | NFR-06 | Kotlin common | unit | S3 | One promo request per refresh; request ≤ 2 KB; answer cap 256 KB; one image download per URL per cache lifetime |
| TC-119 | NFR-06 | Device | proxy capture | Phase 6 | One promo request per refresh; request ≤ 2 KB; answer cap 256 KB; one image download per URL per cache lifetime |
| TC-120 | NFR-07 | Build | dependency report | S9 | Only `kotlin-stdlib` at runtime on Android; one static Kotlin framework on iOS; no AndroidX |
| TC-121 | NFR-08 | Build | Unity build matrix | S9 | Supported Unity versions: **2022.3.62f2** (oldest) and **6000.3.6f1**; the sample project's 6000.6.11f1 stays in the build matrix as the development version. IL2CPP with Medium and High stripping works on each |
| TC-122 | NFR-09 | Build | Unity build matrix | S9 | **minSdk 25 (Android 7.1)**; compileSdk latest; Java 11 bytecode; the AAR builds and runs in each Unity version's Gradle/AGP (Unity 2022.3's older toolchain included); works with R8 full mode |
| TC-123 | NFR-10 | Device | simulator/device | Phase 6 | Min iOS **12.0** for Unity 2022.3.62f2 games and **15.0** for Unity 6000.3.6f1 games, so the iOS framework and Swift facade must run on **iOS 12.0**; arm64 device + arm64/x86_64 simulator |
| TC-124 | NFR-11 | Device | test pass | Phase 6 | Zero SDK crashes and ANRs in the device test pass; crash/ANR rate no higher than C# backend in pilot |
| TC-125 | NFR-12 | Kotlin common | unit | S1 | Every failure mode in UC-07 ends with the cached promo (FR-61, FR-62) or no promo, and no frame drops > NFR-03 |
| TC-126 | NFR-12 | Device | profiler | Phase 6 | Every failure mode in UC-07 ends with the cached promo (FR-61, FR-62) or no promo, and no frame drops > NFR-03 |
| TC-127 | NFR-13 | Review | code search + manifest | S9 | No device or advertising id collected; privacy manifest lists every API with a required reason; Play Data safety entries unchanged except as documented |
| TC-128 | NFR-14 | C# | compile test | S6 | v0.1 game code compiles unchanged; events from v0.1 accepted by the same server |
| TC-129 | NFR-14 | Server (Python) | unit | S7 | v0.1 game code compiles unchanged; events from v0.1 accepted by the same server |
| TC-130 | NFR-15 | Kotlin common | conformance | S1 | 100 % of the conformance fixtures and scenarios derived from the 138 current tests pass on common, Android and iOS |
| TC-131 | NFR-15 | C# | conformance | S6 | 100 % of the conformance fixtures and scenarios derived from the 138 current tests pass on common, Android and iOS |
| TC-132 | NFR-16 | Device | TalkBack/VoiceOver | Phase 6 | Close and Install have accessibility labels; touch targets ≥ 48 dp / 44 pt; text scales with system font size |
| TC-133 | NFR-17 | Build | Unity build matrix | S9 | No manual Gradle, manifest or Xcode edits for the game; Android and iOS builds succeed from a clean Unity project |

## 5. Edge cases (SRS §8)
| Edge | Covered by | Slice |
|---|---|---|
| X-1 | test cases of FR-70, FR-71 | S2/S6 |
| X-2 | test cases of FR-68 | S2 |
| X-3 | test cases of FR-73 | S6 |
| X-4 | test cases of FR-72, FR-74 | S1/S6 |
| X-5 | test cases of FR-56 | S1 (golden vectors incl. non-ASCII) |
| X-6 | test cases of FR-21–FR-24 | S1 (shared fixtures) |
| X-7 | test cases of FR-44, FR-07 | S4/S5 |
| X-8 | test cases of FR-81 | S1 |
| X-9 | test cases of FR-84 | S1 |
| X-10 | test cases of FR-82 | S1 |
| X-11 | test cases of NFR-09, NFR-10 | S9 / Phase 6 |
| X-12 | test cases of FR-61, FR-62 | S1 |

## 6. Not automated here (Phase 6)
NFR-03/04/05 (profiler, init time, memory), NFR-10 on old iOS, NFR-11 stability pass, NFR-16 accessibility, signed iOS builds (ADR-0002 risks #1, #4, #5) and MAX conflicts (#7). Each is a Phase 6 test item.
