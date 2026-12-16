#!/bin/bash
# Spike criterion 1: links a minimal iOS arm64 app with and without GDPromoCore at the given
# deployment target and reports the stripped, dead-stripped size the framework adds.
# Usage: link-size.sh [min-ios]   (run after :sdk:assembleGDPromoCoreReleaseXCFramework)
set -u
HERE="$(cd "$(dirname "$0")" && pwd)"
X="$HERE/../../sdk/build/XCFrameworks/release/GDPromoCore.xcframework/ios-arm64"
MIN="${1:-12.0}"
OUT="$(mktemp -d)"
SDK=$(xcrun --sdk iphoneos --show-sdk-path)
CC=(xcrun --sdk iphoneos clang -arch arm64 -isysroot "$SDK" -mios-version-min="$MIN" -fobjc-arc -Os -dead_strip)
"${CC[@]}" "$HERE/base.m" -framework UIKit -o "$OUT/base" || exit 1
"${CC[@]}" "$HERE/with.m" -F"$X" -framework GDPromoCore -framework UIKit -lc++ -o "$OUT/with" 2> "$OUT/link.log"; rc=$?
echo "link exit: $rc"; echo "linker messages (empty = none):"; cat "$OUT/link.log"
[ $rc -eq 0 ] || exit $rc
for f in base with; do xcrun strip -x "$OUT/$f"; done
echo "framework minos: $(otool -l "$X/GDPromoCore.framework/GDPromoCore" | grep -A3 LC_BUILD_VERSION | grep minos | sort -u | xargs)"
echo "linked app minos: $(otool -l "$OUT/with" | grep -A3 LC_BUILD_VERSION | grep minos | xargs)"
b=$(stat -f %z "$OUT/base"); w=$(stat -f %z "$OUT/with")
echo "base app bytes: $b"; echo "app with GDPromoCore bytes: $w"
echo "ADDED_BYTES_ARM64=$((w-b))"
