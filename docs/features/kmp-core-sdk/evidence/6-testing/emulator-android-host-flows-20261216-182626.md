Proof for: Android native host on the API 37 emulator after the review fixes: show, close after countdown, back, home, install to Play, kill switch
Date: 2026-12-16 18:26   Commit/build: 419c3b326235a3afcad89506e1abbb9933919e66   Produced by: local run on Games-MacBook-Pro-2.local (Darwin)
How to reproduce: git checkout 419c3b326235 && bash -c bash native/tools/qa/android_host_flows.sh

| Field | Value |
|---|---|
| Result | **PASS** (exit 0) |
| Branch | HEAD |
| Working tree | clean |
| Duration | 49.1s |

## Output
```
== 1. back before the close delay is ignored, back after it closes (FR-43)
  PASS still open after early back
  PASS closed once after back
== 2. Close button after the countdown (FR-43)
  PASS closed by Close
== 3. Home with the promo open closes it (FR-45)
  PASS closed for background
  PASS no second close on return
== 4. rotation keeps the promo open (FR-44)
  PASS open after rotation
  PASS opened only once
== 5. notification shade does not close it (FR-45)
  PASS open after the shade
== 6. Install opens the store and the promo closes (FR-50, FR-51, FR-53)
  top activity after Install: com.android.vending/com.google.android.finsky.unauthenticated.activity.UnauthenticatedMainActivity
  PASS store opened (Play or browser)
  PASS closed once after the store
== result: 0 failed

Warning: Activity not started, its current task has been brought to the front
Warning: Activity not started, its current task has been brought to the front
```
