Proof for: spike criterion 8 (all ported logic: parser, sanitizer, JSON, URL/backoff/error rules, variant assigner, HTTP over real sockets, engine)
Date: 2026-12-16 13:10   Commit/build: 873ab32f5eadf0e6e734749dc1adc7aaa30cb474   Produced by: local run on Games-MacBook-Pro-2.local (Darwin)
How to reproduce: git checkout 873ab32f5ead && bash -c cd native && rm -rf */build/test-results && ./gradlew --no-daemon -q --rerun-tasks jvmTest testDebugUnitTest iosSimulatorArm64Test && python3 tools/test_summary.py

| Field | Value |
|---|---|
| Result | **PASS** (exit 0) |
| Branch | chore/spike-kmp-core |
| Working tree | clean |
| Duration | 39.6s |

## Output
```
data    iosSimulatorArm64Test    tests  24  failed 0  skipped 0
data    jvmTest                  tests  29  failed 0  skipped 0
data    testDebugUnitTest        tests  24  failed 0  skipped 0
domain  iosSimulatorArm64Test    tests  10  failed 0  skipped 0
domain  jvmTest                  tests  10  failed 0  skipped 0
domain  testDebugUnitTest        tests  10  failed 0  skipped 0
sdk     iosSimulatorArm64Test    tests  13  failed 0  skipped 0
sdk     jvmTest                  tests  13  failed 0  skipped 0
sdk     testDebugUnitTest        tests  13  failed 0  skipped 0
TOTAL tests 146 failed 0

Warning: SDK processing. This version only understands SDK XML versions up to 3 but an SDK XML file of version 4 was encountered. This can happen if you use versions of Android Studio and the command-line tools that were released at different times.
warning: could not open '/Users/gamedistrict/.konan/kotlin-native-prebuilt-macos-aarch64-2.4.0/klib/cache/ios_simulator_arm64-gSTATIC-system/stdlib-cache/bin/libstdlib-cache.a(libstdlib-cache.a.o)'
warning: could not open '/Users/gamedistrict/.konan/kotlin-native-prebuilt-macos-aarch64-2.4.0/klib/cache/ios_simulator_arm64-gSTATIC-system/stdlib-cache/bin/libstdlib-cache.a(libstdlib-cache.a.o)'
warning: could not open '/Users/gamedistrict/.konan/kotlin-native-prebuilt-macos-aarch64-2.4.0/klib/cache/ios_simulator_arm64-gSTATIC-system/stdlib-cache/bin/libstdlib-cache.a(libstdlib-cache.a.o)'
```
