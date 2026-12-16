#!/bin/bash
# Spike criteria 2 and 6: dexes only the core's own classes from the Unity AAR (kotlin-stdlib on the
# classpath, not in the output) and shows any D8 warning, such as unreadable Kotlin metadata.
set -u
HERE="$(cd "$(dirname "$0")" && pwd)"; NATIVE="$HERE/../.."
SDK="${ANDROID_HOME:-$HOME/Library/Android/sdk}"
D8="$(ls -d "$SDK"/build-tools/*/ | sort -V | tail -1)d8"
STDLIB=$(find ~/.gradle/caches/modules-2 -name "kotlin-stdlib-$(grep '^kotlinLibraries' "$NATIVE/gradle/libs.versions.toml" | cut -d'"' -f2).jar" | head -1)
OUT="$(mktemp -d)"
python3 "$HERE/pack_unity_aar.py" "$NATIVE" "$NATIVE/build/unity/gdpromo-core.aar" || exit 1
unzip -q -o "$NATIVE/build/unity/gdpromo-core.aar" classes.jar -d "$OUT"
echo "d8: $D8"; echo "stdlib on classpath: $(basename "$STDLIB")"
"$D8" --release --min-api 25 --lib "$SDK/platforms/android-37.0/android.jar" --classpath "$STDLIB" --output "$OUT" "$OUT/classes.jar" > "$OUT/d8.log" 2>&1; rc=$?
echo "d8 exit: $rc"; echo "d8 warnings: $(grep -c -E '^(Warning|Info|Error)' "$OUT/d8.log")"; grep -E '^(Warning|Error)' "$OUT/d8.log" | sort -u | head -5
echo "OWN_DEX_BYTES=$(stat -f %z "$OUT/classes.dex")"
exit $rc
