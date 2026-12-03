# Step 4 — Test cases (TDD)

Each test case traces to an edge case (E-…, [03-ARCHITECTURE.md §12](03-ARCHITECTURE.md)) and a requirement (U-/A-/I-/S-, [01-REQUIREMENTS.md](01-REQUIREMENTS.md)).

**Levels**
- **EM**: Unity EditMode unit test (`Tests/Editor`, NUnit). Pure logic, no scene.
- **PM**: Unity PlayMode integration test (`Tests/Runtime`). Runs the real `GDPromoRunner` against an in-process HTTP test server and a fake native platform.
- **JV**: Android library JVM unit test (`android-plugin`, JUnit 4).
- **PY**: Fake server test (`server/test_fake_server.py`, Python `unittest`).
- **MAN**: Manual check on a device or Simulator. Kept for what cannot be automated (real store apps, real package visibility).

**Status**
- ✅ exists and passes today
- 🔴 new, written first (TDD red): fails or does not compile until step 5 adds the test seams listed at the end
- 🟢 new, passes against today's code (characterisation test)
- 📋 manual

---

## 1. Unity plug-in — EditMode (EM)

| TC | Case | Given / When / Then | Test | Edge · Req | Status |
| --- | --- | --- | --- | --- | --- |
| TC-EM-01 | Brief sample parses | brief JSON → all values read, item and creative kept | `ResponseParserTests.ParsesTheBriefSample` | U-13 | ✅ |
| TC-EM-02 | Unknown fields | extra top-level / nested fields → parse succeeds | `ResponseParserTests.IgnoresUnknownFields` | E-21 · U-27 | ✅ |
| TC-EM-03 | Broken bodies | empty, `[]`, `null`, cut-off JSON, HTML → rejected | `ResponseParserTests.RejectsBrokenBodies` | E-3 · U-44 | ✅ |
| TC-EM-04 | `show:true` + `enabled:false` | → `WantsPromo` false | `ResponseParserTests.ShowTrueButDisabledMeansOff` | E-12 · U-28 | ✅ |
| TC-EM-05 | Missing config | → defaults (enabled, level 0, close 3 s, cap 1, refresh 300, retry 60) | `ResponseParserTests.MissingValuesFallBackToDefaults` | E-22 · U-25 | ✅ |
| TC-EM-06 | Out-of-range numbers | `refresh_seconds:1`, huge cap … → clamped | `ResponseParserTests.ClampsOutOfRangeValues` | E-23 · U-25 | ✅ |
| TC-EM-07 | Invalid items | bad package, no icon, no `still` creative → dropped, valid kept | `ResponseParserTests.DropsItemsThatCannotBeShown` | E-24 · U-13 | ✅ |
| TC-EM-08 | Item cap | 25 valid items → only first 20 kept, order preserved | `EdgeCaseTests.KeepsAtMostTwentyItems` | E-24 | ✅ |
| TC-EM-09 | No usable variant | all weights ≤ 0 → no experiment | `ResponseParserTests.ExperimentWithoutUsableVariantsIsNoExperiment` | E-25 · U-28 | ✅ |
| TC-EM-10 | Duplicate variant names | two variants named `control` → second dropped | `EdgeCaseTests.DuplicateVariantNamesKeepTheFirst` | E-25 | ✅ |
| TC-EM-11 | Unknown `icon_position` | → `top_right` | `ResponseParserTests.UnknownIconPositionFallsBackToTopRight` | E-30 · U-15 | ✅ |
| TC-EM-12 | `app_store_id` optional | missing / bad → 0 | `ResponseParserTests.AppStoreIdIsOptional`, `ReadsAppStoreId` | E-16 · I-3 | ✅ |
| TC-EM-13 | No experiment | → empty id and variant | `VariantAssignerTests.NoExperimentGivesNone` | E-25 · U-32 | ✅ |
| TC-EM-14 | Sticky variant | same player, many calls → same variant | `VariantAssignerTests.SamePlayerAlwaysGetsSameVariant` | E-26 · U-30 | ✅ |
| TC-EM-15 | Weights edited mid-test | stored variant kept | `VariantAssignerTests.StoredVariantSurvivesWeightChanges` | E-26 · U-30 | ✅ |
| TC-EM-16 | New experiment id | player placed again | `VariantAssignerTests.NewExperimentIdPlacesAgain` | E-27 · U-31 | ✅ |
| TC-EM-17 | Stored variant removed | stored `left` no longer in experiment → re-placed into an existing variant and stored | `EdgeCaseTests.RemovedVariantPlacesAgain` | E-28 · U-29 | ✅ |
| TC-EM-18 | Relative weights | 50/50, 30/30, 1/3, 90/10 over 20 000 ids → within ±2 % | `VariantAssignerTests.SplitFollowsRelativeWeights` | E-29 · U-29 | ✅ |
| TC-EM-19 | Session ≤ 30 min | same session, cap kept | `SessionAndBackoffTests.ShortBackgroundKeepsSession` | E-38 · U-24 | ✅ |
| TC-EM-20 | Session > 30 min | new session, cap reset | `SessionAndBackoffTests.LongBackgroundStartsNewSessionAndResetsCap` | E-39 · U-24 | ✅ |
| TC-EM-21 | Clock backwards | not a new session | `SessionAndBackoffTests.ClockGoingBackwardsIsNotANewSession` | E-40 · U-24 | ✅ |
| TC-EM-22 | Backoff | doubles, capped, jitter within ±20 % | `SessionAndBackoffTests.BackoffGrowsAndIsCapped` | E-1 · U-48 | ✅ |
| TC-EM-23 | Queue survives restart | enqueue 2, reload → 2 in order | `EventQueueTests.EventsSurviveARestart` | E-42 · U-39 | ✅ |
| TC-EM-24 | Remove persisted | remove, reload → gone | `EventQueueTests.RemoveIsPersisted` | U-41 | ✅ |
| TC-EM-25 | Queue cap | 510 events → 500, oldest dropped | `EventQueueTests.OldestEventsAreDroppedPastTheCap` | E-41 · U-39 | ✅ |
| TC-EM-26 | Corrupt queue file | garbage / incomplete → empty queue | `EventQueueTests.CorruptOrIncompleteFileStartsClean` | E-47 · U-39 | ✅ |
| TC-EM-27 | Server URL validation | null, empty, `ftp://`, `not a url` → rejected; trailing `/` and spaces trimmed | `EdgeCaseTests.NormalizesOrRejectsServerUrls` | E-55 · U-5 | ✅ |
| TC-EM-28 | Permanent vs retryable failure | 400/404/422 permanent; 0/408/429/500/503 retryable | `EdgeCaseTests.OnlyClientErrorsArePermanent` | E-44, E-45 · U-41 | ✅ |
| TC-EM-29 | Throwing game handler | first `OnPromoOpened` handler throws → second still runs, no exception escapes | `EdgeCaseTests.ThrowingHandlerDoesNotStopOthers` | E-37 · U-6 | ✅ |
| TC-EM-30 | `SetLevel` before `Init` | level stored, no runner created, no throw | `EdgeCaseTests.SetLevelBeforeInitIsStored` | E-57 · U-12 | ✅ |
| TC-EM-31 | Error reason: success | OK answer → no error | `ErrorReasonTests.SuccessIsNotAnError` | U-54 | ✅ |
| TC-EM-32 | Error reason: no request | request never built → `no_request` | `ErrorReasonTests.MissingRequestIsReported` | U-54 | ✅ |
| TC-EM-33 | Error reason: HTTP status | 500/503/404/302 → `http_<status>` | `ErrorReasonTests.HttpStatusIsInTheReason` | U-54 | ✅ |
| TC-EM-34 | Error reason: timeout | no status, timeout message → `timeout` | `ErrorReasonTests.TimeoutWithoutStatusIsTimeout` | U-54 | ✅ |
| TC-EM-35 | Error reason: offline | no status, other message → `offline` | `ErrorReasonTests.OtherFailuresWithoutStatusAreOffline` | U-54 | ✅ |
| TC-EM-36 | Error reason: unreadable 200 | 200 that failed to read → `bad_answer` | `ErrorReasonTests.UnreadableOkAnswerIsBadAnswer` | U-54 | ✅ |

## 2. Unity plug-in — PlayMode (PM)

All PM tests: test server on `127.0.0.1:<random>`, fake native platform (no real store opens), storage cleared before each test, `close_delay_seconds: 0` unless stated, `icon_after_level: 3`.

| TC | Case | Given / When / Then | Test | Edge · Req | Status |
| --- | --- | --- | --- | --- | --- |
| TC-PM-01 | Happy path | Init, SetLevel(3) → request has `app_key`, UUID `player`, `installed`, `level`; icon shows; one `seen`(icon) event reaches server | `RunnerPlayModeTests.HappyPathShowsIconAndReportsSeen` | U-8–U-12, U-14, U-36 | ✅ |
| TC-PM-02 | Calls return at once | slow server (3 s) → `Init`, `SetLevel` each return in < 100 ms; frames keep advancing while waiting | `RunnerPlayModeTests.CallsNeverWaitOnTheNetwork` | U-6 | ✅ |
| TC-PM-03 | Slow server | delay > promo timeout → no icon, a retry is scheduled | `RunnerPlayModeTests.SlowServerShowsNothing` | E-1 · U-42 | ✅ |
| TC-PM-04 | Server down | nothing listening on the port → no icon, no exception logged | `RunnerPlayModeTests.ServerDownShowsNothing` | E-2, E-6 · U-43, U-47 | ✅ |
| TC-PM-05 | Broken JSON | 200 with cut-off body → no icon | `RunnerPlayModeTests.BrokenJsonShowsNothing` | E-3 · U-44 | ✅ |
| TC-PM-06 | HTTP 500 | → no icon | `RunnerPlayModeTests.ServerErrorShowsNothing` | E-4 · U-45 | ✅ |
| TC-PM-07 | Missing pictures | icon/creative 404 → no icon | `RunnerPlayModeTests.MissingPicturesShowNothing` | E-5b · U-46 | ✅ |
| TC-PM-08 | Recovery | server 500, then normal + refresh → icon shows | `RunnerPlayModeTests.RecoversWhenServerComesBack` | E-6 · U-47 | ✅ |
| TC-PM-09 | Level gate | level 2 → no icon; SetLevel(3) → icon | `RunnerPlayModeTests.IconWaitsForLevel` | E-31 · U-16 | ✅ |
| TC-PM-10 | `show:false` | → no icon | `RunnerPlayModeTests.ShowFalseHidesIcon` | E-13 · U-17 | ✅ |
| TC-PM-11 | `enabled:false` | → no icon, queued events not sent | `RunnerPlayModeTests.DisabledSwitchesEverythingOff` | E-11, E-12 · U-26 | ✅ |
| TC-PM-12 | No items / all installed | empty items → no icon; only item installed → no icon | `RunnerPlayModeTests.NoPromotableItemHidesIcon` | E-14, E-15 · U-17 | ✅ |
| TC-PM-13 | Variant position | experiment with only `left` (weight 1) → icon top-left; events carry experiment id + variant | `RunnerPlayModeTests.IconFollowsVariantAndEventsCarryIt` | U-15, U-32 | ✅ |
| TC-PM-14 | Full-screen open | tap icon → open, `OnPromoOpened` once, `seen`(fullscreen) | `RunnerPlayModeTests.TapOpensFullscreen` | U-18, U-3, U-36 | ✅ |
| TC-PM-15 | Close countdown | `close_delay_seconds: 2` → Close ignored at once, works after 2 s; `closed` event, `OnPromoClosed` | `RunnerPlayModeTests.CloseWorksOnlyAfterDelay` | E-35 · U-21, U-38, U-4 | ✅ |
| TC-PM-16 | Install | Install → `tapped` event, platform asked to open the item's store, promo closes | `RunnerPlayModeTests.InstallOpensStoreAndReportsTapped` | U-22, U-37 | ✅ |
| TC-PM-17 | iOS store sheet | platform returns in-app sheet → promo stays open until `OnStoreSheetClosed` | `RunnerPlayModeTests.StoreSheetKeepsPromoOpenUntilDismissed` | E-36 · I-3 | ✅ |
| TC-PM-18 | Session cap | cap 1: open + close → icon gone for the session | `RunnerPlayModeTests.SessionCapHidesIcon` | E-32 · U-23 | ✅ |
| TC-PM-19 | New session | after cap reached, background > 30 min → icon back, new fetch | `RunnerPlayModeTests.NewSessionResetsCap` | E-39 · U-24 | ✅ |
| TC-PM-20 | No duplicate `seen` | refresh with the same item → still one `seen`(icon) | `RunnerPlayModeTests.RefreshDoesNotRepeatSeen` | E-17, E-34 · U-36 | ✅ |
| TC-PM-21 | New `seen` after close | icon back after promo closes → second `seen`(icon) | `RunnerPlayModeTests.IconReappearingIsANewSeen` | E-33 · U-36 | ✅ |
| TC-PM-22 | Kill switch while open | promo open, server → `enabled:false`, refresh → promo closes, `OnPromoClosed` | `RunnerPlayModeTests.KillSwitchClosesOpenPromo` | E-19 · U-26 | ✅ |
| TC-PM-23 | Settings wait for close | promo open, server changes variant position, refresh → stays open; after close icon uses new position | `RunnerPlayModeTests.OtherSettingsWaitUntilClosed` | E-20 · U-25 | ✅ |
| TC-PM-24 | Events offline then online | events endpoint 500 → event kept; endpoint OK + retry → delivered once | `RunnerPlayModeTests.EventsSurviveServerErrors` | E-45 · U-39 | ✅ |
| TC-PM-25 | Lost answer → resend same id | server stores event then drops the connection → resent with the same `event_id` | `RunnerPlayModeTests.LostAnswerResendsSameEventId` | E-46 · U-41 | ✅ |
| TC-PM-26 | Permanent rejection | events endpoint 400 → event dropped from queue | `RunnerPlayModeTests.RejectedEventIsDropped` | E-44 · U-41 | ✅ |
| TC-PM-27 | Event fields | every event has all 8 fields, unique `event_id`, `ts` within 5 s of now | `RunnerPlayModeTests.EventsHaveAllFields` | U-34, U-35 | ✅ |
| TC-PM-28 | Player id kept | runner destroyed and recreated → same `player` | `RunnerPlayModeTests.PlayerIdSurvivesRestart` | U-10 | ✅ |
| TC-PM-29 | Init twice | same values → one request; new URL → new server asked, old answer ignored | `RunnerPlayModeTests.InitTwiceIsSafe` | E-7, E-56 · U-5 | ✅ |
| TC-PM-30 | Bad URL | `Init("k", "ftp://x")` → no request, no throw | `RunnerPlayModeTests.BadUrlIsIgnored` | E-55 · U-5 | ✅ |
| TC-PM-31 | Stalled fetch | watchdog 1 s, first answer held 3 s → a new fetch starts; the late answer is ignored and starts no extra fetch | `RunnerPlayModeTests.AbandonedFetchAnswerIsIgnored` | E-9 · U-6 | ✅ |
| TC-PM-32 | Error event: HTTP 500 | promo 500 → one `error` event, reason `http_500` | `RunnerPlayModeTests.ServerErrorIsReportedAsErrorEvent` | E-4 · U-54 | ✅ |
| TC-PM-33 | Error event: broken JSON | cut-off body → reason `bad_answer` | `RunnerPlayModeTests.BrokenAnswerIsReportedAsErrorEvent` | E-3 · U-54 | ✅ |
| TC-PM-34 | Error event: slow server | delay > timeout → reason `timeout` | `RunnerPlayModeTests.SlowServerIsReportedAsTimeout` | E-1 · U-54 | ✅ |
| TC-PM-35 | Error event: missing pictures | 404 pictures → reason `missing_images`, item id, experiment and variant | `RunnerPlayModeTests.MissingPicturesAreReportedWithTheItem` | E-5b · U-54 | ✅ |
| TC-PM-36 | Error once per session | repeated 500s → one `error` event; a new session reports it again | `RunnerPlayModeTests.EachErrorIsReportedOncePerSession` | U-54 | ✅ |
| TC-PM-37 | No error when working | normal server → no `error` events | `RunnerPlayModeTests.WorkingServerSendsNoErrorEvents` | U-54 | ✅ |

All 37 PlayMode tests pass (see [06-TEST-RESULTS.md](06-TEST-RESULTS.md)).

Not automated (reason): E-10 last-good-answer expiry needs about 65 s of waiting; covered by code review and the manual run in §5.

## 3. Android library (JV)

| TC | Case | Test | Edge · Req | Status |
| --- | --- | --- | --- | --- |
| TC-JV-01 | Valid package names accepted | `GDPromoNativeTest.acceptsNormalPackageNames` | A-2 | ✅ |
| TC-JV-02 | Bad package names rejected | `GDPromoNativeTest.rejectsBadPackageNames` | E-50 · A-4 | ✅ |
| TC-JV-03 | Web fallback only trusts Play https | `GDPromoNativeTest.webUrlOnlyTrustsPlayStoreHttps` | E-51 · A-4 | ✅ |
| TC-JV-04 | Null context or list | `getInstalledPackages(null, …)` and `(…, null)` → empty array | `GDPromoNativeTest.installedCheckWithoutContextIsEmpty` | E-48 · A-2 | ✅ |
| TC-JV-05 | No activity / bad package | `openStore(null, …)` and bad name → `false`, no throw | `GDPromoNativeTest.openStoreWithoutActivityFails` | E-50 · A-4 | ✅ |

## 4. Fake server (PY)

| TC | Case | Test | Req | Status |
| --- | --- | --- | --- | --- |
| TC-PY-01 | Promo answer has the brief's shape; `{base}` → client host | `test_promo_answer_shape` | S-2 | ✅ |
| TC-PY-02 | `promo.json` edits are live | `test_promo_file_is_reread` | S-9 | ✅ |
| TC-PY-03 | Slow mode waits | `test_slow_mode_delays_answer` | S-4 | ✅ |
| TC-PY-04 | 500 mode on promo and events | `test_error500_mode` | S-7 | ✅ |
| TC-PY-05 | Broken JSON mode | `test_broken_json_mode` | S-6 | ✅ |
| TC-PY-06 | Missing-images mode → URLs 404 | `test_missing_images_mode` | S-8 | ✅ |
| TC-PY-07 | `show_false` / `disabled` modes | `test_show_false_and_disabled_modes` | S-2 | ✅ |
| TC-PY-08 | Event accepted, duplicate dropped | `test_event_dedupe` | S-3 | ✅ |
| TC-PY-09 | Bad events → 400 | `test_invalid_events_rejected` | S-3 | ✅ |
| TC-PY-10 | Pictures served, unknown → 404 | `test_static_pictures` | S-1 | ✅ |
| TC-PY-11 | Admin switches mode, ignores unknown | `test_admin_mode_switch` | S-4–S-8 | ✅ |
| TC-PY-12 | Invalid `promo.json` → 500, server keeps running | `test_invalid_promo_file` | S-1 | ✅ |
| TC-PY-13 | `error` event with a reason accepted and counted | `test_error_event_accepted_with_reason` | S-11 | ✅ |
| TC-PY-14 | `error` event without a text reason → 400 | `test_error_event_needs_a_reason` | S-11 | ✅ |
| TC-PY-15 | `/admin/state` counts errors | `test_admin_state_counts_errors` | S-11 | ✅ |

## 5. Manual (MAN) — device and Simulator

| TC | Case | Steps | Edge · Req |
| --- | --- | --- | --- |
| TC-MAN-01 | Package visibility on Android 11+ | install `com.example.game2` test APK → its item is skipped, `installed` lists it | A-3 |
| TC-MAN-02 | Play Store opens | tap Install → Play app at the game's page; without Play → browser | E-51 · A-4 |
| TC-MAN-03 | Offline at launch | airplane mode, launch, play 1 min, turn network on → icon appears later | E-6 · U-47 |
| TC-MAN-04 | Last good answer expiry | normal → stop server → icon still there after one refresh, gone after two | E-10 · U-48 |
| TC-MAN-05 | Back button | Android Back during countdown ignored, after it closes | E-35 · U-21 |
| TC-MAN-06 | Server URL field | type new URL, Apply, relaunch → kept | U-51 |
| TC-MAN-07 | iOS installed check and sheet | real iPhone: scheme of an installed game → skipped; Install → in-game sheet, Done → resumes | E-52, E-53 · I-2, I-3 |
| TC-MAN-08 | Frame rate under failure | each `/admin` mode for 1 min → FPS label steady | U-42–U-47 |

---

## Test seams step 5 must add (what makes the 🔴 tests compile)

The PlayMode tests drive the real runner. They need these `internal` hooks, visible to a new `GameDistrict.Promo.PlayModeTests` assembly:

| Seam | Where | Why |
| --- | --- | --- |
| `INativePlatform` + `NativeBridge.Platform` (settable) | `Platform/NativeBridge.cs` | Fake installed games and store opening; stop tests opening a browser |
| `GDPromoRunner.ResetForTests()` | `GDPromoRunner.cs` | Destroy the runner, delete the event file and `gdpromo.*` prefs, reset `GDPromo` statics |
| `GDPromoRunner.PromoTimeoutSeconds` (settable, default 5) | `GDPromoRunner.cs` | Test the slow-server path in ~1 s |
| `GDPromoRunner.ClockOverride` (`IClock`) | `GDPromoRunner.cs` | Move time 31 min for the session test |
| `IsIconVisible`, `IconPosition`, `QueuedEventCount` | `GDPromoRunner.cs` | Assert what is on screen and queued |
| `TapIcon()`, `TapInstall()`, `TapClose()` | `GDPromoRunner.cs` | Act like the player without input simulation |
| `RefreshNow()` | `GDPromoRunner.cs` | Skip the 30 s minimum refresh and the event backoff |
| `SimulatePause(bool)` | `GDPromoRunner.cs` | Drive `OnApplicationPause` |
| `InternalsVisibleTo("GameDistrict.Promo.PlayModeTests")` | `AssemblyInfo.cs` | Reach the hooks |

Commands (step 6):

```bash
python3 -m unittest discover -s server -v
```

```bash
cd android-plugin && ./gradlew test
```

```bash
"/Applications/Unity/Hub/Editor/6000.6.11f1/Unity.app/Contents/MacOS/Unity" -batchmode -projectPath unity -runTests -testPlatform EditMode -testResults unity/Logs/editmode.xml -logFile -
```

```bash
"/Applications/Unity/Hub/Editor/6000.6.11f1/Unity.app/Contents/MacOS/Unity" -batchmode -projectPath unity -runTests -testPlatform PlayMode -testResults unity/Logs/playmode.xml -logFile -
```
