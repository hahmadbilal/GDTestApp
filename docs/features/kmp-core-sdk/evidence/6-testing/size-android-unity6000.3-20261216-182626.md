Proof for: NFR-02 Android size: Unity 6000.3.6f1 IL2CPP ARM64 sample APK with vs without the KMP core (pre-shrunk AAR), minify off and on
Date: 2026-12-16 18:26   Commit/build: 419c3b326235a3afcad89506e1abbb9933919e66   Produced by: local run on Games-MacBook-Pro-2.local (Darwin)
How to reproduce: git checkout 419c3b326235 && bash -c bash native/tools/unity/stage_kmp.sh --shrunk >/dev/null && bash native/tools/unity/android_size.sh /private/tmp/claude-501/s/375464240862/scratchpad/size-proof 6000.3.6f1

| Field | Value |
|---|---|
| Result | **PASS** (exit 0) |
| Branch | HEAD |
| Working tree | clean |
| Duration | 351.5s |

## Output
```
core AAR: gdpromo-core-min.aar
BUILD optionA-nominify: unity exit 0 [GDPromo] size build kmp=False minify=False ok=True
BUILD optionA-minify: unity exit 0 [GDPromo] size build kmp=False minify=True ok=True
BUILD kmp-nominify: unity exit 0 [GDPromo] size build kmp=True minify=False ok=True
BUILD kmp-minify: unity exit 0 [GDPromo] size build kmp=True minify=True ok=True
kotlin-stdlib Gradle dependency: not added
== nominify
file size: optionA 22105968, kmp 22160556, ADDED_FILE_BYTES_nominify=54588
download size: optionA 21454600, kmp 21509409, ADDED_DOWNLOAD_BYTES_nominify=54809
apkanalyzer apk compare (old new diff path), entries that changed by more than 1 KB:
6460316	6585488	125172	/classes.dex
22105968	22160556	54588	/
== minify
file size: optionA 20178877, kmp 20229909, ADDED_FILE_BYTES_minify=51032
download size: optionA 19541924, kmp 19591570, ADDED_DOWNLOAD_BYTES_minify=49646
apkanalyzer apk compare (old new diff path), entries that changed by more than 1 KB:
1018596	1131660	113064	/classes.dex
20178877	20229909	51032	/

Warning: SDK processing. This version only understands SDK XML versions up to 3 but an SDK XML file of version 4 was encountered. This can happen if you use versions of Android Studio and the command-line tools that were released at different times.
w: file:///private/tmp/claude-501/s/375464240862/scratchpad/wt-proof-98749/native/data/src/iosMain/kotlin/com/gamedistrict/promo/data/IosFiles.kt:132:59 Unchecked cast of 'CPointer<out CPointed>' to 'CPointer<__CFURL>?'.
w: file:///private/tmp/claude-501/s/375464240862/scratchpad/wt-proof-98749/native/data/src/iosMain/kotlin/com/gamedistrict/promo/data/IosFiles.kt:146:36 Unchecked cast of 'CPointer<out CPointed>' to 'CPointer<__CFNumber>'.
w: file:///private/tmp/claude-501/s/375464240862/scratchpad/wt-proof-98749/native/data/src/iosMain/kotlin/com/gamedistrict/promo/data/IosFiles.kt:132:59 Unchecked cast of 'CPointer<out CPointed>' to 'CPointer<__CFURL>?'.
w: file:///private/tmp/claude-501/s/375464240862/scratchpad/wt-proof-98749/native/data/src/iosMain/kotlin/com/gamedistrict/promo/data/IosFiles.kt:146:36 Unchecked cast of 'CPointer<out CPointed>' to 'CPointer<__CFNumber>'.
w: file:///private/tmp/claude-501/s/375464240862/scratchpad/wt-proof-98749/native/data/src/iosMain/kotlin/com/gamedistrict/promo/data/IosFiles.kt:132:59 Unchecked cast of 'CPointer<out CPointed>' to 'CPointer<__CFURL>?'.
w: file:///private/tmp/claude-501/s/375464240862/scratchpad/wt-proof-98749/native/data/src/iosMain/kotlin/com/gamedistrict/promo/data/IosFiles.kt:146:36 Unchecked cast of 'CPointer<out CPointed>' to 'CPointer<__CFNumber>'.
```
