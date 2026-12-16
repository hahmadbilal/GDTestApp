#!/bin/bash
# Spike criterion 15: clean build of the Unity AAR inputs and the XCFramework. Run from the repo root.
set -e
cd native
export JAVA_HOME=/opt/homebrew/opt/openjdk@17
./gradlew --no-daemon -q clean
./gradlew --no-daemon -q :model:assembleRelease :domain:assembleRelease :data:assembleRelease :sdk:assembleRelease :sdk:assembleGDPromoCoreReleaseXCFramework 2>&1 | grep -v -E 'SDK XML|could not open|^warning:' || true
ls -la sdk/build/outputs/aar/sdk-release.aar
ls -d sdk/build/XCFrameworks/release/GDPromoCore.xcframework
