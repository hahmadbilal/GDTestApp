Proof for: spike criteria 5 and 6 on the project's editor (Unity 6000.6.11f1): KMP backend builds, runs and talks to the server on Android and iOS
Date: 2026-12-16 13:12   Commit/build: core and Unity code as committed in 984675b (logs captured before the later tooling-only commits; HEAD now 873ab32f5eadf0e6e734749dc1adc7aaa30cb474)   Produced by: captured by hand on Games-MacBook-Pro-2, not by run_proof.py

**Kind:** captured log excerpts. These runs need a booted emulator/simulator and were driven step by step, so they are not a single reproducible command. Every line below is copied unchanged from the device logs.

## How it was run
```
native/tools/unity/stage_kmp.sh
Unity 6000.6.11f1 -batchmode -quit -projectPath unity -buildTarget Android -executeMethod GameDistrict.Promo.Sample.Editor.BuildKmpSpike.Android
Unity 6000.6.11f1 -batchmode -quit -projectPath unity -buildTarget iOS -executeMethod GameDistrict.Promo.Sample.Editor.BuildKmpSpike.IosSimulator
xcodebuild -project unity/Builds/kmp/iOS-sim/Unity-iPhone.xcodeproj -scheme Unity-iPhone -configuration Release -sdk iphonesimulator -arch arm64 CODE_SIGNING_ALLOWED=NO
Android: emulator Medium_Phone_API_37.0 (arm64, -gpu swiftshader_indirect), adb install, launch, adb logcat
iOS: simulator iPhone 18 Pro (iOS 27.3), simctl install, simctl launch --console-pty
```

## Results
| Step | Result |
|---|---|
| Unity Android build | [GDPromo] KMP spike build Android Succeeded 337144452 bytes: /Users/gamedistrict/Documents/github/GDTestApp/unity/Builds/kmp/GDPromoSampleKmp.apk |
| Unity iOS build (Xcode project) | [GDPromo] KMP spike build iOS Succeeded 971130598 bytes: /Users/gamedistrict/Documents/github/GDTestApp/unity/Builds/kmp/iOS-sim |
| xcodebuild (simulator, arm64) | ** BUILD SUCCEEDED ** |
| APK contains core classes | Lcom/gamedistrict/promo/UnityBridge;, PromoEngine, data/JsonReader, kotlin/uuid/Uuid (found in classes.dex) |

## Android run (logcat, app process)
```
I Unity   : [GDPromo-KMP] core version 0.1.0-spike
I Unity   : [GDPromo-KMP] start True
I Unity   : [GDPromo-KMP] state visible=False variant= item=0 error= raw={"v":1,"icon_visible":false,"icon_position":"top_right","experiment_id":"","variant":"","close_delay_ms":3000,"last_error":null}
I Unity   : [GDPromo-KMP] state visible=False variant=left item=412 error= raw={"v":1,"icon_visible":false,"icon_position":"top_left","experiment_id":"icon_position_test","variant":"left","close_delay_ms":3000,"last_error":null,"item_id":412,"store_id":"com.example.game2","store_url":"https://play.google.com/store/apps/details?id=com.example.game2","app_store_id":1000000412,"icon_url":"https://gdpromo-demo-ahmad.spiderbyte-s-5860.chatgpt.site/static/bubble-icon.png","creative_url":"https://gdpromo-demo-ahmad.spiderbyte-s-5860.chatgpt.site/static/bubble-landscape.png","name":"Bubble Pop"}
```

## iOS run (app console)
```
2026-12-16 13:04:55.467 GDPromoSample[40992:1223197] Built from '6000.6/staging' branch, Version '6000.6.11f1 (34837772f4f8)', Build type 'Development', Scripting Backend 'il2cpp'
[GDPromo-KMP] core version 0.1.0-spike
[GDPromo-KMP] start True
[GDPromo-KMP] state visible=False variant=left item=412 error= raw={"v":1,"icon_visible":false,"icon_position":"top_left","experiment_id":"icon_position_test","variant":"left","close_delay_ms":3000,"last_error":null,"item_id":412,"store_id":"com.example.game2","store_url":"https://play.google.com/store/apps/details?id=com.example.game2","app_store_id":1000000412,"icon_url":"https://gdpromo-demo-ahmad.spiderbyte-s-5860.chatgpt.site/static/bubble-icon.png","creative_url":"https://gdpromo-demo-ahmad.spiderbyte-s-5860.chatgpt.site/static/bubble-landscape.png","name":"Bubble Pop"}
[GDPromo-KMP] state visible=False variant=left item=412 error= raw={"v":1,"icon_visible":false,"icon_position":"top_left","experiment_id":"icon_position_test","variant":"left","close_delay_ms":3000,"last_error":null,"item_id":412,"store_id":"com.example.game2","store_url":"https://play.google.com/store/apps/details?id=com.example.game2","app_store_id":1000000412,"icon_url":"https://gdpromo-demo-ahmad.spiderbyte-s-5860.chatgpt.site/static/bubble-icon.png","creative_url":"https://gdpromo-demo-ahmad.spiderbyte-s-5860.chatgpt.site/static/bubble-landscape.png","name":"Bubble Pop"}
```

## Notes
- The server is the sample's demo server; `icon_visible` is false because the probe sets level 3 and that server's `icon_after_level` is higher. Variant, item and URLs come from the live answer.
- First Android attempt failed: duplicate kotlin-stdlib classes (Unity 6 already pulls kotlin-stdlib 1.7.10 through androidx.core 1.9.0). Fixed by adding kotlin-stdlib as a Gradle dependency (Editor/KmpGradleDependency.cs) instead of a jar.
- Second attempt failed: manifest namespace com.gamedistrict.promo used by both gdpromo.aar and the core. Fixed by giving the core namespace com.gamedistrict.promo.core.
- The first emulator run had no GPU (headless default) and Unity exited before scripts ran; rerun with -gpu swiftshader_indirect after dismissing two emulator system dialogs.
