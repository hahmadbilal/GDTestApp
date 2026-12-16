#!/bin/bash
# Builds HostApp (UIKit, no Unity) for the iOS simulator against the release XCFramework, with a dSYM,
# then strips the app binary so a crash must be symbolicated from the dSYM (criterion 10).
set -e
cd "$(dirname "$0")"
X=../sdk/build/XCFrameworks/release/GDPromoCore.xcframework/ios-arm64_x86_64-simulator
OUT="${1:-build}"; APP="$OUT/GDPromoHost.app"; rm -rf "$APP" "$OUT/GDPromoHost.app.dSYM"; mkdir -p "$APP"
# Object file kept in $OUT so dsymutil can read its debug info.
xcrun --sdk iphonesimulator swiftc -target arm64-apple-ios14.0-simulator -O -g -wmo -module-name GDPromoHost -F "$X" \
  -c GDPromo/GDPromo.swift HostApp/main.swift -o "$OUT/GDPromoHost.o"
xcrun --sdk iphonesimulator swiftc -target arm64-apple-ios14.0-simulator -g -F "$X" -framework GDPromoCore -lc++ \
  "$OUT/GDPromoHost.o" -o "$APP/GDPromoHost"
cp HostApp/Info.plist "$APP/Info.plist"
xcrun dsymutil "$APP/GDPromoHost" -o "$OUT/GDPromoHost.app.dSYM"
xcrun strip -S -x "$APP/GDPromoHost"
codesign -s - --force "$APP" > /dev/null
echo "built $APP and $OUT/GDPromoHost.app.dSYM (uuid $(xcrun dwarfdump --uuid "$OUT/GDPromoHost.app.dSYM" | awk '{print $2}'))"
