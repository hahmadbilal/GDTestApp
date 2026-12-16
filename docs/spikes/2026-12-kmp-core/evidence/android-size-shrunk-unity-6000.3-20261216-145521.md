Proof for: ADR-0002 §5 way out (b): pre-shrunk core AAR (R8 at library build, stdlib renamed in), Unity 6000.3.6f1 sample, IL2CPP ARM64, option A vs B1, minify off and on, apkanalyzer
Date: 2026-12-16 14:55   Commit/build: 4bfbd7a441c05d968b24067317fc2cfdfcb611fb   Produced by: local run on Games-MacBook-Pro-2.local (Darwin)
How to reproduce: git checkout 4bfbd7a441c0 && bash native/tools/unity/android_size.sh /private/tmp/claude-501/s/375464240862/scratchpad/size-shrunk 6000.3.6f1

| Field | Value |
|---|---|
| Result | **PASS** (exit 0) |
| Branch | chore/spike-kmp-core |
| Working tree | clean |
| Duration | 398.6s |

## Output
```
core AAR: gdpromo-core-min.aar
BUILD optionA-nominify: unity exit 0 [GDPromo] size build kmp=False minify=False ok=True
BUILD optionA-minify: unity exit 0 [GDPromo] size build kmp=False minify=True ok=True
BUILD kmp-nominify: unity exit 0 [GDPromo] size build kmp=True minify=False ok=True
BUILD kmp-minify: unity exit 0 [GDPromo] size build kmp=True minify=True ok=True
kotlin-stdlib Gradle dependency: not added
== nominify
file size: optionA 22075952, kmp 22107352, ADDED_FILE_BYTES_nominify=31400
download size: optionA 21424272, kmp 21456401, ADDED_DOWNLOAD_BYTES_nominify=32129
apkanalyzer apk compare (old new diff path), entries that changed by more than 1 KB:
6460316	6520340	60024	/classes.dex
22075952	22107352	31400	/
51993872	52007888	14016	/lib/arm64-v8a/
51993872	52007888	14016	/lib/
32670040	32684056	14016	/lib/arm64-v8a/libil2cpp.so
11892206	11894765	2559	/assets/
11890377	11892933	2556	/assets/bin/Data/
11890377	11892933	2556	/assets/bin/
4000331	4002727	2396	/assets/bin/Data/Managed/
3662768	3665164	2396	/assets/bin/Data/Managed/Metadata/global-metadata.dat
3662768	3665164	2396	/assets/bin/Data/Managed/Metadata/
== minify
file size: optionA 20148865, kmp 20177849, ADDED_FILE_BYTES_minify=28984
download size: optionA 19511022, kmp 19539476, ADDED_DOWNLOAD_BYTES_minify=28454
apkanalyzer apk compare (old new diff path), entries that changed by more than 1 KB:
1018596	1073108	54512	/classes.dex
20148865	20177849	28984	/
51993872	52007888	14016	/lib/arm64-v8a/
51993872	52007888	14016	/lib/
32670040	32684056	14016	/lib/arm64-v8a/libil2cpp.so
11890377	11892933	2556	/assets/bin/Data/
11890377	11892933	2556	/assets/bin/
11891991	11894546	2555	/assets/
4000331	4002727	2396	/assets/bin/Data/Managed/
3662768	3665164	2396	/assets/bin/Data/Managed/Metadata/global-metadata.dat
3662768	3665164	2396	/assets/bin/Data/Managed/Metadata/
```
