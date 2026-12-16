#!/bin/bash
# Builds UnityShellHost for the iOS simulator: the Unity plug-in's own .mm shell + bridge, linked against
# the release XCFramework, with a stub UnitySendMessage. Used for simulator QA of the Unity iOS path (S5).
set -e
cd "$(dirname "$0")"
X=../sdk/build/XCFrameworks/release/GDPromoCore.xcframework/ios-arm64_x86_64-simulator
[ -d "$X" ] || (cd .. && ./gradlew --offline -q :sdk:assembleGDPromoCoreReleaseXCFramework) # a clean checkout has none yet
PLUGIN=../../unity/Packages/com.gamedistrict.promo/Plugins/iOS
OUT="${1:-build}"; APP="$OUT/GDPromoShellHost.app"; rm -rf "$APP"; mkdir -p "$APP"
# The plug-in sources at the Unity 2022.3 minimum (iOS 12.0) with warnings as errors; the Xcode 27 SDK's
# "libc++ no longer supports this platform" notice is the SDK's, not ours, so only that warning is off.
for f in GDPromoCoreBridge GDPromoShell; do
  xcrun --sdk iphonesimulator clang++ -target arm64-apple-ios12.0-simulator -fobjc-arc -std=c++17 -Wall -Werror -Wno-#warnings -O1 -g \
    -F "$X" -I "$PLUGIN" -c "$PLUGIN/$f.mm" -o "$OUT/$f.o"
done
# The harness uses scenes, so iOS 13.
xcrun --sdk iphonesimulator clang++ -target arm64-apple-ios13.0-simulator -fobjc-arc -std=c++17 -Wall -Werror -Wno-#warnings -O1 -g \
  -c UnityShellHost/main.mm -o "$OUT/ShellHostMain.o"
xcrun --sdk iphonesimulator clang++ -target arm64-apple-ios13.0-simulator -F "$X" "$OUT/GDPromoCoreBridge.o" "$OUT/GDPromoShell.o" "$OUT/ShellHostMain.o" \
  -framework GDPromoCore -framework UIKit -framework StoreKit -framework QuartzCore -framework CoreGraphics -o "$APP/GDPromoShellHost"
cp UnityShellHost/Info.plist "$APP/Info.plist"
codesign -s - --force "$APP" > /dev/null
echo "built $APP"
