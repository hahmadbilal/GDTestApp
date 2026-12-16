#!/bin/bash
# Spike criterion 2, agreed method: the Unity sample (IL2CPP, ARM64) built with Unity 6000.3.6f1
# without the core (option A) and with it (B1), each with minify off and on, compared with apkanalyzer.
# Works on a scratch copy of the project; the real project is not touched. Run stage_kmp.sh first.
# Usage: android_size.sh <scratch-dir> [unity-version]
set -u
WORK="$1"; V="${2:-6000.3.6f1}"
HERE="$(cd "$(dirname "$0")" && pwd)"; SRC="$HERE/../../../unity"
EDITOR="/Applications/Unity/Hub/Editor/$V"
UNITY="$EDITOR/Unity.app/Contents/MacOS/Unity"
SDKTOOLS="$(ls -d "$EDITOR"/PlaybackEngines/AndroidPlayer/SDK/cmdline-tools/*/bin | sort -V | tail -1)"
export JAVA_HOME="$EDITOR/PlaybackEngines/AndroidPlayer/OpenJDK"
P="$WORK/size-$V"; OUT="$WORK/size-apks-$V"; LOGS="$WORK/size-logs-$V"; mkdir -p "$OUT" "$LOGS"
CORE="Packages/com.gamedistrict.promo/Plugins/Android/KmpCore"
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
ls "$P/$CORE"/gdpromo-core*.aar > /dev/null 2>&1 || { echo "core AAR not staged; run stage_kmp.sh"; exit 1; }
echo "core AAR: $(cd "$P/$CORE" && ls gdpromo-core*.aar)"
mv "$P/$CORE" "$WORK/KmpCore.parked"; mv "$P/$CORE.meta" "$WORK/KmpCore.meta.parked" 2>/dev/null
build() { # name kmp minify
  "$UNITY" -batchmode -quit -projectPath "$P" -buildTarget Android -executeMethod GameDistrict.Promo.Sample.Editor.BuildKmpSpike.AndroidSize \
    -gdpKmp "$2" -gdpMinify "$3" -gdpOut "$OUT/$1.apk" -logFile "$LOGS/$1.log" > /dev/null 2>&1
  echo "BUILD $1: unity exit $? $(grep -h '\[GDPromo\] size build' "$LOGS/$1.log" | head -1)"
}
build optionA-nominify 0 0
build optionA-minify 0 1
mv "$WORK/KmpCore.parked" "$P/$CORE"; mv "$WORK/KmpCore.meta.parked" "$P/$CORE.meta" 2>/dev/null
build kmp-nominify 1 0
build kmp-minify 1 1
grep -h 'added org.jetbrains' "$LOGS"/kmp-*.log | sort -u | grep . || echo 'kotlin-stdlib Gradle dependency: not added'
A="$SDKTOOLS/apkanalyzer"
for m in nominify minify; do
  a="$OUT/optionA-$m.apk"; b="$OUT/kmp-$m.apk"
  [ -f "$a" ] && [ -f "$b" ] || { echo "missing APK for $m"; continue; }
  fa=$("$A" apk file-size "$a"); fb=$("$A" apk file-size "$b")
  da=$("$A" apk download-size "$a"); db=$("$A" apk download-size "$b")
  echo "== $m"
  echo "file size: optionA $fa, kmp $fb, ADDED_FILE_BYTES_$m=$((fb-fa))"
  echo "download size: optionA $da, kmp $db, ADDED_DOWNLOAD_BYTES_$m=$((db-da))"
  echo "apkanalyzer apk compare (old new diff path), entries that changed by more than 1 KB:"
  "$A" apk compare --different-only "$a" "$b" | awk '$3 > 1024 || $3 < -1024' | sort -k3 -n -r | head -15
done
