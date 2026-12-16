# Code review record: Phase 5 (S1–S7)

**Date:** 2026-12-16  **Branch:** `feature/kmp-core-engine`  **Reviewed at:** ee6772d  **Fixed in:** b6a09bd (failing tests), 419c3b3 (fixes), 3300800 (stub build warning)
**Reviewer:** independent read-only review pass (correctness only). **Approval:** pending, Ahmad Bilal. G5.2 stays open until the owner approves.

Scope: `PromoEngine`, `EventPipeline`, `GDPromoCore`, `EventLog`, `ImageStore`, `BridgeMessages`, the JVM and iOS file stores, the Android shell and Unity bridge, the iOS shell and C bridge, `KmpBackend`, `INativeCore`, `BackendSelector`.

| # | Finding | Fix | Test |
|---|---|---|---|
| 1 | `stop()` or a restart left an open full-screen on screen with no engine (player stuck) | `stop()` asks the renderer to dismiss (internal reason `stopped`) and clears the flow | `ReviewFixesTest.stopWithPromoOpenDismissesTheContainer`, `restartWithPromoShowingDismissesTheContainer` |
| 2 | A stopped engine's late image callbacks still published state and wrote events | `publish()`, `track()` and the image callbacks check `running`; `EventPipeline.add` ignores events after stop | `stoppedEngineIgnoresLateImages` |
| 3 | Disk full threw on the disk thread (process crash on Android; NSException on iOS) | `FileStore` writes return false and never throw (iOS append uses POSIX calls); work queues catch task failures | `JavaFilesTest.writeErrorsReturnFalse`, `throwingTaskDoesNotStopTheWorkQueue`, `IosFilesTest.writeErrorsReturnFalse`, `ReviewFixesTest.diskFullKeepsTheSessionWorking` |
| 4 | Failed images were never retried in the session | A good answer clears failed image entries, so they are fetched again | `failedImagesAreRetriedOnTheNextAnswer` |
| 5 | iOS: a refused presentation left the core waiting (icon gone for the session) | After `presentViewController`, no `presentingViewController` means refused: `promoShowFailed("present_blocked")` | simulator QA (`ios_shell_flows.sh`) |
| 6 | iOS: a store sheet dismissed with the container left `_storeDone` set, so later installs skipped the in-app sheet | The container's dismissal ends a pending store request | simulator QA |
| 7 | A torn last line in `events.log` swallowed the next record | `EventLog` remembers a torn tail and starts the next append on a new line | `tornLineDoesNotJoinTheNextRecord` (fails without the fix) |
| 8 | Android: the ✕ countdown started before the dialog showed, so an early tap was ignored | Countdown starts in `onShow`, the same moment as the core's | emulator QA (`android_host_flows.sh`) |
| 9 | Background while the creative decoded still opened the promo later (FR-45) | `promoShown()` while in the background dismisses with `background`, without `opened` or events | `backgroundBeforeShownCancelsThePromo` |
| 10 | Android: `ActivityTracker` kept every container alive (strong listeners) | Listeners are held weakly; the container keeps its own reference | code change; emulator QA |
| 11 | Android `UnityBridge.start` returned true for a blank key, so C# never fell back | `GDPromoCore.canStart` checked before returning, as on iOS | `canStartChecksKeyAndUrl` |

Checked and found consistent by the reviewer: C#, Kotlin and ObjC bridge signatures; work-queue tasks don't read main-thread state; `tapped` recorded before the store opens (FR-50); `opened`/`closed` sent once each on the normal paths.

Results after the fixes: [all KMP tests](green-all-kmp-20261216-183049.md) (472, 0 failed), [review-fix tests](green-review-fixes-20261216-183157.md), [emulator QA](../6-testing/emulator-android-host-flows-20261216-182626.md), [simulator QA](../6-testing/simulator-ios-shell-flows-20261216-182857.md). Red run: [red-review-fixes](../4-tdd/red-review-fixes-20261216-181940.md).
