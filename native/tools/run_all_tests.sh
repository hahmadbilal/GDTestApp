#!/bin/bash
# Every KMP test on JVM, Android unit runner and iOS simulator, after a clean. Run from the repo root.
set -e
cd native
export JAVA_HOME=/opt/homebrew/opt/openjdk@17
./gradlew --no-daemon -q clean
./gradlew --no-daemon -q --continue :model:allTests :domain:allTests :data:allTests :sdk:allTests :domain:testDebugUnitTest :data:testDebugUnitTest :sdk:testDebugUnitTest 2>&1 | grep -v -E 'SDK XML|could not open|^warning:' || true
python3 tools/test_summary.py
python3 tools/test_summary.py | grep -q 'TOTAL tests [0-9]* failed 0$'
