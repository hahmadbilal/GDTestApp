# Proof: pre-shrunk core runs inside Unity on Android

**For:** ADR-0002 §5 way out (b), and the Android run part of spike criteria 6 on Unity 2022.3.62f2 and 6000.3.6f1
**Kind:** captured log excerpts. Driven step by step on a booted emulator, so not a single reproducible command. Every log line below is copied unchanged from `adb logcat`.
**Date:** 2026-12-16 15:10 PKT · **Commit:** 4bfbd7a (tree clean apart from this file)

## Setup
- Core AAR: `gdpromo-core-min.aar` from `native/tools/unity/stage_kmp.sh --shrunk`: R8 8.10.9-dev over the merged core classes + kotlin-stdlib 2.2.21, keeping `UnityBridge`'s public statics, everything else renamed into `com.gamedistrict.promo.z`. 121 classes, AAR 181,686 bytes, no package outside `com/gamedistrict/promo`.
- APKs: the ones built by the size runs [android-size-shrunk-unity-2022.3-20261216-145119](android-size-shrunk-unity-2022.3-20261216-145119.md) and [android-size-shrunk-unity-6000.3-20261216-145521](android-size-shrunk-unity-6000.3-20261216-145521.md) (Unity sample, IL2CPP ARM64, `GDPROMO_KMP`, no kotlin-stdlib Gradle dependency).
- Device: emulator Medium_Phone_API_37.0 (arm64, API 37, `-gpu swiftshader_indirect`). Each APK: uninstall, `adb install`, launch, wait for the state line, force-stop. A "System UI isn't responding" emulator dialog was dismissed with Wait before the runs.
- Server: the sample's demo server (`KmpSpikeProbe`, player level 3).

## Result
All four APKs (Unity 2022.3 and 6000.3, minify off and on) start the core, fetch the answer and deliver the state to C# with variant `left` and item 412. No `ClassNotFound`, `NoSuchMethod`, `NoClassDefFound` or fatal exceptions in the filtered log.

## Log (filtered: `GDPromo-KMP|FATAL EXCEPTION|ClassNotFound|NoSuchMethod|NoClassDefFound`, first 4 lines per run, cut at 330 characters)
```
== Unity 2022.3.62f2 kmp-nominify.apk sha256 f772a2b8b253a73b
Success
12-16 15:09:48.807  5052  5067 I Unity   : [GDPromo-KMP] core version 0.1.0-spike
12-16 15:09:48.809  5052  5067 I Unity   : [GDPromo-KMP] start True
12-16 15:09:48.826  5052  5067 I Unity   : [GDPromo-KMP] state visible=False variant= item=0 error= raw={"v":1,"icon_visible":false,"icon_position":"top_right","experiment_id":"","variant":"","close_delay_ms":3000,"last_error":null}
12-16 15:09:50.165  5052  5067 I Unity   : [GDPromo-KMP] state visible=False variant=left item=412 error= raw={"v":1,"icon_visible":false,"icon_position":"top_left","experiment_id":"icon_position_test","variant":"left","close_delay_ms":3000,"last_error":null,"item_id":412,"store_id":"com.example.game2","store_url":"https://play.
== Unity 2022.3.62f2 kmp-minify.apk sha256 64cd1e7cc9d70d08
Success
12-16 15:09:59.548  5239  5255 I Unity   : [GDPromo-KMP] core version 0.1.0-spike
12-16 15:09:59.550  5239  5255 I Unity   : [GDPromo-KMP] start True
12-16 15:09:59.592  5239  5255 I Unity   : [GDPromo-KMP] state visible=False variant= item=0 error= raw={"v":1,"icon_visible":false,"icon_position":"top_right","experiment_id":"","variant":"","close_delay_ms":3000,"last_error":null}
12-16 15:10:00.786  5239  5255 I Unity   : [GDPromo-KMP] state visible=False variant=left item=412 error= raw={"v":1,"icon_visible":false,"icon_position":"top_left","experiment_id":"icon_position_test","variant":"left","close_delay_ms":3000,"last_error":null,"item_id":412,"store_id":"com.example.game2","store_url":"https://play.
== Unity 6000.3.6f1 kmp-nominify.apk sha256 d091149e5a1e92e6
Success
12-16 15:10:13.262  5431  5450 I Unity   : [GDPromo-KMP] core version 0.1.0-spike
12-16 15:10:13.264  5431  5450 I Unity   : [GDPromo-KMP] start True
12-16 15:10:13.376  5431  5450 I Unity   : [GDPromo-KMP] state visible=False variant= item=0 error= raw={"v":1,"icon_visible":false,"icon_position":"top_right","experiment_id":"","variant":"","close_delay_ms":3000,"last_error":null}
12-16 15:10:14.352  5431  5450 I Unity   : [GDPromo-KMP] state visible=False variant=left item=412 error= raw={"v":1,"icon_visible":false,"icon_position":"top_left","experiment_id":"icon_position_test","variant":"left","close_delay_ms":3000,"last_error":null,"item_id":412,"store_id":"com.example.game2","store_url":"https://play.
== Unity 6000.3.6f1 kmp-minify.apk sha256 794a3e1674bfe3d0
Success
12-16 15:10:25.793  5625  5641 I Unity   : [GDPromo-KMP] core version 0.1.0-spike
12-16 15:10:25.795  5625  5641 I Unity   : [GDPromo-KMP] start True
12-16 15:10:25.909  5625  5641 I Unity   : [GDPromo-KMP] state visible=False variant= item=0 error= raw={"v":1,"icon_visible":false,"icon_position":"top_right","experiment_id":"","variant":"","close_delay_ms":3000,"last_error":null}
12-16 15:10:26.505  5625  5641 I Unity   : [GDPromo-KMP] state visible=False variant=left item=412 error= raw={"v":1,"icon_visible":false,"icon_position":"top_left","experiment_id":"icon_position_test","variant":"left","close_delay_ms":3000,"last_error":null,"item_id":412,"store_id":"com.example.game2","store_url":"https://play.
```

## Not shown
- Physical device; minify with a game's own keep rules; a game that already ships another kotlin-stdlib version alongside (6000.3 does, via androidx.core, and runs above).
- Crash retrace through the R8 mapping (`native/build/spike/gdpromo-core-min-mapping.txt`, not committed): criterion 10.
