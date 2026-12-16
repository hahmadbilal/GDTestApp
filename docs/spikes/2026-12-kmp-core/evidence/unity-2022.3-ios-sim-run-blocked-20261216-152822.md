# Proof: Unity 2022.3.62f2 iOS app cannot launch on the iOS 27.3 simulator (FAIL, environment)

**For:** spike criterion 5 (run part, Unity 2022.3)
**Kind:** captured launch output and crash report. **Date:** 2026-12-16 15:28 PKT
**App:** `GDPromoSample.app` from the 2022.3 matrix run [unity-2022.3-builds-20261216-143629](unity-2022.3-builds-20261216-143629.md) (Release-iphonesimulator, IL2CPP, minimum iOS 15.0 from the project settings). **Device:** iPhone 18 Pro simulator, iOS 27.3 (the only runtime installed).

## Result
The Unity player starts (first log line below) and is then stopped by UIKit with `EXC_BREAKPOINT` in `_UIApplicationEvaluateRuntimeIssueForNoSceneLifecycleAdoption`: iOS 27 requires apps to adopt the scene lifecycle, and Unity 2022.3.62f2's iOS player does not. This happens before any game script runs, so it says nothing about the core; the same trap hit our own native host until it got a `SceneDelegate` ([ios-host-and-crash-symbolication-20261216-152650](ios-host-and-crash-symbolication-20261216-152650.md)). Unity 6000.6's player runs on the same simulator ([unity-6000.6-device-runs-20261216-131209](unity-6000.6-device-runs-20261216-131209.md)).

```
2026-12-16 15:27:15.604 GDPromoSample[74792:1536118] Built from '2022.3/respin/2022.3.62f2-4af31df585-v2' branch, Version '2022.3.62f2 (7670c08855a9)', Build type 'Development', Scripting Backend 'il2cpp'
...
crash report ~/Library/Logs/DiagnosticReports/GDPromoSample-2026-12-16-152734.ips, triggered thread:
exception EXC_BREAKPOINT SIGTRAP
  UIKitCore ___UIApplicationEvaluateRuntimeIssueForNoSceneLifecycleAdoption_block_invoke
  libdispatch.dylib _dispatch_client_callout
  libdispatch.dylib _dispatch_once_callout
  UIKitCore -[UIApplication workspace:didCreateScene:withTransitionContext:completion:]
  UIKitCore -[UIApplicationSceneClientAgent scene:didInitializeWithEvent:completion:]
```

## To unblock
Install an older simulator runtime (iOS 15–18) in Xcode, or run on a device below iOS 27. Studios on Unity 2022.3 face the same iOS 27 launch problem regardless of this SDK.
