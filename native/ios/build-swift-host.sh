#!/bin/bash
# Builds the Swift facade plus the spike host for the iOS simulator against the release XCFramework.
set -e
cd "$(dirname "$0")"
X=../sdk/build/XCFrameworks/release/GDPromoCore.xcframework/ios-arm64_x86_64-simulator
OUT="${1:-build}"; mkdir -p "$OUT"
xcrun --sdk iphonesimulator swiftc -target arm64-apple-ios14.0-simulator -O -F "$X" -framework GDPromoCore -lc++ \
  GDPromo/GDPromo.swift SpikeHost/main.swift -o "$OUT/swift-host"
# The device slice must also type-check at the iOS 12.0 deployment target.
xcrun --sdk iphoneos swiftc -target arm64-apple-ios12.0 -typecheck -F ../sdk/build/XCFrameworks/release/GDPromoCore.xcframework/ios-arm64 GDPromo/GDPromo.swift
echo "built $OUT/swift-host"
