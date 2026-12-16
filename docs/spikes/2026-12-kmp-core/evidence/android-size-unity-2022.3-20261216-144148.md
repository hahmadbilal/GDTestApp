Proof for: ADR-0002 §5 item 1: Unity 2022.3.62f2 sample, IL2CPP ARM64, option A vs B1, minify off and on, apkanalyzer
Date: 2026-12-16 14:41   Commit/build: 644edc046d98ba16c9e5bf824759a0c86efab5f3   Produced by: local run on Games-MacBook-Pro-2.local (Darwin)
How to reproduce: git checkout 644edc046d98 && bash native/tools/unity/android_size.sh /private/tmp/claude-501/s/375464240862/scratchpad/size 2022.3.62f2

| Field | Value |
|---|---|
| Result | **PASS** (exit 0) |
| Branch | chore/spike-kmp-core |
| Working tree | clean |
| Duration | 249.6s |

## Output
```
BUILD optionA-nominify: unity exit 0 [GDPromo] size build kmp=False minify=False ok=True
BUILD optionA-minify: unity exit 0 [GDPromo] size build kmp=False minify=True ok=True
BUILD kmp-nominify: unity exit 0 [GDPromo] size build kmp=True minify=False ok=True
BUILD kmp-minify: unity exit 0 [GDPromo] size build kmp=True minify=True ok=True
[GDPromo] added org.jetbrains.kotlin:kotlin-stdlib:2.2.21 for the KMP core
== nominify
file size: optionA 12858371, kmp 13545425, ADDED_FILE_BYTES_nominify=687054
download size: optionA 12603771, kmp 13286414, ADDED_DOWNLOAD_BYTES_nominify=682643
apkanalyzer apk compare (old new diff path), entries that changed by more than 1 KB:
135668	2359704	2224036	/classes.dex
12858371	13545425	687054	/
0	51125	51125	/kotlin/
0	29399	29399	/kotlin/kotlin.kotlin_builtins
33180304	33190528	10224	/lib/arm64-v8a/
33180304	33190528	10224	/lib/
21795776	21806000	10224	/lib/arm64-v8a/libil2cpp.so
0	8308	8308	/kotlin/collections/collections.kotlin_builtins
0	8308	8308	/kotlin/collections/
0	4827	4827	/kotlin/reflect/reflect.kotlin_builtins
0	4827	4827	/kotlin/reflect/
0	4184	4184	/kotlin/ranges/ranges.kotlin_builtins
0	4184	4184	/kotlin/ranges/
8207162	8209934	2772	/assets/bin/Data/
8207162	8209934	2772	/assets/bin/
== minify
file size: optionA 12857165, kmp 12920374, ADDED_FILE_BYTES_minify=63209
download size: optionA 12602300, kmp 12665009, ADDED_DOWNLOAD_BYTES_minify=62709
apkanalyzer apk compare (old new diff path), entries that changed by more than 1 KB:
131864	245224	113360	/classes.dex
12857165	12920374	63209	/
0	51125	51125	/kotlin/
0	29399	29399	/kotlin/kotlin.kotlin_builtins
33180304	33190528	10224	/lib/arm64-v8a/
33180304	33190528	10224	/lib/
21795776	21806000	10224	/lib/arm64-v8a/libil2cpp.so
0	8308	8308	/kotlin/collections/collections.kotlin_builtins
0	8308	8308	/kotlin/collections/
0	4827	4827	/kotlin/reflect/reflect.kotlin_builtins
0	4827	4827	/kotlin/reflect/
0	4184	4184	/kotlin/ranges/ranges.kotlin_builtins
0	4184	4184	/kotlin/ranges/
8207162	8209934	2772	/assets/bin/Data/
8207162	8209934	2772	/assets/bin/
```
