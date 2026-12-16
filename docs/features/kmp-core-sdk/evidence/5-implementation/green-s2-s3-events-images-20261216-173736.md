Proof for: Slices S2 events and S3 images: all KMP tests pass on JVM, Android unit and iOS simulator
Date: 2026-12-16 17:37   Commit/build: 48f1b8c023af2c47b95de2dd79d6df50936933b2   Produced by: local run on Games-MacBook-Pro-2.local (Darwin)
How to reproduce: git checkout 48f1b8c023af && bash -c bash native/tools/run_all_tests.sh

| Field | Value |
|---|---|
| Result | **PASS** (exit 0) |
| Branch | HEAD |
| Working tree | clean |
| Duration | 48.3s |

## Output
```
w: file:///private/tmp/claude-501/s/375464240862/scratchpad/wt-proof/native/data/src/iosMain/kotlin/com/gamedistrict/promo/data/IosFiles.kt:125:59 Unchecked cast of 'CPointer<out CPointed>' to 'CPointer<__CFURL>?'.
w: file:///private/tmp/claude-501/s/375464240862/scratchpad/wt-proof/native/data/src/iosMain/kotlin/com/gamedistrict/promo/data/IosFiles.kt:139:36 Unchecked cast of 'CPointer<out CPointed>' to 'CPointer<__CFNumber>'.
w: file:///private/tmp/claude-501/s/375464240862/scratchpad/wt-proof/native/data/src/iosMain/kotlin/com/gamedistrict/promo/data/IosFiles.kt:125:59 Unchecked cast of 'CPointer<out CPointed>' to 'CPointer<__CFURL>?'.
w: file:///private/tmp/claude-501/s/375464240862/scratchpad/wt-proof/native/data/src/iosMain/kotlin/com/gamedistrict/promo/data/IosFiles.kt:139:36 Unchecked cast of 'CPointer<out CPointed>' to 'CPointer<__CFNumber>'.
data    iosSimulatorArm64Test    tests  24  failed 0  skipped 0
data    jvmTest                  tests  33  failed 0  skipped 0
data    testDebugUnitTest        tests  24  failed 0  skipped 0
data    testReleaseUnitTest      tests  24  failed 0  skipped 0
domain  iosSimulatorArm64Test    tests  10  failed 0  skipped 0
domain  jvmTest                  tests  10  failed 0  skipped 0
domain  testDebugUnitTest        tests  10  failed 0  skipped 0
domain  testReleaseUnitTest      tests  10  failed 0  skipped 0
sdk     iosSimulatorArm64Test    tests  63  failed 0  skipped 0
sdk     jvmTest                  tests  63  failed 0  skipped 0
sdk     testDebugUnitTest        tests  63  failed 0  skipped 0
sdk     testReleaseUnitTest      tests  63  failed 0  skipped 0
TOTAL tests 397 failed 0
```
