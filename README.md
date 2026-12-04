# GDPromo — cross-promotion plug-in for Unity

## Watch demo

https://github.com/user-attachments/assets/dd57c4a1-6743-4ac0-b578-a0bd9bfacc78

[Download  & Find demo — 3:39](https://github.com/hahmadbilal/GDTestApp/blob/main/docs/proof/20-demo-video.mp4) · Captured on a Samsung Galaxy A57, with on-screen captions.

A Unity plug-in that asks a server what to promote, shows a small round icon over the game, and opens a full-screen promo with an Install button. It never blocks the game: every call returns immediately and every failure ends in "no promo".

Track the assignment scope, tasks and progress in the public [GitHub Project](https://github.com/users/hahmadbilal/projects/1).

Download the [sample APK with the hosted server preset](https://github.com/hahmadbilal/GDTestApp/releases/download/v0.1.0/GDPromoSample-hosted-demo.apk) or the Unity package from [release v0.1.0](https://github.com/hahmadbilal/GDTestApp/releases/tag/v0.1.0). See the [on-device proofs and 3-minute 39-second demo](https://github.com/hahmadbilal/GDTestApp/tree/main/docs/proof) for the promo flow, server failures and live settings changes.

| Folder | What it is |
| --- | --- |
| `unity/Packages/com.gamedistrict.promo` | **The plug-in** (a UPM package): C# runtime, prebuilt `gdpromo.aar`, iOS native source (`Plugins/iOS`), EditMode tests |
| `unity/` | Sample project that embeds the package and builds the sample APK |
| `android-plugin/` | Source of the native Android library (Java): installed-game check and opening the Play Store |
| `server/` | Fake server (Python 3, standard library only) with switchable failure modes |
| `docs/` | [Integration guide](docs/INTEGRATION.md), [decision note](docs/NOTE.md), [iOS plan and implementation (Part B2)](docs/IOS_PLAN.md), [written answers (Part C)](docs/ANSWERS.md) |

## Requirements

- Unity **6000.6.11f1** (the version used; other Unity 6 versions should work) with **Android Build Support** (OpenJDK, Android SDK & NDK) installed through Unity Hub.
- Python 3.8+ for the fake server.
- Optional: JDK 17+ and the Android SDK to rebuild the `.aar` (a prebuilt one is already in the package).

The sample now defaults to the [hosted demo server](https://gdpromo-demo-ahmad.spiderbyte-s-5860.chatgpt.site), so testing does not need a laptop or local server. Use its [admin panel](https://gdpromo-demo-ahmad.spiderbyte-s-5860.chatgpt.site/admin) to change settings and failure modes. Use `GDPromoSample-hosted-demo.apk` from the release for the hosted URL preset. The original `GDPromoSample-0.1.0.apk` uses the old demo URL.

## 1. Run the fake server (optional)

```bash
python3 server/fake_server.py
```

It listens on port 8080. Open <http://localhost:8080/admin> to:

- switch failure modes (slow, 500, broken JSON, missing pictures, `show: false`, `enabled: false`) and set how long slow mode waits,
- edit every value in `server/promo.json` (config, A/B variants, promoted games) with a form or as raw JSON, and save it,
- see the exact answer a game gets in the current mode, and warnings for values the plug-in will clamp or skip,
- watch events arrive live and reset the counters.

`promo.json` is re-read on every request, so saves from the page and edits made by hand both take effect on the game's next refresh. Stop the server (Ctrl+C) to test "server down".

## 2. Open the project and build the APK

1. Unity Hub → **Add project from disk** → select the `unity/` folder.
2. On first open the editor script `SampleProjectSetup` creates `Assets/Sample/Scenes/Sample.unity`, adds it to the build and sets the sample's player settings (package id, portrait, IL2CPP/ARM64, HTTP allowed for the fake server).
3. Menu **GDPromo → Build Sample APK**. The APK is written to `unity/Builds/GDPromoSample.apk`.

From the command line instead:

```bash
"/Applications/Unity/Hub/Editor/<version>/Unity.app/Contents/MacOS/Unity" -batchmode -quit -projectPath unity -buildTarget Android -executeMethod GameDistrict.Promo.Sample.Editor.BuildAndroid.Build -logFile -
```

## 3. Install and point the APK at a server

```bash
adb install -r unity/Builds/GDPromoSample.apk
```

Fresh installs connect to the hosted demo automatically. If you update an existing install, its manually saved Server URL remains unchanged.

For local testing, enter `http://127.0.0.1:8080` in **Server URL** and tap **Apply server URL**, after:

```bash
adb reverse tcp:8080 tcp:8080
```

For a phone on the same Wi-Fi, type `http://<your computer's IP>:8080` into the **Server URL** field and tap **Apply server URL**. The value is saved on the device. Tap **Level +1** three times to reach `icon_after_level` and the icon appears.

## 4. iOS (Simulator)

Needs **iOS Build Support** for the same Unity version and Xcode.

```bash
"/Applications/Unity/Hub/Editor/<version>/Unity.app/Contents/MacOS/Unity" -batchmode -quit -projectPath unity -buildTarget iOS -executeMethod GameDistrict.Promo.Sample.Editor.BuildIos.BuildSimulator -logFile -
xcodebuild -project unity/Builds/iOS/Unity-iPhone.xcodeproj -scheme Unity-iPhone -sdk iphonesimulator -configuration Debug -derivedDataPath unity/Builds/iOS-derived build
xcrun simctl install booted unity/Builds/iOS-derived/Build/Products/Debug-iphonesimulator/GDPromoSample.app
xcrun simctl launch booted com.gamedistrict.promosample
```

New Simulator builds also default to the hosted server. For local testing, set **Server URL** to `http://127.0.0.1:8080`. It has no App Store, so Install falls back to the `apps.apple.com` page in Safari. The App Store sheet itself needs a real iPhone (**GDPromo → Build Sample Xcode Project (Device)**, then sign and run from Xcode).

## Tests

- Plug-in logic (parsing, defaults, A/B split, sessions, backoff, event queue): Unity **Window → General → Test Runner → EditMode → Run All**.
- Native library: `cd android-plugin && ./gradlew test` (needs `ANDROID_HOME` or a `local.properties` with `sdk.dir`).

## Rebuilding the native library

```bash
cd android-plugin && ./gradlew copyAarToUnity
```

This builds the release `.aar` and copies it to `unity/Packages/com.gamedistrict.promo/Plugins/Android/gdpromo.aar`.
