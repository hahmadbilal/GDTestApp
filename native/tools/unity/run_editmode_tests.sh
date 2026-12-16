#!/bin/bash
# Runs the package's EditMode tests in a scratch copy of the Unity project (real project untouched).
# Usage: run_editmode_tests.sh <scratch-dir> <unity-version> [test-filter]
set -u
WORK="$1"; V="$2"; FILTER="${3:-}"
HERE="$(cd "$(dirname "$0")" && pwd)"; SRC="$HERE/../../../unity"
UNITY="/Applications/Unity/Hub/Editor/$V/Unity.app/Contents/MacOS/Unity"
P="$WORK/tests-$V"; mkdir -p "$WORK"
rsync -a --delete --exclude Library --exclude Temp --exclude Logs --exclude UserSettings --exclude Builds --exclude obj "$SRC/" "$P/"
printf "m_EditorVersion: %s\n" "$V" > "$P/ProjectSettings/ProjectVersion.txt"
args=(-batchmode -projectPath "$P" -runTests -testPlatform EditMode -testResults "$WORK/results-$V.xml" -logFile "$WORK/tests-$V.log")
[ -n "$FILTER" ] && args+=(-testFilter "$FILTER")
"$UNITY" "${args[@]}" > /dev/null 2>&1; rc=$?
python3 - "$WORK/results-$V.xml" <<'PY'
import sys, xml.etree.ElementTree as ET
r = ET.parse(sys.argv[1]).getroot()
print(f"Unity EditMode tests: total={r.get('total')} passed={r.get('passed')} failed={r.get('failed')} skipped={r.get('skipped')}")
for t in r.iter('test-case'):
    print(f"  {t.get('result'):7} {t.get('fullname')}")
PY
exit $rc
