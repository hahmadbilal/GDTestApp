Proof for: spike criteria 5 and 6 on Unity 2022.3.62f2 (after Rosetta was installed)
Date: 2026-12-16 14:28   Commit/build: 6470c451a06bd6231b5b85a3ae3020b3033c4386   Produced by: local run on Games-MacBook-Pro-2.local (Darwin)
How to reproduce: git checkout 6470c451a06b && bash native/tools/unity/build_matrix.sh 2022.3.62f2 /private/tmp/claude-501/s/375464240862/scratchpad/matrix22

| Field | Value |
|---|---|
| Result | **PASS** (exit 0) |
| Branch | chore/spike-kmp-core |
| Working tree | clean |
| Duration | 357.5s |

## Output
```
RESULT 2022.3.62f2 android: unity exit 0; [GDPromo] KMP spike build Android Succeeded 405368488 bytes: /private/tmp/claude-501/s/375464240862/scratchpad/matrix22/project-2022.3.62f2/Builds/kmp/GDPromoSampleKmp.apk
RESULT 2022.3.62f2 ios-unity: unity exit 0; [GDPromo] KMP spike build iOS Succeeded 730006479 bytes: /private/tmp/claude-501/s/375464240862/scratchpad/matrix22/project-2022.3.62f2/Builds/kmp/iOS-sim
xcframework in Xcode project: 2
RESULT 2022.3.62f2 ios-xcode: xcodebuild exit 65; ** BUILD FAILED **
/tmp/claude-501/s/375464240862/scratchpad/matrix22/project-2022.3.62f2/Builds/kmp/iOS-sim/Unity-iPhone.xcodeproj: UnityFramework: clang++: error: linker command failed with exit code 1 (use -v to see invocation)
total 37976
-rw-r--r--@  1 gamedistrict  staff  19443058 Dec 16 14:31 GDPromoSampleKmp.apk
drwxr-xr-x@ 19 gamedistrict  staff       608 Dec 16 14:32 iOS-sim
```
