#!/bin/bash
# Spike criterion 1 on the Unity sample: device (arm64) Xcode projects built by Unity without the core
# (option A) and with it (B1), compiled unsigned in Release with xcodebuild, then compared:
# whole .app, UnityFramework binary (where the static core is linked), and both stripped.
# No App Thinning report: that needs a signed archive export. Real project untouched; run stage_kmp.sh first.
# Usage: ios_size.sh <scratch-dir> [unity-version]
set -u
WORK="$1"; V="${2:-6000.3.6f1}"
HERE="$(cd "$(dirname "$0")" && pwd)"; SRC="$HERE/../../../unity"
UNITY="/Applications/Unity/Hub/Editor/$V/Unity.app/Contents/MacOS/Unity"
P="$WORK/size-$V"; OUT="$WORK/size-ios-$V"; LOGS="$WORK/size-logs-$V"; mkdir -p "$OUT" "$LOGS"
CORE="Packages/com.gamedistrict.promo/Plugins/iOS/KmpCore"
rsync -a --delete --exclude Library --exclude Temp --exclude Logs --exclude UserSettings --exclude Builds --exclude obj "$SRC/" "$P/"
# Unity treats a project without ProjectVersion.txt as new and adds its default packages (e.g. legacy Unity Ads on 2022.3); pin it instead.
printf "m_EditorVersion: %s\n" "$V" > "$P/ProjectSettings/ProjectVersion.txt"
case "$V" in 2022.3.*) UGUI=1.0.0; UTF=1.1.33 ;; 6000.3.*) UGUI=2.0.0; UTF=1.6.0 ;; *) UGUI="" ;; esac
if [ -n "$UGUI" ]; then
  python3 - "$P/Packages/manifest.json" "$UGUI" "$UTF" <<'PY'
import json, sys
p, ugui, utf = sys.argv[1:]
m = json.load(open(p)); m["dependencies"]["com.unity.ugui"] = ugui; m["dependencies"]["com.unity.test-framework"] = utf
json.dump(m, open(p, "w"), indent=2)
PY
  rm -f "$P/Packages/packages-lock.json"
fi
[ -d "$P/$CORE/GDPromoCore.xcframework" ] || { echo "core XCFramework not staged; run stage_kmp.sh"; exit 1; }
build() { # name kmp
  rm -rf "$OUT/$1"
  "$UNITY" -batchmode -quit -projectPath "$P" -buildTarget iOS -executeMethod GameDistrict.Promo.Sample.Editor.BuildKmpSpike.IosSize \
    -gdpKmp "$2" -gdpOut "$OUT/$1/xcode" -logFile "$LOGS/ios-$1.log" > /dev/null 2>&1
  echo "UNITY $1: exit $? $(grep -h '\[GDPromo\] size build ios' "$LOGS/ios-$1.log" | head -1)"
  xcodebuild -project "$OUT/$1/xcode/Unity-iPhone.xcodeproj" -scheme Unity-iPhone -configuration Release -sdk iphoneos -arch arm64 \
    -derivedDataPath "$OUT/$1/dd" CODE_SIGNING_ALLOWED=NO > "$LOGS/xcodebuild-$1.log" 2>&1
  echo "XCODE $1: exit $? $(grep -h -E '\*\* BUILD (SUCCEEDED|FAILED)' "$LOGS/xcodebuild-$1.log" | tail -1)"
}
mv "$P/$CORE" "$WORK/KmpCoreIos.parked"; mv "$P/$CORE.meta" "$WORK/KmpCoreIos.meta.parked" 2>/dev/null
build optionA 0
mv "$WORK/KmpCoreIos.parked" "$P/$CORE"; mv "$WORK/KmpCoreIos.meta.parked" "$P/$CORE.meta" 2>/dev/null
build kmp 1
measure() { # name -> prints app bytes, framework bytes, stripped framework bytes
  local app; app=$(find "$OUT/$1/dd/Build/Products/Release-iphoneos" -maxdepth 1 -name '*.app' | head -1)
  local fw="$app/Frameworks/UnityFramework.framework/UnityFramework"
  cp "$fw" "$OUT/$1/UnityFramework.stripped"; xcrun strip -x "$OUT/$1/UnityFramework.stripped" 2>/dev/null
  echo "$(find "$app" -type f -exec stat -f %z {} + | awk '{s+=$1} END {print s}') $(stat -f %z "$fw") $(stat -f %z "$OUT/$1/UnityFramework.stripped")"
}
read -r a_app a_fw a_fs <<< "$(measure optionA)"; read -r b_app b_fw b_fs <<< "$(measure kmp)"
echo "app bundle bytes: optionA $a_app, kmp $b_app, ADDED_APP_BYTES=$((b_app-a_app))"
echo "UnityFramework bytes: optionA $a_fw, kmp $b_fw, ADDED_FRAMEWORK_BYTES=$((b_fw-a_fw))"
echo "UnityFramework stripped (strip -x): optionA $a_fs, kmp $b_fs, ADDED_STRIPPED_BYTES=$((b_fs-a_fs))"
echo "architectures: $(lipo -archs "$(find "$OUT/kmp/dd/Build/Products/Release-iphoneos" -maxdepth 1 -name '*.app' | head -1)/Frameworks/UnityFramework.framework/UnityFramework")"
echo "deployment target: $(otool -l "$(find "$OUT/kmp/dd/Build/Products/Release-iphoneos" -maxdepth 1 -name '*.app' | head -1)/Frameworks/UnityFramework.framework/UnityFramework" | grep -A3 LC_BUILD_VERSION | grep minos | xargs)"
