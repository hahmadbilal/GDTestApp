Proof for: spike criteria 5 and 6 on Unity 6000.3.6f1 (build only, no device run)
Date: 2026-12-16 13:33   Commit/build: 873ab32f5eadf0e6e734749dc1adc7aaa30cb474 (Unity code and core as in 984675b)   Produced by: captured from native/tools/unity/build_matrix.sh output on Games-MacBook-Pro-2, not by run_proof.py

**Kind:** captured output of one scripted run (13 min, needs Unity + Xcode). Reproduce with:
```
native/tools/unity/stage_kmp.sh
native/tools/unity/build_matrix.sh 6000.3.6f1 <scratch-dir>
```
The script copies the Unity project to the scratch dir (real project untouched), pins the editor's bundled ugui 2.0.0 and test-framework 1.6.0, then builds Android and iOS with the GDPROMO_KMP define and compiles the Xcode project for the simulator.

## Script output
```
RESULT 6000.3.6f1 android: unity exit 0; [GDPromo] KMP spike build Android Succeeded 537853185 bytes: <scratch>/project-6000.3.6f1/Builds/kmp/GDPromoSampleKmp.apk
RESULT 6000.3.6f1 ios-unity: unity exit 0; [GDPromo] KMP spike build iOS Succeeded 779496218 bytes: <scratch>/project-6000.3.6f1/Builds/kmp/iOS-sim
xcframework in Xcode project: 2
RESULT 6000.3.6f1 ios-xcode: xcodebuild exit 0; ** BUILD SUCCEEDED **
total 55824
-rw-r--r--@  1 gamedistrict  staff  28578808 Dec 16 13:28 GDPromoSampleKmp.apk
drwxr-xr-x@ 22 gamedistrict  staff       704 Dec 16 13:28 iOS-sim
done rc=0
```

## Details from the build logs
- Unity's Gradle: Gradle Version: '8.13' Android Plugin Version: '8.10.0'
- [GDPromo] added org.jetbrains.kotlin:kotlin-stdlib:2.2.21 for the KMP core
- Duplicate-class or Kotlin-metadata messages in the Android log: 0
- APK classes.dex contains Lcom/gamedistrict/promo/UnityBridge; and Lcom/gamedistrict/promo/PromoEngine;

## Not covered here
- Release build was Unity's default (no minify), not the IL2CPP + R8 build criterion 6 asks for.
- iOS: simulator build only; criterion 5 also asks for a signed device archive.
- No device or emulator run on this editor (the 6000.6 runs are in unity-6000.6-device-runs).
