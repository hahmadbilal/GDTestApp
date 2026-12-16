Proof for: spike criteria 1 and 4 (iOS added size, iOS 12.0 deployment target)
Date: 2026-12-16 13:10   Commit/build: 873ab32f5eadf0e6e734749dc1adc7aaa30cb474   Produced by: local run on Games-MacBook-Pro-2.local (Darwin)
How to reproduce: git checkout 873ab32f5ead && bash -c cd native && ./gradlew --no-daemon -q :sdk:assembleGDPromoCoreReleaseXCFramework && tools/ios-spike/link-size.sh 12.0

| Field | Value |
|---|---|
| Result | **PASS** (exit 0) |
| Branch | chore/spike-kmp-core |
| Working tree | clean |
| Duration | 12.4s |

## Output
```
link exit: 0
linker messages (empty = none):
framework minos: minos 12.0
linked app minos: minos 12.0
base app bytes: 49968
app with GDPromoCore bytes: 1186104
ADDED_BYTES_ARM64=1136136
```
