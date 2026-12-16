Proof for: spike criteria 5 and 6 on Unity 2022.3.62f2, rerun with the editor version pinned (first run pulled in legacy Unity Ads, which breaks the simulator link)
Date: 2026-12-16 14:36   Commit/build: b3fbc9fdd392151bc934020bff3f82a3f58b73a7   Produced by: local run on Games-MacBook-Pro-2.local (Darwin)
How to reproduce: git checkout b3fbc9fdd392 && bash native/tools/unity/build_matrix.sh 2022.3.62f2 /private/tmp/claude-501/s/375464240862/scratchpad/matrix22

| Field | Value |
|---|---|
| Result | **PASS** (exit 0) |
| Branch | chore/spike-kmp-core |
| Working tree | clean |
| Duration | 149.7s |

## Output
```
RESULT 2022.3.62f2 android: unity exit 0; [GDPromo] KMP spike build Android Succeeded 240874886 bytes: /private/tmp/claude-501/s/375464240862/scratchpad/matrix22/project-2022.3.62f2/Builds/kmp/GDPromoSampleKmp.apk
RESULT 2022.3.62f2 ios-unity: unity exit 0; [GDPromo] KMP spike build iOS Succeeded 546888030 bytes: /private/tmp/claude-501/s/375464240862/scratchpad/matrix22/project-2022.3.62f2/Builds/kmp/iOS-sim
xcframework in Xcode project: 2
RESULT 2022.3.62f2 ios-xcode: xcodebuild exit 0; ** BUILD SUCCEEDED **
total 26456
-rw-r--r--@  1 gamedistrict  staff  13545429 Dec 16 14:37 GDPromoSampleKmp.apk
drwxr-xr-x@ 19 gamedistrict  staff       608 Dec 16 14:38 iOS-sim
```
