# Proof: native iOS host (no Unity) load → show → close, and dSYM crash symbolication

**For:** spike criterion 11 (iOS half), criterion 10 (iOS half), input to criterion 9 (Swift API)
**Kind:** captured console output, screenshots and a crash report. Driven step by step on a booted simulator, so not a single reproducible command. Console and report lines copied unchanged.
**Date:** 2026-12-16 15:26 PKT · **Code:** `native/ios/HostApp/main.swift`, `native/ios/GDPromo/GDPromo.swift`, built with `native/ios/build-host-app.sh` against the release XCFramework (Swift `-O -g`, app binary stripped with `strip -S -x` after `dsymutil`, so file:line can only come from the dSYM)
**Device:** iPhone 18 Pro simulator, iOS 27.3 (arm64). Server: the sample's demo server. Player level 10.

## 1. Load → show → close (criterion 11, iOS)
The app uses only the Swift facade: `GDPromo.shared`, `onStateChanged`, `onShowPromo`, `setLevel`, `start`, `iconTapped()`, `promoClosed()`. The core decides; the app presents its own full-screen `UIViewController` (the native container) and reports the close. Launched with `-auto` (the app taps the icon after 1 s and closes after 4 s).
```
2026-12-16 15:25:37.283 GDPromoHost[74451:1532610] GDPromoHost: load: version 0.1.0-spike start true
2026-12-16 15:25:37.999 GDPromoHost[74451:1532610] GDPromoHost: state visible=true variant=left item=412 store=com.example.game2 error=
2026-12-16 15:25:39.049 GDPromoHost[74451:1532610] GDPromoHost: show: renderer shows item 412 com.example.game2
2026-12-16 15:25:39.069 GDPromoHost[74451:1532610] GDPromoHost: show: iconTapped -> true, promoShowing true
2026-12-16 15:25:43.269 GDPromoHost[74451:1532610] GDPromoHost: close: promoClosed, promoShowing false
```

| Shown (native container) | Closed (back on the host screen, icon still visible) |
|---|---|
| ![shown](ios-host-shown-20261216-152650.png) | ![closed](ios-host-closed-20261216-152650.png) |

First attempt trapped at launch: iOS 27 requires the scene lifecycle (`UIApplicationEvaluateRuntimeIssueForNoSceneLifecycleAdoption`). Fixed with a `SceneDelegate` and `UIApplicationSceneManifest`.

## 2. Crash symbolication (criterion 10, iOS)
Launched with `-crash`: the app's state callback traps (`fatalError`) when the core publishes state, so the stack runs through the core. The macOS crash report (`~/Library/Logs/DiagnosticReports/GDPromoHost-2026-12-16-152553.ips`) has function names only (stripped binary). `atos` with the build's dSYM (UUID matches the report's image UUID) adds file:line; return addresses are moved back by 1 byte for frames below the top.
```
exception: EXC_BREAKPOINT SIGTRAP; image GDPromoHost uuid 3b087b6f-f50e-3a5a-b6e6-25cfc7eeb63d base 0x104b6c000
frame | image | in the .ips (stripped binary: names only) | atos + dSYM (return address - 1 for frames > 0)
 0 | libswiftCore.dylib | _assertionFailure(_:_:file:line:flags:) | 
 1 | GDPromoHost | HostViewController.render(_:) | HostViewController.render(_:) (in GDPromoHost) (main.swift:64)
 2 | GDPromoHost | closure #1 in HostViewController.viewDidLoad() | partial apply for closure #1 in HostViewController.viewDidLoad() (in GDPromoHost) (/<compiler-generated>:0)
 3 | GDPromoHost | partial apply for closure #1 in HostViewController.viewDidLoad() | partial apply for closure #1 in HostViewController.viewDidLoad() (in GDPromoHost) (/<compiler-generated>:0)
 4 | GDPromoHost | partial apply for closure #1 in GDPromo.onShowPromo.didset | partial apply for closure #1 in GDPromo.onShowPromo.didset (in GDPromoHost) + 151
 5 | GDPromoHost | @objc ListenerBridge.onStateChanged(stateJson:) | @objc ListenerBridge.onStateChanged(stateJson:) (in GDPromoHost) + 79
 6 | GDPromoHost | kotlin2objc_kfun:com.gamedistrict.promo.GDPromoListener#onStateChanged(kotlin.String){} | kotlin2objc_kfun:com.gamedistrict.promo.GDPromoListener#onStateChanged(kotlin.String){} (in GDPromoHost) + 143
 7 | GDPromoHost | kfun:com.gamedistrict.promo.GDPromoListener#onStateChanged(kotlin.String){}-trampoline | kfun:com.gamedistrict.promo.GDPromoCore.GDPromoCore$start$1.$<bridge-DNN>invoke(com.gamedistrict.promo.model.PromoState){}#internal (in GDPromoHost) (GDPromoCore.kt:63)
 8 | GDPromoHost | kfun:com.gamedistrict.promo.GDPromoCore.GDPromoCore$start$1.invoke#internal | kfun:com.gamedistrict.promo.GDPromoCore.GDPromoCore$start$1.$<bridge-DNN>invoke(com.gamedistrict.promo.model.PromoState){}#internal (in GDPromoHost) (GDPromoCore.kt:63)
 9 | GDPromoHost | kfun:com.gamedistrict.promo.GDPromoCore.GDPromoCore$start$1.$<bridge-DNN>invoke(com.gamedistrict.promo.model.PromoState){}#internal | kfun:com.gamedistrict.promo.GDPromoCore.GDPromoCore$start$1.$<bridge-DNN>invoke(com.gamedistrict.promo.model.PromoState){}#internal (in GDPromoHost) (GDPromoCore.kt:63)
10 | GDPromoHost | kfun:kotlin.Function1#invoke(1:0){}1:1-trampoline | kfun:com.gamedistrict.promo.PromoEngine.publish#internal (in GDPromoHost) (PromoEngine.kt:161)
11 | GDPromoHost | kfun:com.gamedistrict.promo.PromoEngine.publish#internal | kfun:com.gamedistrict.promo.PromoEngine.publish#internal (in GDPromoHost) (PromoEngine.kt:161)
12 | GDPromoHost | kfun:com.gamedistrict.promo.PromoEngine.apply#internal | kfun:com.gamedistrict.promo.PromoEngine.apply#internal (in GDPromoHost) (PromoEngine.kt:144)
13 | GDPromoHost | kfun:com.gamedistrict.promo.PromoEngine.restoreCachedAnswer#internal | objc2kotlin_kfun:com.gamedistrict.promo.GDPromoCore#start(kotlin.String;kotlin.String;kotlin.String?;kotlin.String;kotlin.String?){}kotlin.Boolean (in GDPromoHost) (<compiler-generated>:1)
14 | GDPromoHost | kfun:com.gamedistrict.promo.PromoEngine#start(kotlin.String?){} | objc2kotlin_kfun:com.gamedistrict.promo.GDPromoCore#start(kotlin.String;kotlin.String;kotlin.String?;kotlin.String;kotlin.String?){}kotlin.Boolean (in GDPromoHost) (<compiler-generated>:1)
15 | GDPromoHost | kfun:com.gamedistrict.promo.GDPromoCore#start(kotlin.String;kotlin.String;kotlin.String?;kotlin.String;kotlin.String?){}kotlin.Boolean | objc2kotlin_kfun:com.gamedistrict.promo.GDPromoCore#start(kotlin.String;kotlin.String;kotlin.String?;kotlin.String;kotlin.String?){}kotlin.Boolean (in GDPromoHost) (<compiler
```
Kotlin lines found: GDPromoCore.kt:63 (listener lambda), PromoEngine.kt:161 (`listener?.invoke(next)`), PromoEngine.kt:144: the same lines the Android R8 retrace gives ([android-host-and-crash-retrace-20261216-152149](android-host-and-crash-retrace-20261216-152149.md)).

Limits: simulator, not a device crash report from App Store Connect; the trap is in the host's callback with core frames below it (a Kotlin exception thrown inside the core would go through Kotlin/Native's unhandled-exception hook, not forced here); deeper frames inlined into the ObjC bridge (`objc2kotlin_kfun:...start`) show the bridge symbol.
