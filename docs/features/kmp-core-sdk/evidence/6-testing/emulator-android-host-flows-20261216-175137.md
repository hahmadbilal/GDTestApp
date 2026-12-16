Proof for: Android shell on emulator (Medium_Phone_API_37.0) with native host + fake server: FR-43, FR-44, FR-45, FR-50, FR-51, FR-53
Date: 2026-12-16 17:51   Commit/build: 39fc26af84689f2bca36f63e5476eb72df61cb9f   Produced by: local run on Games-MacBook-Pro-2.local (Darwin)
How to reproduce: git checkout 39fc26af8468 && bash -c cd native && ./gradlew -q --offline :nativehost:assembleRelease && ~/Library/Android/sdk/platform-tools/adb install -r nativehost/build/outputs/apk/release/nativehost-release.apk && tools/qa/android_host_flows.sh

| Field | Value |
|---|---|
| Result | **PASS** (exit 0) |
| Branch | HEAD |
| Working tree | clean |
| Duration | 56.6s |

## Output
```
Performing Streamed Install
Success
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
