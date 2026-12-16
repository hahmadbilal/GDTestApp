#!/bin/bash
# Spike: builds the core and copies its binaries into the Unity package's Plugins folders for a
# GDPROMO_KMP build. The copies are git-ignored; the Unity package itself ships them later (ADR-0007).
# kotlin-stdlib is not copied: Editor/KmpGradleDependency.cs adds it as a Gradle dependency.
set -eu
HERE="$(cd "$(dirname "$0")" && pwd)"; NATIVE="$HERE/../.."; PKG="$NATIVE/../unity/Packages/com.gamedistrict.promo"
cd "$NATIVE"
./gradlew --no-daemon -q :model:assembleRelease :domain:assembleRelease :data:assembleRelease :sdk:assembleRelease :sdk:assembleGDPromoCoreReleaseXCFramework
python3 tools/android/pack_unity_aar.py . "$PKG/Plugins/Android/KmpCore/gdpromo-core.aar"
rm -rf "$PKG/Plugins/iOS/KmpCore/GDPromoCore.xcframework"; mkdir -p "$PKG/Plugins/iOS/KmpCore"
cp -R sdk/build/XCFrameworks/release/GDPromoCore.xcframework "$PKG/Plugins/iOS/KmpCore/"
ls -la "$PKG/Plugins/Android/KmpCore" "$PKG/Plugins/iOS/KmpCore"
