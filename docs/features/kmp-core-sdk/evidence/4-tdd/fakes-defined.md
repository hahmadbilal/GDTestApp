Proof for: G4.3 (fakes for every port and third-party boundary defined)
Date: 2026-12-16   Commit/build: abc179d   Produced by: test-plan author, checked against the code at that commit
How to reproduce: `git show abc179d:native/sdk/src/commonTest/kotlin/com/gamedistrict/promo/TestFakes.kt` and 04-test-plan.md §2

| Boundary | Fake | Where | Status at abc179d |
|---|---|---|---|
| HTTP (`HttpClient`) | `FakeHttp` records requests, replies on demand | `TestFakes.kt` | in use (S1) |
| Main thread + monotonic clock (`MainQueue`) | `ManualQueue`, virtual time | `TestFakes.kt` | in use (S1) |
| Key-value storage (`KeyValueStore`) | `MemoryStore` | `TestFakes.kt` | in use (S1) |
| Installed check (`InstalledApps`) | lambda over a settable list | `GDPromoCoreTest.kt` | in use (S1) |
| Store (`StoreLauncher`, Play / App Store) | `FakeStore`, completes on demand | `TestFakes.kt` | in use (S1) |
| Host listener and native container (`GDPromoListener`, `GDPromoRenderer`) | `Recorder` | `TestFakes.kt` | in use (S1) |
| Wall clock, random | lambdas | `GDPromoCoreTest.kt` | in use (S1) |
| Disk (`FileStore`), background queue (`WorkQueue`), image size (`ImageProbe`) | in-memory files with crash points, inline queue, configured sizes | 04-test-plan.md §2 | defined; written with S2/S3 tests |
| Unity native core (C# `INativeCore`) | replays `contracts/fixtures/valid/bridge-*.json` | 04-test-plan.md §2 | defined; written with S6 tests |
| Third-party SDKs (MAX, MMPs, consent platforms) | none shipped; `ConsentProvider` / `MeasurementHook` test doubles | 04-test-plan.md §2 | defined; S8 |

No test talks to a real network, store, OS package manager or third-party SDK.
