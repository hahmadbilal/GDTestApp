Proof for: NFR-01 iOS size (unsigned, no App Thinning): Unity 6000.3.6f1 arm64 Release app with vs without the KMP core
Date: 2026-12-16 18:32   Commit/build: 699e82dd93ee30ddd65a1bfb85d9d85beead3c89   Produced by: local run on Games-MacBook-Pro-2.local (Darwin)
How to reproduce: git checkout 699e82dd93ee && bash -c bash native/tools/unity/stage_kmp.sh --shrunk >/dev/null && bash native/tools/unity/ios_size.sh /private/tmp/claude-501/s/375464240862/scratchpad/size-proof-ios 6000.3.6f1

| Field | Value |
|---|---|
| Result | **PASS** (exit 0) |
| Branch | HEAD |
| Working tree | clean |
| Duration | 226.8s |

## Output
```
UNITY optionA: exit 0 [GDPromo] size build ios kmp=False ok=True
XCODE optionA: exit 0 ** BUILD SUCCEEDED **
UNITY kmp: exit 0 [GDPromo] size build ios kmp=True ok=True
XCODE kmp: exit 0 ** BUILD SUCCEEDED **
app bundle bytes: optionA 74125630, kmp 75940366, ADDED_APP_BYTES=1814736
UnityFramework bytes: optionA 65935416, kmp 67750160, ADDED_FRAMEWORK_BYTES=1814744
UnityFramework stripped (strip -x): optionA 40185424, kmp 41447488, ADDED_STRIPPED_BYTES=1262064
architectures: arm64
deployment target: minos 15.0

Warning: SDK processing. This version only understands SDK XML versions up to 3 but an SDK XML file of version 4 was encountered. This can happen if you use versions of Android Studio and the command-line tools that were released at different times.
w: file:///private/tmp/claude-501/s/375464240862/scratchpad/wt-proof-1255/native/data/src/iosMain/kotlin/com/gamedistrict/promo/data/IosFiles.kt:132:59 Unchecked cast of 'CPointer<out CPointed>' to 'CPointer<__CFURL>?'.
w: file:///private/tmp/claude-501/s/375464240862/scratchpad/wt-proof-1255/native/data/src/iosMain/kotlin/com/gamedistrict/promo/data/IosFiles.kt:146:36 Unchecked cast of 'CPointer<out CPointed>' to 'CPointer<__CFNumber>'.
w: file:///private/tmp/claude-501/s/375464240862/scratchpad/wt-proof-1255/native/data/src/iosMain/kotlin/com/gamedistrict/promo/data/IosFiles.kt:132:59 Unchecked cast of 'CPointer<out CPointed>' to 'CPointer<__CFURL>?'.
w: file:///private/tmp/claude-501/s/375464240862/scratchpad/wt-proof-1255/native/data/src/iosMain/kotlin/com/gamedistrict/promo/data/IosFiles.kt:146:36 Unchecked cast of 'CPointer<out CPointed>' to 'CPointer<__CFNumber>'.
w: file:///private/tmp/claude-501/s/375464240862/scratchpad/wt-proof-1255/native/data/src/iosMain/kotlin/com/gamedistrict/promo/data/IosFiles.kt:132:59 Unchecked cast of 'CPointer<out CPointed>' to 'CPointer<__CFURL>?'.
w: file:///private/tmp/claude-501/s/375464240862/scratchpad/wt-proof-1255/native/data/src/iosMain/kotlin/com/gamedistrict/promo/data/IosFiles.kt:146:36 Unchecked cast of 'CPointer<out CPointed>' to 'CPointer<__CFNumber>'.
```
