# Step 6 — Test results

Run on 3 Dec 2026, macOS (Darwin 25.6), Unity 6000.6.11f1 in batch mode, Python 3, JDK 21.

| Suite | Command | Result | Time |
| --- | --- | --- | --- |
| Fake server (PY) | `python3 -m unittest discover -s server` | **27 / 27 passed** | 14 s |
| Android library (JV) | `cd android-plugin && ./gradlew test` | **5 / 5 passed** | — |
| Unity EditMode (EM) | `Unity -batchmode -projectPath unity -runTests -testPlatform EditMode` | **69 / 69 passed** | 0.3 s |
| Unity PlayMode (PM) | `Unity -batchmode -projectPath unity -runTests -testPlatform PlayMode` | **37 / 37 passed** | 77 s |
| **Total** | | **138 / 138 passed** | |

EditMode counts each `[TestCase]` row separately, so 69 results cover the 36 EditMode cases in [04-TEST-CASES.md](04-TEST-CASES.md).

## Slowest PlayMode tests

| Test | Time | Why |
| --- | --- | --- |
| `LostAnswerResendsSameEventId` | 7.0 s | waits for a dropped connection to fail, then the resend |
| `EventsSurviveServerErrors` | 7.0 s | waits for a failed send, then the retry |
| `InitTwiceIsSafe` | 5.5 s | slow first server, then the switch to a second server |
| `AbandonedFetchAnswerIsIgnored` | 5.1 s | waits for the watchdog retry, then holds 4 s while the late answer arrives |
| `SlowServerShowsNothing` | 4.0 s | holds for 4 s to prove nothing appears |
| `NoPromotableItemHidesIcon` | 4.0 s | two 2 s holds |

## What these runs prove

- Every server failure from the brief (slow, down, broken JSON, 500, missing pictures, offline at launch) ends in no promo, with no exception, while frames keep running (TC-PM-02 to TC-PM-08).
- `Init` and `SetLevel` return in under 100 ms even when the server takes 3 s (TC-PM-02).
- Remote config, the kill switch, A/B placement, session cap and new sessions behave as decided in [docs/NOTE.md](../NOTE.md) (TC-PM-09 to TC-PM-23).
- A stalled fetch is replaced after the watchdog fires, and its late answer is ignored (TC-PM-31).
- Every failure that hides the promo sends one `error` event with its reason, once per reason per session (TC-PM-32 to TC-PM-37).
- Events survive server errors, resend with the same `event_id` after a lost answer, and are dropped only on a permanent 4xx (TC-PM-24 to TC-PM-27).

## Not covered by automated tests

- E-10 (last good answer expiring after two missed refreshes): needs about 65 s of waiting. Covered by code review and TC-MAN-04.
- Real devices: Play Store and package visibility on Android 11+, the App Store sheet on a real iPhone (TC-MAN-01 to TC-MAN-08).
