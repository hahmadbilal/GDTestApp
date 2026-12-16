Proof for: spike criterion 2, agreed method: Unity 6000.3.6f1 sample, IL2CPP ARM64, option A vs B1, minify off and on, apkanalyzer
Date: 2026-12-16 14:18   Commit/build: ee5c99ba394199f16778b41ecfe538ce3eaa1731   Produced by: local run on Games-MacBook-Pro-2.local (Darwin)
How to reproduce: git checkout ee5c99ba3941 && bash native/tools/unity/android_size.sh /private/tmp/claude-501/s/375464240862/scratchpad/size 6000.3.6f1

| Field | Value |
|---|---|
| Result | **PASS** (exit 0) |
| Branch | chore/spike-kmp-core |
| Working tree | clean |
| Duration | 482.6s |

## Output
```
BUILD optionA-nominify: unity exit 0 [GDPromo] size build kmp=False minify=False ok=True
BUILD optionA-minify: unity exit 0 [GDPromo] size build kmp=False minify=True ok=True
BUILD kmp-nominify: unity exit 0 [GDPromo] size build kmp=True minify=False ok=True
BUILD kmp-minify: unity exit 0 [GDPromo] size build kmp=True minify=True ok=True
[GDPromo] added org.jetbrains.kotlin:kotlin-stdlib:2.2.21 for the KMP core
== nominify
file size: optionA 28450877, kmp 28578760, ADDED_FILE_BYTES_nominify=127883
download size: optionA 27555857, kmp 27680843, ADDED_DOWNLOAD_BYTES_nominify=124986
apkanalyzer apk compare (old new diff path), entries that changed by more than 1 KB:
7694764	8006632	311868	/classes.dex
28450877	28578760	127883	/
24645	51125	26480	/kotlin/
14256	29399	15143	/kotlin/kotlin.kotlin_builtins
67756984	67766792	9808	/lib/arm64-v8a/
67756984	67766792	9808	/lib/
47371456	47381264	9808	/lib/arm64-v8a/libil2cpp.so
3685	8308	4623	/kotlin/collections/collections.kotlin_builtins
3685	8308	4623	/kotlin/collections/
0	2674	2674	/kotlin/concurrent/atomics/atomics.kotlin_builtins
0	2674	2674	/kotlin/concurrent/atomics/
0	2674	2674	/kotlin/concurrent/
2338	4827	2489	/kotlin/reflect/reflect.kotlin_builtins
2338	4827	2489	/kotlin/reflect/
14820857	14823334	2477	/assets/
== minify
file size: optionA 26321672, kmp 26359151, ADDED_FILE_BYTES_minify=37479
download size: optionA 25442478, kmp 25476768, ADDED_DOWNLOAD_BYTES_minify=34290
apkanalyzer apk compare (old new diff path), entries that changed by more than 1 KB:
1691320	1759948	68628	/classes.dex
26321672	26359151	37479	/
24645	51125	26480	/kotlin/
14256	29399	15143	/kotlin/kotlin.kotlin_builtins
67756984	67766792	9808	/lib/arm64-v8a/
67756984	67766792	9808	/lib/
47371456	47381264	9808	/lib/arm64-v8a/libil2cpp.so
3685	8308	4623	/kotlin/collections/collections.kotlin_builtins
3685	8308	4623	/kotlin/collections/
0	2674	2674	/kotlin/concurrent/atomics/atomics.kotlin_builtins
0	2674	2674	/kotlin/concurrent/atomics/
0	2674	2674	/kotlin/concurrent/
2338	4827	2489	/kotlin/reflect/reflect.kotlin_builtins
2338	4827	2489	/kotlin/reflect/
14820848	14823327	2479	/assets/
```
