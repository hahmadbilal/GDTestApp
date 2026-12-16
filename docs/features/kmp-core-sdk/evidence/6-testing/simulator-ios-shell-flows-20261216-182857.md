Proof for: iOS ObjC shell (iOS 12.0 target build) on the iOS 27 simulator after the review fixes: show, close after countdown, install opens the App Store sheet, background closes
Date: 2026-12-16 18:28   Commit/build: 330080054b4327ca254f50283d96f6bda078eb60   Produced by: local run on Games-MacBook-Pro-2.local (Darwin)
How to reproduce: git checkout 330080054b43 && bash -c bash native/ios/build-shell-host.sh >/dev/null && SIM=9F878180-9680-4352-AC29-B26EF8F16B12 bash native/tools/qa/ios_shell_flows.sh

| Field | Value |
|---|---|
| Result | **PASS** (exit 0) |
| Branch | HEAD |
| Working tree | clean |
| Duration | 89.9s |

## Output
```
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

w: file:///private/tmp/claude-501/s/375464240862/scratchpad/wt-proof-99594/native/data/src/iosMain/kotlin/com/gamedistrict/promo/data/IosFiles.kt:132:59 Unchecked cast of 'CPointer<out CPointed>' to 'CPointer<__CFURL>?'.
w: file:///private/tmp/claude-501/s/375464240862/scratchpad/wt-proof-99594/native/data/src/iosMain/kotlin/com/gamedistrict/promo/data/IosFiles.kt:146:36 Unchecked cast of 'CPointer<out CPointed>' to 'CPointer<__CFNumber>'.
w: file:///private/tmp/claude-501/s/375464240862/scratchpad/wt-proof-99594/native/data/src/iosMain/kotlin/com/gamedistrict/promo/data/IosFiles.kt:132:59 Unchecked cast of 'CPointer<out CPointed>' to 'CPointer<__CFURL>?'.
w: file:///private/tmp/claude-501/s/375464240862/scratchpad/wt-proof-99594/native/data/src/iosMain/kotlin/com/gamedistrict/promo/data/IosFiles.kt:146:36 Unchecked cast of 'CPointer<out CPointed>' to 'CPointer<__CFNumber>'.
w: file:///private/tmp/claude-501/s/375464240862/scratchpad/wt-proof-99594/native/data/src/iosMain/kotlin/com/gamedistrict/promo/data/IosFiles.kt:132:59 Unchecked cast of 'CPointer<out CPointed>' to 'CPointer<__CFURL>?'.
w: file:///private/tmp/claude-501/s/375464240862/scratchpad/wt-proof-99594/native/data/src/iosMain/kotlin/com/gamedistrict/promo/data/IosFiles.kt:146:36 Unchecked cast of 'CPointer<out CPointed>' to 'CPointer<__CFNumber>'.
build/GDPromoShellHost.app: replacing existing signature
```
