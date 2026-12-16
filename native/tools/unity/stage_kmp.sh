#!/bin/bash
# Spike: builds the core and copies its binaries into the Unity package's Plugins folders for a
# GDPROMO_KMP build. The copies are git-ignored; the Unity package itself ships them later (ADR-0007).
# Default: kotlin-stdlib is not copied; Editor/KmpGradleDependency.cs adds it as a Gradle dependency.
# --shrunk (ADR-0002 §5, way out b): stages gdpromo-core-min.aar instead, R8-shrunk at library build time
# with the stdlib parts it uses renamed into our package; the game then needs no kotlin-stdlib at all
# (KmpGradleDependency only reacts to gdpromo-core.aar). The R8 mapping goes to native/build/spike/.
# Usage: stage_kmp.sh [--shrunk]
set -eu
SHRUNK=0; [ "${1:-}" = "--shrunk" ] && SHRUNK=1
HERE="$(cd "$(dirname "$0")" && pwd)"; NATIVE="$HERE/../.."; PKG="$NATIVE/../unity/Packages/com.gamedistrict.promo"
cd "$NATIVE"
./gradlew --no-daemon -q :model:assembleRelease :domain:assembleRelease :data:assembleRelease :sdk:assembleRelease :sdk:assembleGDPromoCoreReleaseXCFramework
AAR_DIR="$PKG/Plugins/Android/KmpCore"; rm -f "$AAR_DIR"/gdpromo-core*.aar "$AAR_DIR"/gdpromo-core*.aar.meta
if [ "$SHRUNK" = 1 ]; then
  STDLIB=$(ls ~/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlin/kotlin-stdlib/2.2.21/*/kotlin-stdlib-2.2.21.jar | head -1)
  python3 tools/android/pack_unity_aar.py . build/spike/gdpromo-core.aar
  python3 tools/android/shrink_unity_aar.py build/spike/gdpromo-core.aar "$STDLIB" \
    "$HOME/Library/Android/sdk/platforms/android-37.0/android.jar" "$AAR_DIR/gdpromo-core-min.aar" build/spike/gdpromo-core-min-mapping.txt
else
  python3 tools/android/pack_unity_aar.py . "$AAR_DIR/gdpromo-core.aar"
fi
rm -rf "$PKG/Plugins/iOS/KmpCore/GDPromoCore.xcframework"; mkdir -p "$PKG/Plugins/iOS/KmpCore"
cp -R sdk/build/XCFrameworks/release/GDPromoCore.xcframework "$PKG/Plugins/iOS/KmpCore/"
ls -la "$PKG/Plugins/Android/KmpCore" "$PKG/Plugins/iOS/KmpCore"
