#!/bin/bash
# Public API dump (G5): writes api/*.api from the built artifacts, so a review sees any API change as a diff.
# No extra Gradle plugin: javap for the Kotlin/Java surface, the framework's ObjC header for iOS,
# and the C ABI plus public C# types for Unity. Run after :sdk:assembleRelease and the release XCFramework.
# Usage: api_dump.sh [--check]   (--check: fail if the dump differs from the committed files)
set -eu
HERE="$(cd "$(dirname "$0")" && pwd)"; ROOT="$HERE/../.."; NATIVE="$ROOT/native"; OUT="$ROOT/api"
PKG="$ROOT/unity/Packages/com.gamedistrict.promo"
TMP="$(mktemp -d)"; trap 'rm -rf "$TMP"' EXIT
JAR="$NATIVE/sdk/build/intermediates/compile_library_classes_jar/release/bundleLibCompileToJarRelease/classes.jar"
HDR="$NATIVE/sdk/build/XCFrameworks/release/GDPromoCore.xcframework/ios-arm64/GDPromoCore.framework/Headers/GDPromoCore.h"
[ -f "$JAR" ] && [ -f "$HDR" ] || { echo "build :sdk:assembleRelease and :sdk:assembleGDPromoCoreReleaseXCFramework first"; exit 2; }
mkdir -p "$TMP/api" "$TMP/classes"
( cd "$TMP/classes" && unzip -q "$JAR" 'com/gamedistrict/promo/*.class' )
# Bytecode marks Kotlin `internal` types public, so take the type names declared public in :sdk's sources.
PUBLIC=$(grep -hE '^(@[A-Za-z]+(\([^)]*\))? +)*(data |fun |sealed |abstract |open )?(class|object|interface) [A-Z]' \
  "$NATIVE"/sdk/src/commonMain/kotlin/com/gamedistrict/promo/*.kt "$NATIVE"/sdk/src/androidMain/kotlin/com/gamedistrict/promo/*.kt \
  | sed -E 's/.*(class|object|interface) ([A-Za-z0-9]+).*/\2/' | sort -u)
CLASSES=$(cd "$TMP/classes" && for t in $PUBLIC; do find com/gamedistrict/promo -maxdepth 1 \( -name "$t.class" -o -name "$t\$*.class" \); done \
  | sed 's/\.class$//; s|/|.|g' | sort)
"${JAVA_HOME:-/opt/homebrew/opt/openjdk@17}/bin/javap" -public -cp "$TMP/classes" $CLASSES | grep -v '^Compiled from' > "$TMP/api/android.api"
grep -v '^//\|^$' "$HDR" | sed 's/ __attribute__((swift_name("[^"]*")))//g' > "$TMP/api/ios-objc.api"
{
  echo "// C ABI (Plugins/iOS/GDPromoCoreBridge.mm)"
  sed -n '/^#if __has_include/,/^#else/p' "$PKG/Plugins/iOS/GDPromoCoreBridge.mm" | grep '^extern "C"' | sed 's/ {.*//; s/)$/);/'
  for f in GDPromo.cs GDPromoSettings.cs; do
    echo; echo "// C# ($f)"
    grep -E '^\s*public ' "$PKG/Runtime/$f" | sed 's/^ *//; s/ *=>.*//; s/ *{.*//; s/ *=.*;//'
  done
} > "$TMP/api/unity.api"
if [ "${1:-}" = "--check" ]; then
  diff -ru "$OUT" "$TMP/api" && echo "API dump unchanged"
else
  mkdir -p "$OUT"; cp "$TMP/api/"*.api "$OUT/"; wc -l "$OUT"/*.api
fi
