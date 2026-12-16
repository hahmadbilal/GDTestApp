#!/bin/bash
# Spike criterion 6: count duplicate-class and Kotlin-metadata messages in the Unity IL2CPP + R8 (minify on)
# build logs with the core, from the size runs. Fails if any log is missing or has a match.
# Usage: r8_build_check.sh <scratch-dir> (the one given to android_size.sh; plain and shrunk runs under size/ and size-shrunk/)
S="$1"
rc=0
for f in $S/size/size-logs-2022.3.62f2/kmp-minify.log $S/size/size-logs-6000.3.6f1/kmp-minify.log \
         $S/size-shrunk/size-logs-2022.3.62f2/kmp-minify.log $S/size-shrunk/size-logs-6000.3.6f1/kmp-minify.log; do
  [ -f "$f" ] || { echo "MISSING $f"; rc=1; continue; }
  dup=$(grep -c -i 'Duplicate class' "$f"); meta=$(grep -c -i -E 'kotlin metadata|malformed kotlin|Unexpected kotlin' "$f")
  ok=$(grep -h '\[GDPromo\] size build' "$f" | head -1)
  base=$(dirname "$(dirname "$f")"); v=$(basename "$(dirname "$f")" | sed 's/size-logs-//')
  map="$base/size-apks-$v/kmp-minify_mapping.txt"; r8=0; [ -s "$map" ] && r8=1
  agp=$(grep -h -o -m1 -E "com.android.application' version '[0-9.]+'" "$base/size-$v/Library/Bee/Android/Prj/IL2CPP/Gradle/settings.gradle" "$base/size-$v/Library/Bee/Android/Prj/IL2CPP/Gradle/build.gradle" 2>/dev/null | head -1)
  echo "$f"
  echo "  $ok | R8 mapping written: $r8 ($(wc -c < "$map" 2>/dev/null | tr -d " ") bytes) | duplicate-class lines: $dup | kotlin-metadata lines: $meta | $agp"
  [ "$dup" = 0 ] && [ "$meta" = 0 ] && [ "$r8" -gt 0 ] || rc=1
done
exit $rc
