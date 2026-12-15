# GDPromo: current state and a Kotlin Multiplatform conversion plan

Scope: an assessment of this repository (`hahmadbilal/GDTestApp`, HEAD `5686715`). I changed no code. Line numbers refer to that commit. Effort figures are estimates, not measurements. Where I could not verify something from the repository, the report says so.

---

## 1. TL;DR

- **The package is a "fat C#" design. It does not follow the native-core recommendation.** All business logic is in C#: networking, config parsing and sanitizing, A/B assignment, session cap, retry/backoff, watchdog, kill switch, event queue and sender, image loading, and both promo views. Native code is about 230 lines and does two jobs per platform: the installed-game check and opening the store. `docs/IOS_PLAN.md` says this was deliberate ("I kept the shared logic in C#").
- **The scope is narrower than the SDK described in the recommendation.** It has one icon placement and one full-screen still-image promo. There are no interstitial, rewarded, banner, video or playable formats, no "native ad" data object, no mediation adapters, no consent handling and no attribution. `NOTE.md` and `IOS_PLAN.md` list attribution and the Kids parental gate as not done.
- **Quality within that scope is good.** Every call is non-blocking and never throws. Fetches have generation guards and a watchdog. The event queue is persistent and idempotent (same `event_id` on resend). Sanitizing is defensive. There are 138 recorded passing tests (`docs/process/06-TEST-RESULTS.md`). These behaviors are the spec any port has to reproduce.
- **"Converting to KMP" therefore means rewriting the C# core in Kotlin, not moving existing native code.** About 1,000 lines of C# logic move to `commonMain`. The Java and Objective-C files become `androidMain`/`iosMain` or Swift code. C# shrinks to a facade, a bridge, a dispatcher, the uGUI icon renderer and an Editor stub.
- **Recommendation: run a 1–2 week KMP spike with explicit go/no-go criteria before committing** (§9). Until a native core ships, keep the current C# core as the default behind a switch, so the Unity package can ship at every step.

---

## 2. Repository inventory

| Path | What it is |
| --- | --- |
| `unity/ProjectSettings/ProjectVersion.txt` | Unity **6000.6.11f1** |
| `unity/Packages/manifest.json` | Only Unity modules: test-framework 1.8.0, ugui 2.6.0, androidjni, unitywebrequest(+texture), jsonserialize, and others. **No EDM4U** and no third-party packages. `testables: com.gamedistrict.promo` |
| `unity/Packages/com.gamedistrict.promo/` | **The SDK** (embedded UPM package, v0.1.0, `"unity": "2020.3"`) |
| `…/Runtime/` (asmdef `GameDistrict.Promo`, refs `UnityEngine.UI`) | `GDPromo.cs` (public API), `GDPromoRunner.cs` (569 lines, the orchestrator), `Core/` (parser, variant assigner, backoff, session, clock, KV store, log), `Net/` (HTTP, image cache), `Events/` (event model, queue, sender, error reasons), `Model/` (DTOs, settings), `Platform/NativeBridge.cs`, `UI/PromoView.cs` + `ShapeSprites.cs` |
| `…/Editor/IosPostBuild.cs` | PostProcessBuild that adds `LSApplicationQueriesSchemes` |
| `…/Plugins/Android/gdpromo.aar` | 4.3 KB prebuilt AAR: `classes.jar`, a manifest with `<queries>`, `proguard.txt` |
| `…/Plugins/iOS/GDPromoNative.mm` | `canOpenURL` and `SKStoreProductViewController` (100 lines) |
| `…/Plugins/iOS/PrivacyInfo.xcprivacy` | Privacy manifest (DefaultImporter meta) |
| `…/Tests/Editor/` | 6 EditMode test files (69 results) |
| `…/Tests/Runtime/` | 37 PlayMode tests against an in-process `TestPromoServer` and a `FakeNativePlatform` |
| `android-plugin/` | Gradle 8.14.3, AGP 8.12.3, one module `gdpromo` (Java 11, minSdk 22, compileSdk 34, **no dependencies**, `android.useAndroidX=false`), JUnit tests, `copyAarToUnity` task |
| `unity/Assets/Sample/` | Sample game, `BuildAndroid.cs`, `BuildIos.cs`, `SampleProjectSetup.cs` (sets IL2CPP/ARM64 and allows insecure HTTP) |
| `server/` | Python fake server (`/v1/promo`, `/v1/events`, admin UI, failure modes) with 27 tests |
| `docs/` | Requirements, architecture, test cases and results, NOTE/ANSWERS/INTEGRATION/IOS_PLAN, proof videos |
| `tools/gen_unity_meta.py` | Generates Unity `.meta` files |

**Not present:** CI (no `.github/`), `link.xml`, `[Preserve]` attributes, EDM4U `*Dependencies.xml`, `.androidlib` folders, Gradle templates (`mainTemplate.gradle` and others), Kotlin or Swift code, frameworks/XCFrameworks, and an iOS test target.

---

## 3. Where each component lives today

| Component | Where | Files |
| --- | --- | --- |
| Public API | **C#** | `GDPromo.cs`: `Init(appKey, serverUrl)`, `SetLevel(int)`, `Level`, `IsPromoOpen`, `VerboseLogging`, `OnPromoOpened`, `OnPromoClosed` |
| Orchestration / state machine | **C#** (MonoBehaviour, coroutines, `Update` loop) | `GDPromoRunner.cs` |
| Networking | **C#** `UnityWebRequest` | `Net/PromoHttp.cs` (POST JSON, 256 KB cap), `Net/ImageCache.cs` (textures, 15 s timeout, 4096 px cap) |
| Config fetch and parse | **C#** `JsonUtility` plus a sanitizer | `Core/ResponseParser.cs`, `Model/*Dto.cs`, `Model/PromoSettings.cs` |
| Caching | **C#**, memory only. The last good answer is kept for 2×refresh+timeout (`GDPromoRunner.cs:321`). Textures live in memory. **No disk cache**, so an offline launch shows no promo (documented in NOTE.md). | `GDPromoRunner.cs`, `ImageCache.cs` |
| Frequency capping | **C#**: full-screen count per session; a session is a new process or a return after more than 30 min in background | `Core/SessionTracker.cs`, `GDPromoRunner.cs:414-422` |
| Level gating, item pick | **C#** | `GDPromoRunner.cs:364-371, 414-422` |
| A/B assignment | **C#**: FNV-1a over `player:experiment`, sticky in PlayerPrefs | `Core/VariantAssigner.cs` |
| Fallback / timeouts / retry | **C#**: 5 s promo, 10 s events, 15 s images. Exponential backoff with ±20% jitter. 30 s watchdog with generation guard. | `GDPromoRunner.cs:205-297, 328-334`, `Core/Backoff.cs` |
| Kill switch | **C#** (`config.enabled=false` closes the promo at once; other changes wait for close) | `GDPromoRunner.cs:323-325, 336-347, 494-499` |
| Events / analytics | **C#**: JSON file queue (max 500), one event per POST, idempotent `event_id`, error events deduplicated per session | `Events/*.cs`, `GDPromoRunner.cs:509-544` |
| Player id | **C#**: random GUID in PlayerPrefs `gdpromo.player_id` | `GDPromoRunner.cs:551-559` |
| Installed-app check | **Android: Java** `PackageManager` over a hard-coded list. **iOS: ObjC** `canOpenURL` per hard-coded scheme, looped from C#. | `GDPromoNative.java:31-47`, `GDPromoNative.mm:57-63`, `NativeBridge.cs:42-48, 93-125` |
| Store launch | **Android: Java** `market://` then web fallback. **iOS: ObjC** `SKStoreProductViewController` with external fallback and a `UnitySendMessage` callback. **Editor: C#** `Application.OpenURL`. | `GDPromoNative.java:53-87`, `GDPromoNative.mm:65-100`, `NativeBridge.cs:127-168` |
| Ad views (icon and full-screen) | **C#** uGUI overlay canvas (sort order 30000, safe area, creates an EventSystem if missing) | `UI/PromoView.cs` |
| Attribution | **Not implemented** (ANSWERS.md §3 proposes Adjust) | none |
| Consent (GDPR/CCPA/COPPA/ATT) | **Not implemented** | none |
| Mediation adapters | **Not implemented** | none |
| Editor stub | **No separate stub.** The full C# core runs in the Editor. `DeviceNativePlatform` returns no installed games and uses `Application.OpenURL`. Tests swap in `FakeNativePlatform`. | `NativeBridge.cs`, `Tests/Runtime/FakeNativePlatform.cs` |
| Threading / dispatcher | Everything runs on the Unity main thread (coroutines). Native calls are synchronous. The only async native callback is iOS `UnitySendMessage("GDPromo","OnStoreSheetClosed")`, which Unity delivers on the main thread. **No dispatcher exists or is needed today.** A native core will need one. | `GDPromoRunner.cs:472-476`, `GDPromoNative.mm:50` |
| Privacy manifest | Present for iOS | `Plugins/iOS/PrivacyInfo.xcprivacy` |
| Android `<queries>` | Present, hard-coded | AAR `AndroidManifest.xml:5-11` |
| `LSApplicationQueriesSchemes` | PostProcessBuild from the C# constant list | `Editor/IosPostBuild.cs:18-39` |

**Verdict:** this is the Unity-core design. The native layer is a thin capability shim, which is the reverse of the recommendation (native core plus a thin C# wrapper). That fits the original brief, but none of the logic can be reused by a non-Unity app today.

---

## 4. Quality issues, bugs and risks

Severity is my judgment: **H** = fix before wide rollout or before the migration depends on it, **M** = should fix, **L** = minor.

### Correctness and robustness

1. **M: the event queue replace is not atomic, and a crash can lose the queue.** `EventQueue.cs:45-50` writes `.tmp`, **deletes** the real file, then moves. A crash between delete and move leaves only `events.json.tmp`, and `Load` (`:91-107`) never looks at `.tmp`, so every queued event is lost. The comment at `:37` claims the opposite. Fix: `File.Replace`, or on load recover from `.tmp` when the main file is missing. The Kotlin port must not copy this.
2. **M: the whole queue is rewritten synchronously on the main thread for every event** (`EventQueue.cs:73-78, 85-89`; up to 500 events of JSON per `Enqueue`/`Remove`). This can cause frame hitches on slow storage. The sender also does **one HTTP request per event** (`EventSender.cs:35-52`); NOTE.md already lists batching as future work.
3. **M: the Android `openStore` result is optimistic.** `GDPromoNative.java:53-69` returns `true` once the Runnable is posted. Failures inside `launchStore` (`:71-87`) are only logged, so C# reports `External` and closes the promo even when nothing opened.
4. **L: the timeout vs offline classification relies on error-message text.** `ErrorReasons.cs:20-24` matches `"timeout"`/`"timed out"` in `UnityWebRequest` error strings, which can change between Unity versions. The port should classify by exception type.
5. **L: the response size cap is checked only after the full download** (`PromoHttp.cs:60-65`), so a large body is still downloaded and held in memory.
6. **L: `UnitySendMessage` targets a private method found by name** (`GDPromoRunner.cs:472-476`, runner GameObject `"GDPromo"`). There is no `[Preserve]` and no `link.xml`. I did not verify whether IL2CPP managed stripping at higher levels keeps it. Add `[Preserve]`, or replace it with a `MonoPInvokeCallback` as planned below. If the host game renames or destroys the `"GDPromo"` object, the callback is silently lost.
7. **L: `CanPromote` uses `#if UNITY_IOS`** (`NativeBridge.cs:86`), which is also true in the Editor when the build target is iOS. Behavior in the Editor then depends on the selected build target. This is probably intended, but it is surprising.

### Platform configuration

8. **H for scale: the promoted-games list is hard-coded in three places.** `NativeBridge.cs:42-48` (packages and iOS schemes), the AAR manifest `<queries>` (`AndroidManifest.xml:5-11`), and through the C# constant `IosPostBuild.cs:28`. Adding a game needs a new SDK release in every game, and a game missing from `<queries>` is invisible on Android 11+. The server response has **no iOS scheme field** (`ItemDto`, `server/promo.json`); the package↔scheme mapping exists only on the client. iOS answers `canOpenURL` only for listed schemes (the post-build warns above 50, `IosPostBuild.cs:15-36`).
9. **M: the privacy manifest needs checking.** `NSPrivacyAccessedAPITypes` is empty (`PrivacyInfo.xcprivacy:38-39`). Today the SDK touches `NSUserDefaults` and the file system only through the Unity engine (PlayerPrefs, `File.*`), so Unity's own manifest may cover it; I did not verify that. **Once a native core uses `NSUserDefaults` directly, it must declare `NSPrivacyAccessedAPICategoryUserDefaults` (reason CA92.1).** Any file-timestamp API also needs a reason. Separately: (a) the manifest lives in a UPM package `Plugins/iOS` folder with a DefaultImporter meta, so check that it actually reaches the generated Xcode project; (b) the SDK sends a persistent random `player` id with every event. Whether that should be declared as an identifier data type (User ID or Device ID) is a question for legal, not something the code answers.
10. **M: the declared Unity range is untested.** `package.json` says `"unity": "2020.3"`, but NOTE.md and ANSWERS.md say only 6000.6.11f1 was tested. `CurrentActivity()` has a 2023.1 branch (`NativeBridge.cs:172-186`). Testing in Unity 2020.3–2023 is listed in ANSWERS.md as not done.
11. **L: the Android build uses `minifyEnabled false`, with a keep rule for `GDPromoNative` public statics** (`consumer-rules.pro`). That is fine today. With Kotlin, consumer rules must also keep the Unity-facing bridge classes and the callback interface used by `AndroidJavaProxy`.
12. **Info: no CI.** Tests run by hand (06-TEST-RESULTS.md). The KMP plan below depends on CI.

### Behaviors a migration could easily break

- Sticky A/B assignment depends on the PlayerPrefs keys `gdpromo.experiment_id` and `gdpromo.variant`, and on byte-exact FNV-1a over UTF-8 of `player + ":" + experimentId`, modulo the total weight (`VariantAssigner.cs:57-84`).
- Player id continuity: PlayerPrefs `gdpromo.player_id`.
- Unsent events live at `persistentDataPath/gdpromo/events.json`.
- Session semantics are driven by Unity `OnApplicationPause`. **A native full-screen Activity on Android pauses Unity.** If the core counted that as backgrounding, the session tracker would be affected; it needs a process-level foreground signal instead (§7.3).
- Timer semantics use `Time.realtimeSinceStartup` for scheduling and wall-clock Unix seconds for events and sessions. The port must choose its monotonic source on purpose, and test what happens to settings expiry across backgrounding.

---

## 5. KMP or "write it twice"?

The roadmap adds capping, consent, attribution, more formats and adapters, so the logic will grow well beyond today's roughly 1,000 lines. That growth is the strongest argument for KMP: one implementation of fetch, parse, eligibility, capping and event semantics, with one test suite. The costs are a Kotlin/Native binary in every iOS app, Swift API ergonomics, and a second build system on the iOS side. Each of these is measurable, so the spike in §9 decides.

If the spike fails, fall back to Kotlin (Android) plus Swift (iOS) cores that share the **same conformance fixtures** (§8). Most of the plan below, including the module boundaries, bridge, fixtures and migration order, applies either way.

---

## 6. Proposed layout

New top-level `native/` Gradle build. It replaces `android-plugin/`, which is kept until phase 5.

```
native/
  settings.gradle.kts
  gradle/libs.versions.toml
  gdpromo-core/                 # KMP library
    src/commonMain/kotlin/com/gamedistrict/promo/core/...
    src/commonTest/kotlin/...   # scenario + unit tests, virtual time
    src/androidMain/kotlin/...  # platform services (HTTP, storage, files, installed, store intent, lifecycle, log)
    src/iosMain/kotlin/...      # platform services (NSURLSession, NSUserDefaults, NSFileManager, canOpenURL, notifications, os_log)
    src/androidUnitTest/, src/iosTest/   # actual-implementation tests
  gdpromo-android/              # Android library (public Android SDK surface): renderers (later full-screen Activity/View), store launcher, AAR → Maven
  gdpromo-unity-android/        # Android library: UnityBridge (typed calls + JSON callback interface) – depends on gdpromo-android
ios/
  Package.swift                 # SPM: binaryTarget GDPromoCore.xcframework + Swift target GDPromo
  Sources/GDPromo/              # Swift facade (@objc-compatible) + UIKit (store sheet, later full-screen/video)
  Scripts/build-xcframework.sh  # KMP assemble + xcodebuild -create-xcframework, checksum, zip
conformance/
  fixtures/responses/*.json     # server answers (valid, clamped, broken, kill switch, …)
  fixtures/expected/*.json      # sanitized settings expected for each response
  scenarios/*.json              # timeline: clock, responses, calls → expected events/states
  bridge-transcripts/*.jsonl    # recorded core→bridge messages (feeds the Editor stub, §8)
unity/Packages/com.gamedistrict.promo/
  Runtime/                      # thin C# (see §7.4)
  Plugins/iOS/GDPromoUnityBridge.mm, GDPromo.xcframework (or GDPromoCore + GDPromo), PrivacyInfo.xcprivacy
  Android~/m2repository/        # local Maven repo (the `~` folder is ignored by Unity's importer)
  Editor/GDPromoDependencies.xml, IosPostBuild.cs, AndroidQueriesPostprocessor.cs
```

### 6.1 Where existing code goes

| Today | Goes to | Notes |
| --- | --- | --- |
| `GDPromo.cs` | **stays in C#** | Same signatures. It now calls `IPromoBackend` (Android bridge, iOS bridge or Editor stub). |
| `GDPromoRunner.cs`: fetch loop, watchdog, generations, expiry, pending settings and kill switch, `PickItem`, `ShouldShowIcon`, `Track`/`TrackError` deduplication, player id, `NormalizeUrl` | **commonMain** `PromoEngine` | Single-threaded state machine (§7.1). The Unity-specific parts (coroutines, `Update`, the back button) do not move. |
| `GDPromoRunner.cs`: view wiring, back button, `OnStoreSheetClosed` | **C#** `PromoPresenter` (uGUI) | Driven by core state messages |
| `Core/ResponseParser.cs`, `Model/*` | **commonMain** (`@Serializable` DTOs plus a `sanitize()` that keeps identical clamps and defaults) | Missing key vs default: JsonUtility uses field initializers. Reproduce with Kotlin defaults and fixtures. |
| `Core/VariantAssigner.cs` (incl. FNV-1a), `Backoff.cs`, `SessionTracker.cs`, `Clock.cs` | **commonMain** | FNV-1a on `ULong` over `encodeToByteArray()`. Golden values in fixtures. |
| `Core/IKeyValueStore.cs`, `PromoLog.cs` | **commonMain interfaces**, with actuals in androidMain/iosMain | SharedPreferences (own file) and `NSUserDefaults(suiteName:)` |
| `Events/*` (queue, sender, reasons, model) | **commonMain** (logic) plus an expect/actual atomic file store | Fix the atomic replace. Batch later. |
| `Net/PromoHttp.cs` | **commonMain** `HttpClient` interface, with actuals in androidMain (`HttpURLConnection`) and iosMain (`NSURLSession`) | Enforce the *total* timeout in common code (`withTimeout`). Platform timeouts are inactivity timeouts. |
| `Net/ImageCache.cs` | **core** downloads to a disk cache and validates size/dimensions. The **C#** renderer loads a `Texture2D` from the local file path. | Gives the offline-launch cache that is missing today |
| `NativeBridge.cs` `PromotedGames`, `IosPostBuild.cs` list | **Build-time config** (a ScriptableObject or JSON in the host project) plus a server `ios_scheme` field | `<queries>` and `LSApplicationQueriesSchemes` are generated at build time |
| `GDPromoNative.java` (`getInstalledPackages`, `openStore`, `isValidPackageName`) | **androidMain** (`InstalledAppChecker`, `StoreLauncher`) plus **commonMain** (`isValidPackageName`, shared with the parser) | Report real launch success (§4.3) |
| `GDPromoNative.mm` `canOpenURL` | **iosMain** (call on the main thread) | |
| `GDPromoNative.mm` store sheet | **Swift** `GDPromo` target (UIKit), implementing a core `StoreLauncher` interface | Keep the fallback logic and the "presented/loadFailed" race handling exactly as written |
| `UI/PromoView.cs`, `ShapeSprites.cs` | **stays in C#** (icon permanently, full-screen until native renderers exist) | Matches the hybrid recommendation for in-menu icons |
| `Editor/IosPostBuild.cs` | **stays in C#**, extended (§7.5) | |
| `Tests/Editor/*` | logic tests become **commonTest** with fixtures. C# keeps bridge/presenter/stub tests. | |
| `Tests/Runtime/*` (37 PlayMode tests) | Most become **commonTest scenarios** using virtual time (`kotlinx-coroutines-test`), which also removes the ~77 s of real waiting. A smaller set stays as on-device Unity smoke tests. | |

---

## 7. Design

### 7.1 Core runtime model

- A single-threaded core: all state mutation runs on one serial dispatcher (`Dispatchers.Default.limitedParallelism(1)`). This keeps the current main-thread-only reasoning behind generations, the watchdog and the pending settings. I/O runs off that dispatcher.
- Platform services are injected as interfaces defined in commonMain: `HttpClient`, `KeyValueStore`, `FileStore`, `InstalledAppChecker`, `StoreLauncher`, `LifecycleSource`, `Logger`, `Clock` (wall clock plus monotonic). Android/iOS supply defaults. Tests supply fakes. Swift can implement Kotlin interfaces, so UIKit-heavy pieces stay in Swift.
- Every public entry point catches `Throwable`. An uncaught Kotlin exception that reaches Objective-C/Swift terminates the app, and on Android it would surface through JNI. This keeps today's "never throws" contract.
- Outputs are delivered as listener callbacks on the platform main thread. The Unity bridge forwards them to C#, which re-dispatches (§7.4).

### 7.2 Libraries (keep the dependency footprint small)

| Need | Choice | Why |
| --- | --- | --- |
| JSON | `kotlinx-serialization-json` | The only practical commonMain option. Common across Android SDKs. On iOS it is compiled into the framework, so there is no consumer conflict. |
| Concurrency | `kotlinx-coroutines-core` (plus `-android` for `Dispatchers.Main`, or post to a `Handler` to avoid it) | Needed for timeouts and the serial dispatcher. Keep coroutine types **out of the public API**. |
| HTTP | **Platform clients through expect/actual**: `HttpURLConnection` and `NSURLSession`. **Not Ktor.** | `ktor-client-okhttp` brings in OkHttp and Okio, which ad SDKs also ship at varying versions. Ktor adds size and resolution risk for two POST endpoints and image GETs. |
| Key-value storage | expect/actual (SharedPreferences, `NSUserDefaults` suite) | Avoids `multiplatform-settings`; about 40 lines |
| Files | expect/actual (`java.io` with an atomic rename; `NSFileManager`/`NSData writeToFile:atomically:`) | Avoids Okio |
| Time | stdlib `kotlin.time` (`TimeSource.Monotonic`, `Duration`) plus expect/actual `epochSeconds()` | Avoids `kotlinx-datetime` |
| UUID | expect/actual (`UUID.randomUUID`, `NSUUID`) | Avoids opt-in experimental stdlib APIs |
| Swift interop | Hand-written Swift facade. **SKIE is optional** and decided in the spike. | See §7.3 |

Android consumers get `kotlin-stdlib`, `kotlinx-coroutines-*` and `kotlinx-serialization-*` as transitive dependencies. **That changes INTEGRATION.md's promise of "no Kotlin runtime, no AndroidX".** Mitigations:

- Compile with an older `apiVersion`/`languageVersion` and a pinned, older `coreLibrariesVersion`, so the minimum stdlib consumers need stays low.
- Avoid AndroidX: use `ActivityLifecycleCallbacks`, not `ProcessLifecycleOwner`.
- Measure the DEX/APK delta in the spike.

### 7.3 Public API in Kotlin and how Swift sees it

A sketch, not final:

```kotlin
// commonMain
object GDPromo {
  fun initialize(config: PromoConfig, listener: PromoListener? = null)
  fun setLevel(level: Int)
  fun setConsent(consent: ConsentState)            // new; gates events/ids
  val isPromoOpen: Boolean
  var verboseLogging: Boolean
  // hybrid: native-ad data for engine-drawn placements
  fun currentIcon(): IconAd?                       // id, iconFilePath, position, storeIds…
  fun reportIconShown(adId: Long); fun reportIconTapped(adId: Long)
  fun openFullscreen(adId: Long); fun closeFullscreen(); fun install(adId: Long)
}
interface PromoListener { fun onStateChanged(state: PromoState); fun onPromoOpened(); fun onPromoClosed() }
```

Rules that keep the Objective-C header export usable even without SKIE:

- Use listener interfaces, not `suspend` or `Flow`, in the public API.
- Use plain enums, no sealed hierarchies, no generics on public types, and no default arguments that Swift needs.
- Use `@ObjCName` for clean names and `@HiddenFromObjC` for anything internal.
- Use `Long`/`Int`/`String`/`Boolean` only, avoiding boxed `KotlinInt?` (use sentinels or a separate `has…` flag).

On top of that, ship a hand-written Swift facade in `ios/Sources/GDPromo` (`@objc` `NSObject` subclasses) that wraps the Kotlin types. iOS users never import the Kotlin module directly. The Unity `.mm` bridge can call it, and Kotlin changes stay out of the public Swift API.

- **SKIE** (Touchlab) improves suspend, Flow, sealed and enum interop, but it is a compiler plugin that must support your exact Kotlin version, which can hold back Kotlin upgrades. With the facade approach it is a convenience, not a requirement. Try it in the spike and adopt it only if it clearly helps.
- **Swift export** (direct Kotlin to Swift) was experimental as of my knowledge. Re-check its status at spike time. Do not base a public SDK on it yet.

Lifecycle: the core uses native foreground/background observers (Android `ActivityLifecycleCallbacks` with a started-activity count, so the SDK's own full-screen Activity does not count as background; iOS `UIApplication` notifications). Unity stops forwarding `OnApplicationPause`. This is needed for non-Unity apps anyway, and it fixes the session issue in §4.

### 7.4 Unity bridge

The C# part stays small: `GDPromo` (unchanged API) → `IPromoBackend` → `AndroidBackend` / `IosBackend` / `EditorBackend`.

- **Commands are typed calls:** `init(appKey, url, optionsJson)`, `setLevel(int)`, `reportIconShown(long)`, `iconTapped(long)`, `install(long)`, `close()`, `setConsent(json)`, `importLegacyState(json)`. Avoid JSON on hot paths, and keep the signatures primitive.
- **Callbacks use one JSON channel:** `{"v":1,"type":"state","icon":{...}}`, `{"v":1,"type":"opened"}`, `{"v":1,"type":"closed"}`, `{"v":1,"type":"log",...}`. Version the envelope. C# parses with `JsonUtility` into `[Serializable]` DTOs marked `[Preserve]`, and the package ships a `link.xml`.
- **Android:** `AndroidJavaClass("com.gamedistrict.promo.unity.UnityBridge")` for calls. `AndroidJavaProxy` implements `com.gamedistrict.promo.unity.UnityCallback { void onMessage(String json); }`. That interface needs a consumer ProGuard keep rule. Proxy callbacks arrive on the **Java thread that invoked them, not Unity's main thread**.
- **iOS:** `GDPromoUnityBridge.mm` exposes `extern "C"` functions that call the Swift/ObjC facade. C# registers one `static` callback with `[MonoPInvokeCallback]` (`void (*)(const char* json)`). The C# side copies the string before returning. This replaces `UnitySendMessage` and the GameObject-name coupling.
- **Main-thread dispatcher:** both callback paths push into a `ConcurrentQueue<string>`, drained in the existing runner's `Update()`. Game-facing events (`OnPromoOpened`/`Closed`) are raised only from there, with the existing per-handler try/catch (`GDPromo.cs:76-91`).
- **Rendering:** the C# `PromoPresenter` draws the icon from `state.icon` (file path to `Texture2D`) and reports `reportIconShown` when it actually becomes visible. The full-screen promo is drawn by uGUI until phase 6, then by native renderers.
- **Legacy state import:** on first native init, C# reads `gdpromo.player_id`, `gdpromo.experiment_id`, `gdpromo.variant` and the `events.json` path, then passes them to `importLegacyState`. The core stores a migrated marker. This avoids depending on Unity's PlayerPrefs storage format. Duplicate events are safe because the server deduplicates by `event_id` (the fake server does, `fake_server.py:383-387`). **Confirm the production server does too.**

### 7.5 Getting the binaries into the Unity package

**Android: prefer EDM4U with a local Maven repository inside the package.**

- `Editor/GDPromoDependencies.xml` declares `com.gamedistrict.promo:gdpromo-unity-android:x.y.z`, with a `<repository>` pointing at `Packages/com.gamedistrict.promo/Android~/m2repository`, or at your private Maven once you publish.
- Gradle then resolves `kotlin-stdlib`/`coroutines`/`serialization` against the game's ad SDKs. **Putting those jars in `Plugins/Android` is the usual cause of duplicate-class build failures.**
- **Risk:** today the sample has no EDM4U (`manifest.json`). Most games with ad mediation already have it, but list it as a prerequisite. The fallback for teams without EDM4U is a documented `mainTemplate.gradle` snippet.
- **Verify** that EDM4U resolves a repository path inside an embedded or git UPM package in your EDM4U version.

`<queries>`: generate it into an `.androidlib` (or with `IPostGenerateGradleAndroidProject`) from the build-time promoted-games config, instead of baking it into the AAR.

**iOS: ship the XCFramework in `Plugins/iOS`, not through CocoaPods.**

- The CocoaPods team has announced that trunk will become read-only, so do not plan new distribution on a public podspec. Avoid relying on EDM4U's iOS resolver, which uses CocoaPods.
- **Prefer a static framework** linked into the `UnityFramework` target, so nothing needs embedding.
- If the Swift facade or KMP output must be dynamic, a PostProcessBuild must `AddFileToEmbedFrameworks` on the **Unity-iPhone** (app) target and link it from `UnityFramework`.
- **Verify** that Unity 6000.6 imports `.xcframework` from a package `Plugins/iOS` folder with the right target. If it does not, add it in PostProcessBuild with `PBXProject` (`GetUnityFrameworkTargetGuid()`).
- Also check `package.json`'s `"unity": "2020.3"`. Old Unity versions may not handle XCFrameworks, and raising the minimum may be simpler.

PostProcessBuild steps (iOS):

- `LSApplicationQueriesSchemes` (exists today).
- Framework link/embed as above.
- If the facade is Swift inside a static framework: `ALWAYS_EMBED_SWIFT_STANDARD_LIBRARIES` and Swift linker settings on UnityFramework. Verify this in the spike.
- A privacy manifest with `UserDefaults` CA92.1. Prefer bundling it **inside the XCFramework** so the standalone SPM SDK has it too.
- Link `StoreKit` (the current `.meta` already adds it).

**Standalone distribution:** Android goes to Maven (private repository or Maven Central). iOS uses SPM `binaryTarget(url:checksum:)` for the zipped XCFramework plus the Swift source target. KMMBridge can automate publishing. Sign the XCFramework.

---

## 8. Testing strategy

1. **Shared fixtures in `conformance/`**, seeded from the existing tests and `server/promo.json`:
   - parser cases (`ResponseParserTests`, `EdgeCaseTests`: 20-item cap, duplicate variants, URL normalization, clamps);
   - FNV-1a and variant golden values (`VariantAssignerTests`);
   - backoff bounds;
   - the `ErrorReasons` mapping;
   - permanent-failure statuses.

   Kotlin/Native has no classpath resources, so a Gradle task generates Kotlin constants from the JSON files (or tests read them by absolute path).
2. **commonTest scenarios** cover what the PlayMode suite does today: slow, down, broken JSON, 500, missing images, kill switch while open, session cap, new session after 30 min, watchdog and late answer, events surviving errors, same `event_id` on resend. They run against fake platform services and **virtual time**, so they finish in seconds.
3. **Actual-implementation tests:**
   - androidUnitTest (Robolectric, or keep the JUnit style of `GDPromoNativeTest.java`) for package validation, the store intent and atomic file writes;
   - iosTest (simulator) for `NSURLSession` timeouts and the `NSUserDefaults` suite.
4. **Conformance on device:** a Unity sample build per platform, pointed at `server/fake_server.py` failure modes (it already has them). Run it in CI on an emulator/simulator, plus a manual device pass for the App Store sheet and `<queries>`.
5. **Editor stub consistency:**
   - The stub does not reimplement the logic. It replays recorded bridge transcripts (`conformance/bridge-transcripts`) produced by the commonTest scenarios.
   - Unity EditMode tests check that the C# side handles every message type and version. A CI check fails when transcripts change without being regenerated.
   - For a richer Editor later, an option is to build the same core as a Kotlin/Native desktop library (macOS/Windows) and call it through P/Invoke in the Editor. That is not a first-phase item.
6. **During the transition,** run the C# core and the native core against the same fixture set (differential testing) until the C# core is deleted.
7. **CI** (none today): Gradle `check` plus `iosSimulatorArm64Test` on macOS runners, Unity batch EditMode tests, and the Python server tests.

---

## 9. KMP spike (1–2 weeks, estimate) and go/no-go criteria

Build the smallest vertical slice: commonMain parser, sanitizer and variant assigner, plus the `/v1/promo` fetch through the platform HTTP actuals, exposed through the facade. Integrate it into the existing Unity sample on both platforms behind a scripting define.

| Criterion | What to measure | Go if |
| --- | --- | --- |
| iOS size | App Store thinned install size of the sample app with vs without the framework (Xcode Organizer or App Thinning Size Report, per device variant). Also measure the cost of a second, unrelated Kotlin/Native framework in the same app, since each K/N framework carries its own runtime. | Delta within a budget agreed **before** the spike (base it on what your games already accept for one ad-network SDK) |
| Android size and conflicts | APK/AAB delta after R8. A Gradle dependency report when built inside **one real game** with its mediation stack, using EDM4U. | No unresolved duplicate classes or forced downgrades. Delta within budget. |
| Swift API quality | Write the Swift sample against (a) the raw ObjC export, (b) the Swift facade, (c) SKIE | Through the facade: no `Kotlin*` types, `__`-prefixed names or coroutine types visible to Swift users |
| Unity iOS build | Unity 6000.6 **and** the oldest Unity version you commit to support. Simulator build, device archive, **TestFlight upload passes validation** (embedding, signing, privacy manifest) | All pass with no manual Xcode edits |
| Unity Android build | IL2CPP + R8 release build with the bridge, `AndroidJavaProxy` callbacks marshalled to the main thread | Works with minify on |
| Symbolication | Force a Kotlin crash and an uncaught Kotlin exception from a callback on iOS and Android. Check the reports in the crash tool your games use, plus Xcode Organizer. Check whether CrashKiOS-style reporting is needed. | Kotlin frames symbolicated with file and line, or a documented, working path to that |
| Build ergonomics | Clean CI build time for the XCFramework. Upgrading Kotlin by one minor version. | Acceptable to the team |

**No-go:** keep the module boundaries, bridge and fixtures, and implement the core twice (Kotlin and Swift) against the same conformance suite.

---

## 10. Phased migration (the Unity package stays shippable throughout)

Efforts are rough estimates for one engineer comfortable with Kotlin, with iOS review help. They exclude new ad formats.

| Phase | Work | Ships? | Estimate |
| --- | --- | --- | --- |
| **0. Prepare in C#** | Fix §4.1 (atomic queue) and §4.3. Add `sdk_version` to requests (ANSWERS.md §2 already proposes it). Add `[Preserve]`/`link.xml`. Split `GDPromoRunner` into an engine-like class plus a Unity presenter behind an `IPromoBackend` seam (C# backend only). Extract `conformance/` fixtures from the current tests. Add CI. | Yes, behavior unchanged | 1–2 wk |
| **1. Spike** | §9 | No (branch) | 1–2 wk |
| **2. commonMain logic** | Parser, sanitizer, models, variant assigner, backoff, session, error reasons, validation, `PromoEngine` state machine, event queue/sender logic. commonTest scenarios ported from the PlayMode suite. | Unity untouched | 2–3 wk |
| **3. Android native core** | androidMain actuals, `gdpromo-android`, `gdpromo-unity-android`, `AndroidBackend` plus dispatcher, legacy-state import, EDM4U dependencies, `<queries>` generation. Behind a define or runtime switch; **C# backend stays the default.** On-device conformance run. | Yes (opt-in) | 3–4 wk |
| **4. iOS native core** | iosMain actuals, Swift facade plus store sheet (port of `GDPromoNative.mm`), XCFramework build, `.mm` bridge with a `MonoPInvokeCallback`, PostProcessBuild, privacy manifest, TestFlight validation. Opt-in. | Yes (opt-in) | 3–4 wk |
| **5. Flip the default** | Native backends become the default on device. Pilot one or two games first and watch crash and event-volume dashboards. Then delete the C# core, keeping the presenter and the transcript-replay Editor stub. Retire `android-plugin/` and `GDPromoNative.mm`. | Yes | 1–2 wk + pilot time |
| **6. Standalone SDKs** | Maven and SPM publishing, native sample apps, native full-screen renderers (Android Activity or overlay, iOS `UIViewController`), switching Unity to the native full-screen renderer | Yes | 3–5 wk |
| **7. Roadmap features** | Consent, attribution (store-URL referrer / campaign token), interstitial and rewarded APIs, capping rules, adapters. These go into commonMain once and are shared by every wrapper. | Incremental | Not estimated |

Rough total to phase 5: **about 11–17 weeks**, an estimate that depends on spike results and iOS help.

---

## 11. Risks and open questions

**Risks**

- The AAR currently has zero dependencies (4 KB). Adding Kotlin transitive dependencies brings Gradle resolution into every game build. Mitigate with EDM4U, low `apiVersion`, and no Ktor/AndroidX.
- Two Kotlin/Native frameworks in one app (yours plus another vendor's) each carry a runtime. Measure this in the spike.
- SKIE or Kotlin version lock-in. The Swift facade limits the exposure.
- Native full-screen on Android pauses Unity, so the game's `OnPromoOpened` handler runs only after Unity resumes. Choose between an Activity and an overlay View in Unity's Activity, and document pause semantics per platform.
- Behavior drift during the dual-backend period. Mitigate with differential runs over the shared fixtures.
- Data continuity (player id, variant, queued events) relies on the legacy import, and on server-side `event_id` deduplication in production. The latter is not verifiable from this repository.
- The Editor no longer runs the real core. Developers see replayed behavior, not live server behavior. This is a known trade-off; the desktop K/N build is a later option.

**Open questions**

1. Which Unity versions must be supported? `package.json` says 2020.3, but only 6000.6 is tested. This affects XCFramework handling and Swift linking.
2. Is EDM4U acceptable as a hard requirement for games?
3. Is the native full-screen promo required in the first native release, or is uGUI acceptable until phase 6?
4. Should the promoted-games list (`<queries>`, schemes) come from per-game build config or from the server, which would need a new `ios_scheme` field? How is it kept within Apple's 50-scheme limit?
5. Which crash reporter do the games use? This determines the symbolication criteria.
6. What are the privacy and legal positions on the persistent `player` id, and on consent signals (GDPR/CCPA/COPPA, Kids category)?
7. Will the iOS store sheet live in Swift (facade target) or in iosMain Kotlin? The recommendation is Swift, which keeps UIKit delegate code idiomatic.
8. Who owns iOS on the team? IOS_PLAN.md says the author is primarily an Android engineer, and the App Store sheet and installed check have not been tested on a real iPhone.

---

## 12. Decision comparison: six adoption concerns (added 15 Dec 2026)

This section answers the team's follow-up questions about adopting KMP when games use different Unity versions and already contain many third-party libraries. External facts are linked in §12.3. Nothing here has been measured in one of the studio's real games yet.

**Summary:** KMP is feasible on all six points. It is only worth the cost if the standalone Android/iOS SDKs are a real near-term plan. If every consumer for the next year is a Unity game, keeping the current C# core is cheaper and carries none of these risks.

### 12.1 The six concerns

1. **Multi-version issues (Kotlin and build tools).** Manageable on Android; does not arise on iOS.
   - Unity games do not compile Kotlin. Gradle only merges the compiled AAR. If several SDKs bring `kotlin-stdlib`, Gradle picks the highest version, and stdlib is backward compatible.
   - The risk is the other direction: Kotlin libraries are backward compatible but not forward compatible. Compile the SDK against an old language/API level and Java 11 bytecode so that older build tools can consume the AAR.
   - On iOS the Kotlin runtime is compiled inside the framework, so it cannot clash with the game's other libraries.

2. **Kotlin dependency libraries.** The minimum is `kotlin-stdlib` only. Coroutines and serialization are optional. Avoid Ktor/OkHttp, because ad SDKs ship their own versions. Dependencies must be resolved by Gradle (EDM4U or the Gradle template), never copied as jars into `Plugins/Android`; that is what causes duplicate-class errors.

3. **Today the package has no third-party libraries.** KMP ends that on Android: the 4 KB zero-dependency AAR becomes an AAR plus a Kotlin runtime, and INTEGRATION.md's "no Kotlin runtime" promise has to change. Most games with ad mediation already contain `kotlin-stdlib`, but this has not been checked in the studio's games. Run a Gradle dependency report on one real game before deciding.

4. **Different Unity versions.** KMP reduces this exposure, because the C# part shrinks to a thin bridge that uses only long-stable Unity APIs. What remains per version:
   - `#if UNITY_x_OR_NEWER` defines in C#, as `NativeBridge.cs:172-186` already does.
   - Build-tool differences: Unity 6.3+ moved to Gradle 9.1 / AGP 9, and Unity 6.6 raised the minimum to Android 8.0 (API 26) from API 23 in Unity 6.0.
   - A CI build matrix over the Unity versions the studio commits to. Today only 6000.6 is tested, although `package.json` claims 2020.3.

5. **Native APIs across OS versions (API 35/36, iOS versions).** This work is the same in every approach; KMP does not add to it.
   - `androidMain` is ordinary Android code using `Build.VERSION.SDK_INT` checks, as `GDPromoNative.java:92` already does. iOS code uses availability checks.
   - Google Play now requires targeting API 36, but the game sets the target level. The SDK needs a low `minSdk`, the latest `compileSdk`, and a test pass on each new OS release.

6. **Is KMP established, and for how long?**
   - Stable since November 2023. The current Kotlin release is 2.4.0.
   - Google officially supports it for sharing business logic between Android and iOS, and uses it in Google Docs on iOS.
   - Google and JetBrains list production users including Cash App, Duolingo, McDonald's and Booking.com.
   - The weak spot is Swift export, still Alpha/Beta. That is why §7.3 proposes a hand-written Swift facade.
   - Nobody can promise a support period. If KMP were abandoned, the Kotlin code is still the Android SDK, and only the iOS core would need rewriting in Swift against the same conformance fixtures.

### 12.2 Options

| | A. Keep C# core | B. KMP core | C. Kotlin + Swift, written twice |
| --- | --- | --- | --- |
| New Android dependencies | None | `kotlin-stdlib` (+ optional) | `kotlin-stdlib`, or none if Java |
| iOS size cost | None | Kotlin/Native runtime (not yet measured) | Small |
| Non-Unity apps can use it | No | Yes | Yes |
| Logic maintained | Once | Once | Twice |
| Unity-version exposure | Highest (all logic in C#) | Low | Low |
| Long-term technology risk | Low (tied to Unity) | Medium | Lowest |

**Open decision:** how soon are the standalone SDKs needed? If soon, run the spike in §9 inside one real game before committing to B. If not, stay on A and fix the issues in §4.

### 12.3 Sources

- [Kotlin Multiplatform for iOS (stable status)](https://kotlinlang.org/docs/multiplatform/kmp-for-ios.html)
- [Kotlin 2.4.0 release report](https://daily.dev/posts/kotlin-2-4-0-released-h99te0o9t.md)
- [Swift export docs](https://kotlinlang.org/docs/native-swift-export.html)
- [Kotlin library compatibility (backward, not forward)](https://kotlinlang.org/docs/native-c-interop-stability.html)
- [Google: Kotlin Multiplatform on Android](https://developer.android.com/kotlin/multiplatform)
- [Google I/O / KotlinConf 2025 KMP post](https://android-developers.googleblog.com/2025/05/android-kotlin-multiplatform-google-io-kotlinconf-2025.html?m=0)
- [JetBrains: KMP use cases](https://kotlinlang.org/docs/multiplatform/use-cases-examples.html)
- [Google Play target API requirements](https://developer.android.com/google/play/requirements/target-sdk)
- [Unity 6.6 Android requirements](https://docs.unity3d.com/Manual/android-requirements-and-compatibility.html)
- [Unity 6.0 Android requirements](https://docs.unity.com/en-us/engine/6000.0/manual/platform-specific/android/introducing/requirements-and-compatibility)
- [Unity: Gradle 9.1 / AGP 9 update](https://discussions.unity.com/t/android-gradle-9-1-0-agp-9-0-0-update-in-unity-6-0/1709062/1)
- [CocoaPods trunk read-only plan](https://blog.cocoapods.org/CocoaPods-Specs-Repo/)
