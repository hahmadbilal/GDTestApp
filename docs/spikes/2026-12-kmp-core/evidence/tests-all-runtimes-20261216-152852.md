Proof for: spike criterion 8 and the show/close port: every KMP test on JVM, Android unit runner and iOS simulator
Date: 2026-12-16 15:28   Commit/build: 72b5df11b0bb7dc978cdca00636692ae19324a84   Produced by: local run on Games-MacBook-Pro-2.local (Darwin)
How to reproduce: git checkout 72b5df11b0bb && bash /private/tmp/claude-501/s/375464240862/scratchpad/alltests.sh

| Field | Value |
|---|---|
| Result | **PASS** (exit 0) |
| Branch | HEAD |
| Working tree | clean |
| Duration | 49.8s |

## Output
```
data    iosSimulatorArm64Test    tests  24  failed 0  skipped 0
data    jvmTest                  tests  29  failed 0  skipped 0
data    testDebugUnitTest        tests  24  failed 0  skipped 0
data    testReleaseUnitTest      tests  24  failed 0  skipped 0
domain  iosSimulatorArm64Test    tests  10  failed 0  skipped 0
domain  jvmTest                  tests  10  failed 0  skipped 0
domain  testDebugUnitTest        tests  10  failed 0  skipped 0
domain  testReleaseUnitTest      tests  10  failed 0  skipped 0
sdk     iosSimulatorArm64Test    tests  15  failed 0  skipped 0
sdk     jvmTest                  tests  15  failed 0  skipped 0
sdk     testDebugUnitTest        tests  15  failed 0  skipped 0
sdk     testReleaseUnitTest      tests  15  failed 0  skipped 0
TOTAL tests 201 failed 0
```
