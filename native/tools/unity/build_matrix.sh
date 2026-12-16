#!/bin/bash
# Spike criteria 5 and 6: builds the GDPROMO_KMP sample with one Unity editor in a scratch copy of the
# project (the real project's version files are never touched), for Android (APK) and iOS (Xcode
# project compiled for the simulator). Run native/tools/unity/stage_kmp.sh first.
# Usage: build_matrix.sh <unity-version> <scratch-dir>
set -u
V="$1"; WORK="$2"
HERE="$(cd "$(dirname "$0")" && pwd)"; SRC="$HERE/../../../unity"
UNITY="/Applications/Unity/Hub/Editor/$V/Unity.app/Contents/MacOS/Unity"
P="$WORK/project-$V"; LOGS="$WORK/logs-$V"; mkdir -p "$LOGS"
rsync -a --delete --exclude Library --exclude Temp --exclude Logs --exclude UserSettings --exclude Builds --exclude obj "$SRC/" "$P/"
# Unity treats a project without ProjectVersion.txt as new and adds its default packages (e.g. legacy Unity Ads on 2022.3); pin it instead.
printf "m_EditorVersion: %s\n" "$V" > "$P/ProjectSettings/ProjectVersion.txt"
# Pin the editor's own bundled versions of the two non-module packages.
case "$V" in
  2022.3.*) UGUI=1.0.0; UTF=1.1.33 ;;
  6000.3.*) UGUI=2.0.0; UTF=1.6.0 ;;
  *) UGUI=""; UTF="" ;;
esac
if [ -n "$UGUI" ]; then
  python3 - "$P/Packages/manifest.json" "$UGUI" "$UTF" <<'PY'
import json, sys
p, ugui, utf = sys.argv[1:]
m = json.load(open(p)); m["dependencies"]["com.unity.ugui"] = ugui; m["dependencies"]["com.unity.test-framework"] = utf
json.dump(m, open(p, "w"), indent=2)
PY
  rm -f "$P/Packages/packages-lock.json"
fi
result() { echo "RESULT $V $1: $2"; }
"$UNITY" -batchmode -quit -projectPath "$P" -buildTarget Android -executeMethod GameDistrict.Promo.Sample.Editor.BuildKmpSpike.Android -logFile "$LOGS/android.log" > /dev/null 2>&1
rc=$?; result android "unity exit $rc; $(grep -h 'KMP spike build' "$LOGS/android.log" | head -1)"
grep -h -E 'error CS[0-9]+|What went wrong|Duplicate class' -A2 "$LOGS/android.log" | head -8
"$UNITY" -batchmode -quit -projectPath "$P" -buildTarget iOS -executeMethod GameDistrict.Promo.Sample.Editor.BuildKmpSpike.IosSimulator -logFile "$LOGS/ios.log" > /dev/null 2>&1
rc=$?; result ios-unity "unity exit $rc; $(grep -h 'KMP spike build' "$LOGS/ios.log" | head -1)"
grep -h -E 'error CS[0-9]+' "$LOGS/ios.log" | head -5
if [ -d "$P/Builds/kmp/iOS-sim/Unity-iPhone.xcodeproj" ]; then
  echo "xcframework in Xcode project: $(grep -c 'GDPromoCore.xcframework in Frameworks' "$P/Builds/kmp/iOS-sim/Unity-iPhone.xcodeproj/project.pbxproj")"
  xcodebuild -project "$P/Builds/kmp/iOS-sim/Unity-iPhone.xcodeproj" -scheme Unity-iPhone -configuration Release -sdk iphonesimulator -arch arm64 \
    -derivedDataPath "$WORK/dd-$V" CODE_SIGNING_ALLOWED=NO > "$LOGS/xcodebuild.log" 2>&1
  rc=$?; result ios-xcode "xcodebuild exit $rc; $(grep -h -E '\*\* BUILD (SUCCEEDED|FAILED)' "$LOGS/xcodebuild.log" | tail -1)"
  grep -h -E 'error:|Undefined symbol' "$LOGS/xcodebuild.log" | sort -u | head -8
fi
ls -l "$P/Builds/kmp" 2>/dev/null
