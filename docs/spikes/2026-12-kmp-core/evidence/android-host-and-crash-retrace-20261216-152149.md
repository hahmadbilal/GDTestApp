# Proof: native Android host (no Unity) load → show → close, and an R8 crash retrace

**For:** spike criterion 11 (Android half) and criterion 10 (Android half)
**Kind:** captured log excerpts and screenshots. Driven step by step on a booted emulator, so not a single reproducible command. Log lines are copied unchanged from `adb logcat`.
**Date:** 2026-12-16 15:21 PKT · **Commit:** 8caba4a (app `native/nativehost`, built with `./gradlew :nativehost:assembleRelease`: R8 on, debug-signed)
**Device:** emulator Medium_Phone_API_37.0 (arm64, API 37, `-gpu swiftshader_indirect`). Server: the sample's demo server. Player level 10.

## 1. Load → show → close (criterion 11, Android)
The app uses only the `:sdk` API: `GDPromoAndroid.create`, `setListener`, `setRenderer`, `setLevel`, `start`, `iconTapped`, `promoClosed`. The core decides; the app draws the promo in its own full-screen `Dialog` (the native container) and reports the close.
Steps: launch; wait for the visible-icon state; `adb shell input tap` on the "Promo icon" button; screenshot; tap the dialog's Close button (found with `uiautomator dump`); screenshot.

```
12-16 15:20:50.565  4038  4038 I GDPromoHost: state {"v":1,"icon_visible":true,"icon_position":"top_left","experiment_id":"icon_position_test","variant":"left","close_delay_ms":3000,"last_error":null,"item_id":412,"store_id":"com.example.game2","store_url":"ht
12-16 15:20:50.565  4038  4038 I GDPromoHost: load: version 0.1.0-spike start true
12-16 15:20:52.429  4038  4038 I GDPromoHost: show: renderer shows item 412 com.example.game2
12-16 15:20:52.429  4038  4038 I GDPromoHost: show: iconTapped -> true, promoShowing true
12-16 15:20:56.628  4038  4038 I GDPromoHost: close: promoClosed, promoShowing false
```

| Loaded (icon enabled) | Shown (native container) | Closed |
|---|---|---|
| ![loaded](android-host-1-loaded-20261216-152149.png) | ![shown](android-host-2-shown-20261216-152149.png) | ![closed](android-host-3-closed-20261216-152149.png) |

Earlier attempts in the same session: the first launch right after boot logged `last_error: offline` (emulator network not up yet); an `auto` run's screenshots were covered by the emulator's "System UI isn't responding" dialog. Both reran as above.

## 2. Crash retrace (criterion 10, Android)
Launched with `--ez crash true`: the app's listener throws when the core publishes state, so the stack runs through the core. The release build is R8-obfuscated; `com.android.tools.r8.retrace.Retrace` (build-tools 36.0.0) with the build's `mapping.txt` restores the Kotlin file:line of every core frame. Lines checked against the source at 8caba4a (GDPromoCore.kt:63 is the listener lambda, PromoEngine.kt:161 `listener?.invoke(next)`, PromoEngine.kt:136 `apply(parsed.settings, at)`).

Obfuscated (`adb logcat -b crash`, "Caused by" part):
```
Caused by: java.lang.IllegalStateException: forced host crash from the core's state callback
	at com.gamedistrict.host.HostActivity.a(r8-map-id-1be302042b79a752e66b3a2dc51f1b943167081bbba74f506f6d5eef4e6ee81d:88)
	at b.i.e(r8-map-id-1be302042b79a752e66b3a2dc51f1b943167081bbba74f506f6d5eef4e6ee81d:141)
	at b.i.a(r8-map-id-1be302042b79a752e66b3a2dc51f1b943167081bbba74f506f6d5eef4e6ee81d:343)
	at b.f.b(r8-map-id-1be302042b79a752e66b3a2dc51f1b943167081bbba74f506f6d5eef4e6ee81d:59)
	at com.gamedistrict.host.HostActivity.onCreate(r8-map-id-1be302042b79a752e66b3a2dc51f1b943167081bbba74f506f6d5eef4e6ee81d:140)
```
Retraced:
```
Caused by: java.lang.IllegalStateException: forced host crash from the core's state callback
	at com.gamedistrict.host.HostActivity.onStateChanged(HostActivity.java:65)
	at com.gamedistrict.promo.GDPromoCore.start$lambda$1(GDPromoCore.kt:63)
	at com.gamedistrict.promo.PromoEngine.publish(PromoEngine.kt:161)
	at com.gamedistrict.promo.PromoEngine.apply(PromoEngine.kt:144)
	at com.gamedistrict.promo.PromoEngine.restoreCachedAnswer(PromoEngine.kt:136)
	at com.gamedistrict.promo.PromoEngine.start(PromoEngine.kt:71)
	at com.gamedistrict.promo.GDPromoCore.start(GDPromoCore.kt:66)
	at com.gamedistrict.host.HostActivity.onCreate(HostActivity.java:60)
```

Limits: the exception is thrown by the host's callback, with core frames below it; a throw from inside core code would retrace the same way but was not forced. The Unity build's pre-shrunk AAR needs its own mapping (`native/build/spike/gdpromo-core-min-mapping.txt`) applied as well; not shown.
