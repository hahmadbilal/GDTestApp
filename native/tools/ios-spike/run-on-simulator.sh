#!/bin/bash
# Spike criteria 9 and 11: builds the ObjC host and the Swift-facade host for the iOS simulator,
# runs each on the booted simulator against a local stand-in for /v1/promo, and prints what both sides saw.
set -u
HERE="$(cd "$(dirname "$0")" && pwd)"
X="$HERE/../../sdk/build/XCFrameworks/release/GDPromoCore.xcframework/ios-arm64_x86_64-simulator"
OUT="$(mktemp -d)"
xcrun --sdk iphonesimulator clang -arch arm64 -mios-simulator-version-min=14.0 -fobjc-arc -Os "$HERE/host.m" -F"$X" -framework GDPromoCore -framework UIKit -lc++ -o "$OUT/objc-host" || exit 1
"$HERE/../../ios/build-swift-host.sh" "$OUT" > /dev/null || exit 1
PORT=18931
rc=0
for h in objc-host swift-host; do
  python3 -I "$HERE/server.py" $PORT > "$OUT/server.log" 2>&1 & SERVER=$!
  sleep 1
  echo "=== $h"
  xcrun simctl spawn booted "$OUT/$h" "http://127.0.0.1:$PORT/" || rc=1
  kill $SERVER; wait $SERVER 2>/dev/null
  echo "--- server saw:"; cat "$OUT/server.log"
done
exit $rc
