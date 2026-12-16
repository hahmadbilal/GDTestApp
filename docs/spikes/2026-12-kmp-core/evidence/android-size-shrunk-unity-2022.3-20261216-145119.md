Proof for: ADR-0002 §5 way out (b): pre-shrunk core AAR (R8 at library build, stdlib renamed in), Unity 2022.3.62f2 sample, IL2CPP ARM64, option A vs B1, minify off and on, apkanalyzer
Date: 2026-12-16 14:51   Commit/build: 4bfbd7a441c05d968b24067317fc2cfdfcb611fb   Produced by: local run on Games-MacBook-Pro-2.local (Darwin)
How to reproduce: git checkout 4bfbd7a441c0 && bash native/tools/unity/android_size.sh /private/tmp/claude-501/s/375464240862/scratchpad/size-shrunk 2022.3.62f2

| Field | Value |
|---|---|
| Result | **PASS** (exit 0) |
| Branch | chore/spike-kmp-core |
| Working tree | clean |
| Duration | 241.8s |

## Output
```
core AAR: gdpromo-core-min.aar
BUILD optionA-nominify: unity exit 0 [GDPromo] size build kmp=False minify=False ok=True
BUILD optionA-minify: unity exit 0 [GDPromo] size build kmp=False minify=True ok=True
BUILD kmp-nominify: unity exit 0 [GDPromo] size build kmp=True minify=False ok=True
BUILD kmp-minify: unity exit 0 [GDPromo] size build kmp=True minify=True ok=True
kotlin-stdlib Gradle dependency: not added
== nominify
file size: optionA 12858367, kmp 12890419, ADDED_FILE_BYTES_nominify=32052
download size: optionA 12603996, kmp 12635534, ADDED_DOWNLOAD_BYTES_nominify=31538
apkanalyzer apk compare (old new diff path), entries that changed by more than 1 KB:
135668	200868	65200	/classes.dex
12858367	12890419	32052	/
33180304	33190528	10224	/lib/arm64-v8a/
33180304	33190528	10224	/lib/
21795776	21806000	10224	/lib/arm64-v8a/libil2cpp.so
8207162	8209934	2772	/assets/bin/Data/
8207162	8209934	2772	/assets/bin/
8207162	8209934	2772	/assets/
3540903	3543515	2612	/assets/bin/Data/Managed/
3203340	3205952	2612	/assets/bin/Data/Managed/Metadata/global-metadata.dat
3203340	3205952	2612	/assets/bin/Data/Managed/Metadata/
== minify
file size: optionA 12857161, kmp 12886821, ADDED_FILE_BYTES_minify=29660
download size: optionA 12602626, kmp 12632037, ADDED_DOWNLOAD_BYTES_minify=29411
apkanalyzer apk compare (old new diff path), entries that changed by more than 1 KB:
131864	190720	58856	/classes.dex
12857161	12886821	29660	/
33180304	33190528	10224	/lib/arm64-v8a/
33180304	33190528	10224	/lib/
21795776	21806000	10224	/lib/arm64-v8a/libil2cpp.so
8207162	8209934	2772	/assets/bin/Data/
8207162	8209934	2772	/assets/bin/
8207162	8209934	2772	/assets/
3540903	3543515	2612	/assets/bin/Data/Managed/
3203340	3205952	2612	/assets/bin/Data/Managed/Metadata/global-metadata.dat
3203340	3205952	2612	/assets/bin/Data/Managed/Metadata/
```
