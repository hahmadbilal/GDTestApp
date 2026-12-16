Proof for: Unity iOS shell (.mm) on iPhone 18 Pro simulator (iOS 27) via UnityShellHost + fake server: FR-43, FR-45, FR-50, FR-52, FR-53
Date: 2026-12-16 18:06   Commit/build: f9523ccd0bc82eb1b1d95fc6cfad0abd7123740d   Produced by: local run on Games-MacBook-Pro-2.local (Darwin)
How to reproduce: git checkout f9523ccd0bc8 && bash -c cd native && ./gradlew -q --offline :sdk:assembleGDPromoCoreReleaseXCFramework && ios/build-shell-host.sh && xcrun simctl install 9F878180-9680-4352-AC29-B26EF8F16B12 ios/build/GDPromoShellHost.app && SIM=9F878180-9680-4352-AC29-B26EF8F16B12 tools/qa/ios_shell_flows.sh

| Field | Value |
|---|---|
| Result | **PASS** (exit 0) |
| Branch | HEAD |
| Working tree | clean |
| Duration | 83.1s |

## Output
```
xcframework successfully written out to: /private/tmp/claude-501/s/375464240862/scratchpad/wt-proof/native/sdk/build/XCFrameworks/release/GDPromoCore.xcframework
built build/GDPromoShellHost.app
== 1. Close is ignored during the countdown, then closes (FR-43)
  PASS open after the early press
  PASS closed once by Close
== 2. leaving the app with the promo open closes it (FR-45)
  PASS closed for background
  PASS one close only
== 3. Install: App Store sheet or the App Store URL, then the promo closes once (FR-50, FR-52, FR-53)
  close reason: "type":"closed","item_id":412,"reason":"install"
  PASS closed once after Install
  PASS closed as install or store_failed
== result: 0 failed

w: file:///private/tmp/claude-501/s/375464240862/scratchpad/wt-proof/native/data/src/iosMain/kotlin/com/gamedistrict/promo/data/IosFiles.kt:125:59 Unchecked cast of 'CPointer<out CPointed>' to 'CPointer<__CFURL>?'.
w: file:///private/tmp/claude-501/s/375464240862/scratchpad/wt-proof/native/data/src/iosMain/kotlin/com/gamedistrict/promo/data/IosFiles.kt:139:36 Unchecked cast of 'CPointer<out CPointed>' to 'CPointer<__CFNumber>'.
w: file:///private/tmp/claude-501/s/375464240862/scratchpad/wt-proof/native/data/src/iosMain/kotlin/com/gamedistrict/promo/data/IosFiles.kt:125:59 Unchecked cast of 'CPointer<out CPointed>' to 'CPointer<__CFURL>?'.
w: file:///private/tmp/claude-501/s/375464240862/scratchpad/wt-proof/native/data/src/iosMain/kotlin/com/gamedistrict/promo/data/IosFiles.kt:139:36 Unchecked cast of 'CPointer<out CPointed>' to 'CPointer<__CFNumber>'.
w: file:///private/tmp/claude-501/s/375464240862/scratchpad/wt-proof/native/data/src/iosMain/kotlin/com/gamedistrict/promo/data/IosFiles.kt:125:59 Unchecked cast of 'CPointer<out CPointed>' to 'CPointer<__CFURL>?'.
w: file:///private/tmp/claude-501/s/375464240862/scratchpad/wt-proof/native/data/src/iosMain/kotlin/com/gamedistrict/promo/data/IosFiles.kt:139:36 Unchecked cast of 'CPointer<out CPointed>' to 'CPointer<__CFNumber>'.
build/GDPromoShellHost.app: replacing existing signature
```
