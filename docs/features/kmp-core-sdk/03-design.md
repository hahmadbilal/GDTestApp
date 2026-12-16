# KMP core for the GDPromo SDK — Technical Design
**Version:** 1.0 · **Date:** 2026-12-16 · **Traces to:** [02-srs.md](02-srs.md) v1.0 · **Status:** Approved ([sign-off](evidence/3-design/signoff-design.md)) · **Reviewers:** Ahmad Bilal

## 1. Overview
All client-side logic of GDPromo moves into a layered Kotlin Multiplatform core (`model → domain → data → sdk`). Native shells on Android and iOS render the full-screen promo, open the store and check installed games; the Unity package keeps its C# API, a bridge, a main-thread dispatcher and the uGUI icon. The C# core stays as a selectable backend until parity. The approach was confirmed by the [KMP spike](../../spikes/2026-12-kmp-core/spike.md) (ADR-0002: go with B1).

## 2. Architecture approach & layer placement
Approach: **kmp-core**, B1 thin profile ([ADR-0001](adr/0001-layered-kmp-core-thin-dependencies.md), [ADR-0002](adr/0002-kmp-core-go-no-go.md), both accepted).

| Component | Owner layer | Notes / SRS |
|---|---|---|
| Public API for games | C# facade (`GDPromo`), unchanged signatures | FR-01–FR-07 |
| Native-first public API (hosts) | Kotlin `:sdk` + Swift facade | FR-90 |
| Unity bridge | C# + Kotlin (`gdpromo-unity-android`) + ObjC++ `.mm` | Primitives and JSON only |
| Main-thread dispatch to Unity | C# dispatcher | FR-07 |
| Icon view | C# uGUI, driven by core state | FR-33–FR-35 |
| Full-screen container | Kotlin/Android View or Activity (ADR-0003), Swift/UIKit | FR-38–FR-47 |
| Creative decoding | Native (`BitmapFactory`, `UIImage`) | FR-41, FR-63 |
| Networking (promo, events, images) | Kotlin `:data` with platform actuals (`HttpURLConnection`, `NSURLSession`) | FR-10–FR-16, FR-63 |
| JSON parsing | Strict common JSON reader in `:data` (ADR-0001 amendment) | FR-20–FR-28 |
| Config sanitize, eligibility, selection | Kotlin `:domain` | FR-20–FR-37 |
| Session, A/B, caps, hold-out | Kotlin `:domain` | FR-47, FR-55–FR-58, FR-82 |
| Kill switch, settings application | Kotlin `:domain` | FR-48, FR-49 |
| Fallback, timeouts, retries, watchdog | Kotlin `:domain` (scheduler port) | FR-14, FR-16, FR-60 |
| Answer and image cache | Kotlin `:data` (files), rules in `:domain` | FR-61, FR-62, FR-64 |
| Events (queue, sender, de-dup) | Kotlin `:domain` + atomic file store in `:data` | FR-65–FR-69a |
| Store launch | Android shell (Kotlin), iOS shell (Swift, `SKStoreProductViewController`) | FR-50–FR-53 |
| Installed check | Android shell (`PackageManager`), iOS shell (`canOpenURL`), list from build config | FR-13, FR-36, FR-54 |
| Identity (player id) | Kotlin `:domain` + key-value actual; legacy import | FR-12, FR-70, FR-72 |
| Consent, signals, measurement | Kotlin `:domain` ports, no implementation yet | FR-93–FR-95 |
| Backend selection and rollback | C# facade + core flag | FR-73, FR-74 |
| Build-time game list, manifests, Info.plist | C# Editor scripts | FR-54 |
| Editor behavior | C# stub (ADR-0004) | FR-75 |
| Promo decisions (later ML, DSP) | Backend (brain) | Plan §1 |

## 2b. Architecture
```mermaid
flowchart LR
    subgraph Game["Unity game (host)"]
        GC[Game code] --> F[GDPromo C# facade]
        F --> D[Main-thread dispatcher]
        F --> IC[uGUI icon]
        F --> CB[C# backend, default until parity]
    end
    subgraph Android["Android"]
        UBA[Unity bridge, Kotlin] --> SDKA[":sdk"]
        SHA[Android shell: container, store, installed] --> SDKA
    end
    subgraph iOS["iOS"]
        UBI[Unity bridge + iOS shell, ObjC++: container, store sheet, canOpenURL] --> SDKI[":sdk in GDPromoCore.xcframework"]
        SW[Swift facade, native iOS hosts later] --> SDKI
    end
    subgraph Core["KMP core (same code on both)"]
        SDKA --- DOM[":domain rules and engine"]
        SDKI --- DOM
        DOM --- DATA[":data repositories and platform actuals"]
        DOM --- MOD[":model"]
    end
    F -- "JSON + primitives" --> UBA
    F -- "JSON + primitives" --> UBI
    DATA -- "HTTPS /v1/promo, /v1/events" --> B[(Brain / current server)]
    SHA --> PS[Play Store]
    SHI --> AS[App Store]
    FH[Future hosts: MAX adapter, native app] -.-> SDKA
    FH -.-> SW
```
Trust boundaries: the network (server answers are untrusted input, sanitized in `:domain`), the bridge (payloads validated on both sides), and the OS (store and installed checks may fail).

## 3. Public API contract
The contract is written once here, then as signatures per layer. Bridge payloads go into shared fixtures under `contracts/bridge/v1/` (created with the `xpromo-contracts` check, proof G3.12). Rules: [sdk-api-rules](../../../.claude/skills/technical-design/references/sdk-api-rules.md).

**Compatibility:** the game-facing C# API does not change (FR-01, NFR-14). The Kotlin and Swift surfaces are new; they are tracked with an API dump from their first release.

### 3.1 Operations (platform-neutral)
| Operation | Input | Result | Rules | FR |
|---|---|---|---|---|
| `start` | app key, server URL, options | accepted: bool | Trims the URL and accepts http(s) only. The same key and URL again does nothing. A new key or URL restarts: in-flight answers are dropped (generation counter) and a fetch starts. Never throws | FR-04, FR-05, FR-10 |
| `setLevel` | level (int, negative → 0) | — | Stored before `start` and used once started | FR-06 |
| `setVerboseLogging` | bool | — | Errors are always logged | FR-76 |
| `iconTapped` | — | shown: bool | Re-checks installed (FR-36) and the cap, then asks the renderer to show | FR-34, FR-36, FR-47 |
| `promoShown` | — | — | Container calls it once it is on screen: records `seen` (fullscreen), counts toward the cap, raises *opened* | FR-07, FR-47, FR-66 |
| `promoShowFailed` | reason | — | The container could not present (FR-39): no `seen`, no count, icon stays | FR-39 |
| `closeRequested` | source (`close`, `back`) | — | Ignored before `close_delay_seconds`; otherwise the core asks the renderer to dismiss | FR-43 |
| `installTapped` | — | — | Records `tapped`, then asks the store launcher; dismisses on the result (Android) or when the iOS sheet closes | FR-50–FR-53 |
| `promoDismissed` | — | — | Container calls it once it is gone, whatever the cause. Records `closed`, raises *closed* once, applies pending settings | FR-07, FR-45, FR-48, FR-49 |
| `onForeground` / `onBackground` | — | — | Shell-internal (not for games). Drives sessions and FR-45 | FR-45, FR-55 |
| `stop` | — | — | Cancels timers and flushes the event log | — |
| `state` | — | state JSON | Last published state. Safe to read from any thread | FR-33 |

**Callbacks from the core**
| Callback | To | Payload | When |
|---|---|---|---|
| message `state` | listener (host) | icon state (§3.5) | After any change that affects what is drawn |
| message `opened` / `closed` | listener | reason | Exactly once per open and close |
| message `identity` | listener | player, experiment, variant | At start and whenever the assignment changes (FR-72 mirror) |
| message `backend` | listener | `csharp` / `kmp` for the next launch | When the answer's rollback flag changes (FR-74) |
| `showPromo(promoJson)` | renderer (shell) | item, creative file path, close delay, RTL | After an accepted `iconTapped` |
| `dismissPromo(reason)` | renderer | `user`, `install`, `kill_switch`, `background`, `store_failed` | When the core decides the promo must go |

**Ports the shell supplies** (interfaces in `:domain`): `HttpClient`, `KeyValueStore`, `MainQueue` (main-thread scheduling and a monotonic clock), `WorkQueue` (new: one serial background queue for disk work), `FileStore` (new), `InstalledApps`, `ImageProbe` (new: reads width and height without a full decode), `StoreLauncher` (new: `open(item, done(opened))`), `Logger` (new), `ConsentProvider` (new, optional, FR-93).

**Error codes**
- Server-facing (`error` event `reason`, FR-67): `timeout`, `offline`, `http_<status>`, `bad_answer`, `missing_images`, `no_request`.
- Local only (logged, not sent): `invalid_server_url`, `invalid_app_key`, `present_blocked` (FR-39), `store_failed` (FR-53), `bridge_version_mismatch`.

**Event types** (`type` on `/v1/events`): `seen`, `tapped`, `closed`, `error`, and new `holdout` (FR-82). `placement` (`icon`, `fullscreen`) is kept as today.

### 3.2 Unity C#
```csharp
// Public: unchanged (FR-01). Same members, same semantics.
public static class GDPromo {
    public static event Action OnPromoOpened;   // Unity main thread, once per open
    public static event Action OnPromoClosed;   // Unity main thread, once per close
    public static int Level { get; }
    public static bool IsPromoOpen { get; }
    public static bool VerboseLogging { get; set; }
    public static void Init(string appKey, string serverUrl);
    public static void SetLevel(int level);
}

// Internal: one backend runs per process (FR-73, X-3).
internal interface IPromoBackend {
    void Configure(string appKey, string serverUrl);
    void OnLevelChanged(int level);
    bool IsFullscreenOpen { get; }
    void Shutdown();
}
internal sealed class CSharpBackend : IPromoBackend { /* today's GDPromoRunner */ }
internal sealed class KmpBackend : IPromoBackend { /* bridge + uGUI icon presenter */ }
```
**Backend selection (FR-73):** a build setting, so game code does not change. A `GDPromoSettings` asset (Project Settings → GDPromo) holds `Backend = CSharp | Kmp`, default `CSharp`, plus the promoted-games list (FR-54). At start-up the C# facade reads the PlayerPrefs key `gdpromo.backend_next`, written from the server's rollback flag (FR-74). That key can only roll a `Kmp` build back to `CSharp` for the next launch; a build set to `CSharp` ignores a stored `kmp` value (amended in Phase 5, see ADR-0008 §Amendment).

**Editor (FR-75, Q-5), proposal for ADR-0004:** the Editor has no native layer. With `Kmp` selected, Play mode runs the C# backend, which already draws the icon and a uGUI full-screen and never throws. It logs once: "KMP backend runs on device; Editor uses the C# backend". This costs nothing until the switch-over. When the C# backend is removed, a replay stub that plays the `contracts/bridge/v1` fixtures replaces it. A desktop build of the core is rejected because it adds two Kotlin/Native targets, plus Windows tooling, for an Editor-only use.

### 3.3 Kotlin (Android hosts, Unity bridge, MAX adapter later)
```kotlin
@ObjCName("GDPCore", exact = true)
class GDPromoCore internal constructor(/* ports */) {
    fun start(appKey: String, serverUrl: String, options: GDPromoOptions): Boolean
    fun setLevel(level: Int)
    var verboseLogging: Boolean
    fun iconTapped(): Boolean
    fun promoShown()
    fun promoShowFailed(reason: String)
    fun closeRequested(source: String)
    fun installTapped()
    fun promoDismissed()
    fun setListener(listener: GDPromoListener?)
    fun setRenderer(renderer: GDPromoRenderer?)
    val stateJson: String
    val level: Int
    val playerId: String?
    fun stop()
    companion object { const val VERSION: String }
}

/** Options as plain properties: adding one later is not a breaking change (Java and ObjC friendly). */
@ObjCName("GDPOptions", exact = true)
class GDPromoOptions {
    var host: String = "native"              // "unity", later "max"
    var playerId: String? = null             // Unity passes the PlayerPrefs id (FR-72)
    var experimentId: String? = null         // legacy assignment import (FR-70)
    var variant: String? = null
    var promotedGamesJson: String? = null    // [{"package":"…","ios_scheme":"…"}] (FR-13, FR-54)
    var legacyEventsPath: String? = null     // v0.1 events.json (FR-71)
}

/** One method, envelope JSON (§3.5). New message types never change this interface. */
@ObjCName("GDPListener", exact = true)
fun interface GDPromoListener { fun onMessage(messageJson: String) }

/** Implemented by the SDK's own shells (container), not by game code. */
@ObjCName("GDPRenderer", exact = true)
interface GDPromoRenderer {
    fun showPromo(promoJson: String)
    fun dismissPromo(reason: String)
}

object GDPromoAndroid { @JvmStatic fun create(context: Context): GDPromoCore }   // applicationContext only
```
Java usage (native host):
```java
GDPromoCore core = GDPromoAndroid.create(getApplicationContext());
GDPromoOptions o = new GDPromoOptions();
o.setPromotedGamesJson("[{\"package\":\"com.example.game2\"}]");
core.setListener(json -> render(json));            // SAM, main thread
core.start("app-key", "https://promo.example.com", o);
```
Unity's Android entry point stays `com.gamedistrict.promo.UnityBridge` (static methods, §3.5). It owns the Android shell: the full-screen container, store launcher, installed check and lifecycle observer. Nothing in the listener or renderer interfaces uses a Kotlin-only type (FR-90, rules: no `Result`, no lambdas or generics at the bridge).

**Extension path (FR-90–FR-92, FR-96):** `load(placementId)` → ready/failed → `show(placementId)` is added later as an additive pair on `GDPromoCore`, with new `ready` / `load_failed` message types. No existing signature changes. The engine selects behavior by `format` (§5) through an internal format registry, and shells select a renderer by creative `kind`. Today the registry holds `icon_fullscreen` and `still` only. A test-only format and renderer prove that adding one needs no change elsewhere (TDD, Phase 4).

### 3.4 Swift (native iOS hosts) and Objective-C (Unity)
```swift
public final class GDPromo {
    public static let shared: GDPromo
    public static var version: String { get }
    public var verboseLogging: Bool
    public var level: Int { get }
    public var playerId: String? { get }
    public var state: GDPromoState? { get }
    public var onStateChanged: ((GDPromoState) -> Void)?   // main thread
    public var onPromoOpened: (() -> Void)?
    public var onPromoClosed: (() -> Void)?
    @discardableResult
    public func start(appKey: String, serverURL: URL, promotedGamesJSON: String? = nil) -> Bool
    public func setLevel(_ level: Int)
    @discardableResult public func iconTapped() -> Bool   // shows the SDK's container
    public func stop()
}
```
The Swift facade includes the SDK's own container, so a native host does not render the promo itself. It is for native iOS apps on iOS 15+, a later deliverable. Its shape was reviewed in the spike (criterion #9).

**Unity on iOS uses Objective-C++, not Swift.** The Unity plug-in's iOS shell (container view controller, `SKStoreProductViewController`, `canOpenURL`, lifecycle) is a `.mm` file in `Plugins/iOS`, like today's `GDPromoNative.mm`. It talks to `GDPCore` through the framework's ObjC header. Reason: NFR-10 needs iOS 12.0. Swift code in a Unity build on iOS 12.0–12.1 would need the Swift runtime embedded, and the oldest-runtime check (spike #4) is still open. ObjC has no runtime cost and no build setting. To record in ADR-0009.
```objc
// Unity bridge (C ABI for DllImport)
int  GDPromoCore_Start(const char* appKey, const char* serverUrl, const char* optionsJson, const char* callbackObject);
void GDPromoCore_SetLevel(int level);
void GDPromoCore_SetVerbose(int verbose);
int  GDPromoCore_IconTapped(void);
const char* GDPromoCore_StateJson(void);   // malloc'd, freed by IL2CPP
const char* GDPromoCore_Version(void);
void GDPromoCore_Stop(void);
```

### 3.4b Packaging and build (NFR-07–NFR-10, NFR-15, NFR-17)
- **Android (Unity):** one pre-shrunk AAR (`gdpromo-core-min.aar`). It is R8-shrunk at library build time together with `kotlin-stdlib`, keeps only `UnityBridge`'s public statics, and repackages everything else under `com.gamedistrict.promo.z`. It adds no Gradle dependency, so games need no EDM4U, which answers Q-8. The spike measured +29–32 KB on Unity 2022.3 and 6000.3, with and without minify, and ran on an emulator. **Android (native Maven SDK, later):** a plain AAR with a normal `kotlin-stdlib` dependency.
- **iOS:** one static `GDPromoCore.xcframework` (`smallBinary`, minimum iOS 12.0), plus the `.mm` shell as source in `Plugins/iOS`.
- **Build-time list (FR-54, NFR-17):** C# Editor scripts read `GDPromoSettings`. They generate the Android `<queries>` packages and the iOS `LSApplicationQueriesSchemes` (the build fails above 50), and pass the list to the core as `promoted_games`. Games make no manual Gradle, manifest or Xcode edits.
- **Toolchain (NFR-08, NFR-09):** Kotlin metadata level 2.2, so Unity's D8/R8 can read it; Java 11 bytecode; minSdk 25. The build matrix is Unity 2022.3.62f2, 6000.3.6f1 and 6000.6.11f1, all built in the spike.
- **Parity (NFR-15):** the conformance fixtures (`contracts/`) run in `commonTest` on JVM, Android and iOS, and through the C# backend for differential checks.

### 3.5 Bridge protocol v1 (C# ↔ native)
**C# → native:** Android calls static methods on `com.gamedistrict.promo.UnityBridge` with the same names and arguments as the C functions above (`start(activity, appKey, serverUrl, optionsJson, callbackObject)`). Arguments are strings and ints only.

**Native → C#:** `UnitySendMessage("GDPromo", "OnCoreMessage", <envelope>)`, delivered on the Unity main thread.

```json
// options (C# → native, in start)
{ "v": 1, "type": "options", "host": "unity", "verbose": false,
  "player": "6f1c…", "experiment_id": "icon_position_test", "variant": "left",
  "legacy_events_path": "/data/…/files/gdpromo/events.json",
  "promoted_games": [ { "package": "com.example.game2", "ios_scheme": "gdgame2" } ] }

// messages (native → C#)
{ "v": 1, "type": "state", "icon_visible": true, "icon_position": "top_left",
  "icon_path": "/data/…/gdpromo/images/3fa9….img", "item_id": 412,
  "experiment_id": "icon_position_test", "variant": "left" }
{ "v": 1, "type": "opened", "item_id": 412 }
{ "v": 1, "type": "closed", "item_id": 412, "reason": "user" }
{ "v": 1, "type": "identity", "player": "6f1c…", "experiment_id": "icon_position_test", "variant": "left" }
{ "v": 1, "type": "backend", "next_launch": "csharp" }
```
Rules: unknown keys and unknown `type`s are ignored on both sides. On a different major `v`, C# logs `bridge_version_mismatch` and uses the C# backend for the session. Unity needs no creative data because the native container draws the full-screen. The spike's `OnCoreState` method and flat state object are replaced by this envelope.

## 4. Data model & storage
**Model (`:model`):** `PromoSettings`, `PromoItem`, `Experiment`, `Assignment`, `Decision` (new), `PromoState`, `PromoEvent`, `CachedAnswer`, `ImageRecord`. These are plain data classes and are never exported.

**Key-value store** (Android `SharedPreferences` file `gdpromo`; iOS `NSUserDefaults` standard). Every key is prefixed `gdpromo.core.`: Unity's PlayerPrefs on iOS share `NSUserDefaults`, so unprefixed names could collide with the C# backend's keys by accident.
| Key | Value | FR |
|---|---|---|
| `gdpromo.core.player_id` | UUID | FR-12, FR-72 |
| `gdpromo.core.experiment_id`, `gdpromo.core.variant` | assignment | FR-57 |
| `gdpromo.core.storage_version` | `1` | migration |

**Files.** Root: Android `noBackupFilesDir/gdpromo-core/`; iOS `Library/Application Support/gdpromo-core/`, marked `isExcludedFromBackup`. Every file is written on the `WorkQueue`. File names never come from server strings.
| File | Content | Write | Limit | FR |
|---|---|---|---|---|
| `answer.json` | `{"v":1,"saved_at_ms":…,"server":…,"app_key":…,"body":"<raw answer>"}`. The raw body is kept and sanitized again on load, so rule fixes apply to old caches | temp file + rename, after each good answer | body ≤ 256 KB; max age 7 days. A `saved_at_ms` more than 1 day in the future counts as expired. A different server or app key is ignored (FR-05) | FR-61, FR-62 |
| `images/<sha256(url)>.img` + `images/index.json` | bytes; index of url → file, bytes, width, height, last used | temp + rename | 20 MB, least recently used first; the cached answer's images are evicted last; files are checked (size + `ImageProbe`) before use | FR-63, FR-64 |
| `events.log` | One JSON line per operation: `{"op":"add",…event}` or `{"op":"ack","event_id":…}`. Appended, so there is no full rewrite per event. A torn last line is dropped on load. Compacted by temp + rename when acks > 50 or the file is > 256 KB | append on `WorkQueue` | 500 pending, oldest dropped | FR-68, FR-69, FR-69a |

A crash during an append loses only the line being written. A crash during compaction leaves the old file, because the rename has not happened (FR-68, X-2).

**Unity-side keys (C#, PlayerPrefs):** the existing `gdpromo.player_id`, `gdpromo.experiment_id` and `gdpromo.variant`, plus new `gdpromo.backend_next` (FR-74).

**Legacy import and backend switching (FR-70–FR-72).** For Unity hosts, PlayerPrefs stays the source of truth for identity, because both backends can read it. Native code never parses PlayerPrefs files, which use a different format per platform.
1. At start, C# passes the PlayerPrefs player id and assignment in `options`.
2. The core keeps a valid UUID it receives. Otherwise it uses its stored id, otherwise it creates one. The assignment is imported when the core has none for that experiment id.
3. The core sends an `identity` message. C# writes it to PlayerPrefs, so a later switch to the C# backend sees the same id and variant.
4. Events: when `legacy_events_path` exists, the core reads it on the `WorkQueue`. The v0.1 format is `{"events":[…]}` from `JsonUtility`. The core adds each event it does not already hold (de-duplicated by `event_id`), saves its log, then deletes the legacy file. Running this at every start means events the C# backend queued after a rollback are picked up again on return, never twice.
5. Events queued by the core during a rollback stay in `events.log` and are sent when the KMP backend runs again.

**Migration.** `storage_version` is 1. A future version migrates on the `WorkQueue` at start. A version higher than the code knows clears the cache files and keeps the identity keys.

## 5. Remote config schema
Today's `/v1/promo` answer, unchanged, plus four optional additions. Old servers that omit them behave exactly as today.
```json
{
  "schema_version": 1,
  "show": true,
  "refresh_seconds": 60,
  "retry_seconds": 15,
  "config": {
    "enabled": true,
    "icon_after_level": 3,
    "close_delay_seconds": 3,
    "max_fullscreen_per_session": 2,
    "experiment": { "id": "icon_position_test",
      "variants": [ { "name": "control", "weight": 50, "icon_position": "top_right" },
                    { "name": "left", "weight": 50, "icon_position": "top_left" } ] }
  },
  "decision": { "variant": "left", "holdout": false },
  "client": { "legacy_backend": false },
  "items": [ { "id": 412, "name": "Bubble Pop", "format": "icon_fullscreen",
               "store_id": "com.example.game2",
               "store_url": "https://play.google.com/store/apps/details?id=com.example.game2",
               "app_store_id": 1000000412, "icon_url": "https://…/bubble-icon.png",
               "creatives": [ { "url": "https://…/bubble-landscape.png", "kind": "still" } ] } ]
}
```
| Field | Type | Default | Clamp / rule | FR |
|---|---|---|---|---|
| `schema_version` *(new)* | int | 1 | > 1 → no promo, one `bad_answer`. New fields never bump it, only breaking changes do | FR-81 |
| `show` | bool | false | `show:true` + `enabled:false` = off | FR-27 |
| `refresh_seconds` | int | 300 | 30–86400 | FR-22, FR-23 |
| `retry_seconds` | int | 60 | 10–3600 | FR-22, FR-23 |
| `config.enabled` | bool | true | false = kill switch | FR-48 |
| `config.icon_after_level` | int | 0 | ≥ 0 | FR-23 |
| `config.close_delay_seconds` | number | 3 | ≤ 30; negative or NaN → 3 | FR-23 |
| `config.max_fullscreen_per_session` | int | 1 | ≤ 100; negative → 1 | FR-23 |
| `config.experiment` | object | none | Variants with weight ≤ 0, an empty name or a duplicate name are dropped; an experiment with none left is no experiment. Unknown `icon_position` → `top_right` | FR-28, FR-58 |
| `decision.variant` *(new)* | string | none | Used and stored instead of the client's choice when it names an existing variant; otherwise ignored | FR-32 |
| `decision.holdout` *(new)* | bool | false | true → no promo; one `holdout` event per session | FR-82 |
| `client.legacy_backend` *(new)* | bool | false | true → the next launch uses the C# backend; false or missing → KMP on the launch after | FR-74 |
| `items[]` | list | [] | First 20 valid items kept, in order; item rules as in FR-24 and FR-26 | FR-24–FR-26 |
| `items[].format` *(new)* | string | `icon_fullscreen` | Unknown → item skipped | FR-84, FR-91 |
| `items[].creatives[].kind` | string | `still` | Unknown → creative skipped; no usable creative → item dropped | FR-24, FR-84 |

The C# backend must also honor `client.legacy_backend: false` so it can hand control back (FR-74). This is a small additive change to `ResponseParser.cs`, planned as a Phase 5 slice.

## 6. Backend contracts
The contract owner is Ahmad Bilal (Q-4). Owner sign-off on this section is part of the G3 design sign-off. `server/fake_server.py` and `server/test_fake_server.py` are updated in the first Phase 5 slice.

**`POST {server}/v1/promo`.** The request adds four fields (FR-80); a server that ignores them behaves as today.
```json
{ "app_key": "k", "player": "6f1c…", "installed": ["com.example.game1"], "level": 4,
  "sdk_version": "0.2.0", "platform": "android", "host": "unity",
  "capabilities": { "formats": ["icon_fullscreen"], "creatives": ["still"] } }
```
- Target size is ≤ 2 KB (NFR-06). With 50 promotable games, `installed` is the largest field (about 1.5 KB worst case).
- A 2xx with a body is parsed; any other status is `http_<status>`. There are no caching headers: the request is a POST, and the client keeps its own disk cache (§4).
- A body over 256 KB is `bad_answer`. The client stops reading at 256 KB + 1 byte.

**`POST {server}/v1/events`.** One event per request, as today.
```json
{ "app_key": "k", "player": "6f1c…", "type": "seen", "placement": "icon", "target_id": 412,
  "experiment_id": "icon_position_test", "variant": "left",
  "event_id": "b0c7…", "ts": 1797379200 }
```
- New type `holdout`: `target_id` 0, `placement` empty, `variant` from `decision`.
- No tracking-URL fields (FR-83): the client requests only each item's `icon_url`, creative URLs and store link as given; click-outs go through the store link (FR-51, FR-52).
- Responses: 2xx means accepted, and a duplicate `event_id` is also a 2xx (today's server already drops duplicates). 400, 404, 422 and any other 4xx except 408 and 429 drop the event. 408, 429, 5xx and network errors retry with 5–600 s backoff (FR-69).
- Proposed for owner decision: optional `sdk_version`, `platform` and `backend` on each event, so pilot dashboards can compare the two backends (NFR-11). Old servers ignore them.

**Fake-server changes:**
- Accept and log the new request fields.
- Add `holdout` to `EVENT_TYPES`.
- Add modes `schema_v2`, `holdout`, `decision`, `rollback` and `video_only`.
- Add admin page toggles for the new modes.

## 7. Threading & lifecycle
| Work | Android | iOS | Notes |
|---|---|---|---|
| Core state: engine, rules, timers, sessions | Android main thread (`Handler(Looper.getMainLooper())`) | main queue | One thread owns all state, so no locks (spike design, ADR-0001) |
| Parse + sanitize an answer | `WorkQueue` | `WorkQueue` | Pure functions. The result is posted to main. Keeps 256 KB parses off the frame thread (NFR-03) |
| Disk: answer cache, image index, events log | `WorkQueue`: one daemon thread | `WorkQueue`: serial `DispatchQueue`, utility QoS | FR-69a |
| HTTP | `HttpURLConnection` on a small executor | ephemeral `NSURLSession` | Completion is posted to main |
| Image probe (size only) | `WorkQueue`, `BitmapFactory` bounds | `WorkQueue`, `CGImageSource` | FR-63 |
| Creative decode for the container | `WorkQueue` with `inSampleSize` to screen size | background `UIImage(contentsOfFile:)` + `preparingForDisplay()` | NFR-05 |
| Container, store launch, installed check | main | main | UIKit and Android views |
| C# API calls | Unity thread → `UnityBridge` posts to Android main | Unity thread = main thread: direct call | FR-02 |
| Callbacks to the game | `UnitySendMessage` → next Unity frame, main thread | same | FR-07; each handler runs in its own try/catch (FR-03) |

**Main-thread budget (NFR-03).** On Android the core's main thread is not Unity's render thread, so core work never takes frame time there. On iOS it is the same thread. There, applying a parsed answer and publishing state must stay well under 1 ms, which is why parsing runs on the `WorkQueue`. Spike criterion #14 measures this on a device.

**Clock.** Sessions need a monotonic clock that keeps counting while the device sleeps (FR-55: "> 30 min in background"). Android's `SystemClock.elapsedRealtime()` does. The spike's iOS `MainQueue` uses `ProcessInfo.systemUptime`, which stops during sleep, so a 31-minute background with the screen off could be counted as shorter. Fix: use `clock_gettime_nsec_np(CLOCK_MONOTONIC)`, which counts sleep on Darwin. Check it against Apple's required-reason API list when writing the privacy manifest. Wall-clock time is used only for event `ts` and the cache's `saved_at_ms`.

**Lifecycle.**
- *Create:* the core is created lazily by `start`. `UnityBridge` and the `.mm` shell hold one instance per process.
- *Foreground/background:* each shell observes it, with no Unity forwarding.
  - Android: `Application.registerActivityLifecycleCallbacks` with a started-activity count (no AndroidX, NFR-07).
  - iOS: `UIApplicationDidEnterBackground` / `WillEnterForeground` notifications, which also fire in scene-based apps.
- *Background with a promo open (FR-45):* the core calls `dismissPromo("background")`, records `closed` and raises *closed*. Unity receives it when it resumes. The exception is a store launch the SDK started: the core sets a flag before calling `StoreLauncher` and clears it on the next foreground.
- *Container ownership (X-7):* the container belongs to the native shell, never to a Unity object. A scene load or the destruction of a Unity GameObject does not close it, and the close is still reported. The C# `GDPromo` object stays `DontDestroyOnLoad`, as today.
- *Android Activity destroyed while open* (not a configuration change): treated as dismissed, so `closed` is recorded once.
- *Stop:* cancels timers and flushes `events.log`.

**Android container (Q-6, FR-46), proposal for ADR-0003: a full-screen `Dialog` on the current Activity, as in the spike's native host.**
| | Dialog over Unity's Activity (proposed) | Separate Activity |
|---|---|---|
| Rotation, multi-window, dark mode (FR-44) | Survives: Unity's Activity declares `configChanges` and the Dialog stays attached | Needs its own `configChanges` and state saving |
| Unity paused by the OS | No (only a focus change), same as iOS | Yes (`onPause`), different from iOS |
| Manifest and theme | None | New `<activity>` entry merged into every game |
| Back key (FR-43) | The Dialog's own window gets it | The Activity gets it |
| Process death while open | Gone with the process; nothing to restore | Android may try to recreate it with no core state |

Whether Unity mutes audio on the focus change is checked on a device (spike #12) before ADR-0003 is accepted. The integration guide then states it (FR-46).

**When `OnPromoOpened` fires (FR-46):**
- Android: when the Dialog is shown (`onShow` → `promoShown`).
- iOS: in the present completion of a `.overFullScreen` modal from the top-most view controller (FR-39). Unity keeps rendering underneath, and `OnApplicationPause` is not raised.
- Both platforms: the game pauses itself in `OnPromoOpened`, as today.

## 8. Caching, retries, timeouts
| Rule | Value | Enforced in | FR |
|---|---|---|---|
| Promo request timeout | 5 s total, measured by the core with a `MainQueue` timer that drops the answer by generation. Platform connect/read timeouts are also set to 5 s as a backstop | `:domain` `FetchPolicy` | FR-14 |
| Answer body cap | 256 KB; reading stops at cap + 1 | `:data` HTTP actuals | FR-15 |
| Watchdog | New fetch if one is unfinished after 30 s; the late answer is dropped | `:domain` | FR-16 |
| Refresh | every `refresh_seconds` after a good answer | `:domain` | FR-10 |
| Retry after failure | `retry_seconds × 2^(failures−1)`, capped at 900 s, ±20 % jitter | `:domain` `Backoff` | FR-60 |
| Last good answer | Kept through failures; replaced by any newer good answer; max age 7 days; `enabled:false` applies at once | `:domain` `AnswerCachePolicy` | FR-61 |
| Launch from cache | Load `answer.json` and check its images on the `WorkQueue`. Apply the cache if it is fresh and complete, then fetch at once. A fetched kill switch applies at once; other changes wait until close when a promo is open | `:domain` + `:data` | FR-62, FR-49 |
| Image download | 15 s timeout; 8–4096 px per side; failure to decode = missing | `:data` + `ImageProbe` | FR-63 |
| Image prefetch | After a good answer, icon and creative for the first two not-installed items only | `:domain` | NFR-06, FR-30 |
| Image cache | 20 MB, least recently used first, cached answer's images pinned, validated before use | `:data` `ImageStore` | FR-64 |
| Event retry | 5 s → 600 s backoff; `event_id` kept on resend | `:domain` `EventSender` | FR-69 |
| Event store | 500 pending, oldest dropped; append log | `:data` `EventLog` | FR-68 |
| Error de-duplication | one per reason per session | `:domain` | FR-67 |
| Sending paused | while `enabled:false` | `:domain` | FR-48 |

Every failure in UC-07 therefore ends with the cached promo or no promo, with no main-thread work beyond applying state (NFR-12). All delays run on `MainQueue.postDelayed` with virtual time in tests, as the spike's 201 common tests already do.

## 9. Security & privacy
**Data inventory**
| Data | Source | Stored | Sent | Personal? |
|---|---|---|---|---|
| Player id | Random UUID made on first launch, app-scoped | KV + PlayerPrefs | requests, events | Pseudonymous user id |
| Installed promoted games | `PackageManager` / `canOpenURL`, only for the build-time list | memory | requests | Yes: "installed apps" (limited list), same as v0.1 |
| Level | game | memory | requests | No |
| Events (type, item, variant, time) | SDK | `events.log` | events | Product interaction |
| `sdk_version`, `platform`, `host`, `capabilities` | SDK | — | requests | No: technical |

Not collected: advertising ids (GAID, IDFA), IDFV, Android id, location, contacts. The server sees the IP address, as it does today. The player id is never a device id (NFR-13).

**Transport.** HTTPS for production. Plain http is still accepted (FR-04 parity) for local test servers, but only works where the game's own network-security config or ATS allows it: the SDK adds no cleartext exception. No certificate pinning, so server moves stay possible. iOS uses an ephemeral `NSURLSession` (no cookies, no URL cache). Android uses `HttpURLConnection` with `useCaches=false` and no cookie handler.

**Untrusted input.**
- Answers: 256 KB cap, then a strict JSON reader with nesting depth ≤ 64 (spike), then the sanitizer (FR-20–FR-28).
- Store URLs: limited to `https://play.google.com/`. The iOS store sheet and URL are built from `app_store_id`. The SDK never opens an arbitrary URL from an answer.
- Images: 15 s timeout and a pixel-size cap. Proposed: a 5 MB per-image download cap (not in the SRS; owner to confirm).
- Files: names are hashes, so a server string can never become a path. Cached files are re-sanitized or re-checked on load, because the disk counts as untrusted on rooted devices.
- No WebView and no script execution.
- Bridge: malformed messages are ignored on both sides, and calls before `start` do nothing.

**Local data.** No secrets are stored, so nothing is encrypted. Files are excluded from backup and deleted with the app.

**iOS privacy manifest.** A `PrivacyInfo.xcprivacy` ships in the Unity plug-in and in the framework:
- `NSPrivacyTracking` false.
- Collected types: User ID (app functionality, analytics; not used for tracking), Product Interaction.
- Accessed APIs: UserDefaults (CA92.1), plus any boot-time API the clock uses.

It is checked with a signed archive (spike #5, blocked on signing).

**Play Data safety.** No new data types compared with v0.1: Device or other IDs (player UUID), App activity (interactions), and Installed apps (limited list). The integration guide lists them for studios.

**Consent (FR-93).** `ConsentProvider` port in `:domain`. With no provider registered, requests carry only today's fields plus the FR-80 technical fields, which identify nobody. Owner to confirm that FR-80 fields count as allowed without consent.

**Families policy.** No ad ids and no third-party SDKs, so nothing changes. Which campaigns are suitable is decided by the server.

**Threats**
| Threat | Impact | Control |
|---|---|---|
| Spoofed answer over http | Wrong promo shown | HTTPS in production; sanitizer limits what an answer can do |
| Malicious answer (huge, deep, odd URLs) | Crash, memory, open a bad URL | Caps, depth limit, URL allowlist, decode with sampling |
| Disk tampering | Bad cache | Re-sanitize and re-check on load |
| Event flooding from a bug | Server load | One error per reason per session, 500-event cap, backoff |

## 10. Observability
**Events.** Wire shape as in §6. All events go through the durable log.
| Event | Placement | When | `target_id` | FR |
|---|---|---|---|---|
| `seen` | `icon` | Icon becomes visible (not on a refresh that keeps it; again after a close) | item id | FR-66 |
| `seen` | `fullscreen` | Container on screen (`promoShown`) | item id | FR-66 |
| `tapped` | `fullscreen` | Install tapped, before the store opens | item id | FR-50 |
| `closed` | `fullscreen` | `promoDismissed`, any reason | item id | FR-67 |
| `error` | — | Once per reason per session, with `reason` | item id or 0 | FR-67 |
| `holdout` *(new)* | — | Once per session when `decision.holdout` is true | 0 | FR-82 |

**Measurement hooks (FR-95).** An internal `MeasurementHook` port gets impression, click and store-open notifications with item and event ids, called after the event is queued and never awaited. No implementation ships now; a test hook proves the order.

**Logs.** One `Logger` port with tag `GDPromo`: Android `Log`, iOS `os_log`, C# `Debug.Log`. Errors and warnings are always logged; details only with `VerboseLogging` (FR-76). The player id appears in logs only when verbose, cut to 8 characters.

**Flags and switches**
| Flag | Where | Effect |
|---|---|---|
| `config.enabled` | answer | Kill switch: closes, hides, pauses sending (FR-48) |
| `show` | answer | Promo on or off |
| `decision.holdout` | answer | Player held out (FR-82) |
| `client.legacy_backend` | answer | Remote rollback to the C# backend next launch (FR-74) |
| `GDPromoSettings.Backend` | build | C# or KMP backend (FR-73) |
| `VerboseLogging` | game | Detailed logs |

**Dashboard metrics** (from events and request fields): icon seen → full-screen open rate, open → install tap rate, errors by reason, hold-out size, and each split by `sdk_version` / `platform` / `host`. Split by backend too if the §6 event fields are accepted.

**Crash readability (spike #10).** Each Android release keeps its R8 mapping file; each iOS release keeps the framework dSYM. Both are attached to the release (Phase 7).

## 11. UI/UX
Unity draws only the icon. The full-screen is native. The layouts follow the existing designs in [`docs/process/02-visualization/`](../../process/02-visualization/): `LofiPromoCountdown`, `LofiPromoReady`, `LofiStore`, `LofiIconLeft` / `LofiIconRight`, and their `Hifi*` versions. The native container must match them; no new visual design is introduced. G3.9 needs the owner's approval of the lo-fi set below.

**Icon (Unity uGUI, FR-33–FR-35).** A round icon (existing `ShapeSprites` mask) loaded from `icon_path`, at the variant's corner, inside the safe area, above game UI. It disappears on the first frame after the state says so.
```
┌──────────────────────────┐      ┌──────────────────────────┐
│ (●)                game  │      │ game                (●)  │
│                          │      │                          │
│   top_left variant       │      │   top_right (control)    │
└──────────────────────────┘      └──────────────────────────┘
```

**Full-screen container, portrait phone, landscape creative (FR-40–FR-43).** Black letterbox, creative scaled to fit and never stretched, two controls only.
```
A. Countdown (close_delay_seconds)          B. Ready
┌──────────────────────────┐                ┌──────────────────────────┐
│ safe area           ( 3 )│ ← countdown,   │ safe area           ( ✕ )│ ← Close, 48dp/44pt
│                          │   not tappable │                          │
│██████████████████████████│                │██████████████████████████│
│█    creative 16:9       █│                │█    creative 16:9       █│
│██████████████████████████│                │██████████████████████████│
│                          │                │                          │
│      [   Install   ]     │ ← works now    │      [   Install   ]     │
└──────────────────────────┘                └──────────────────────────┘
```
```
C. Right-to-left locale (FR-38)             D. iOS store sheet (FR-52)
┌──────────────────────────┐                ┌──────────────────────────┐
│( ✕ )           safe area │ ← Close moves, │ promo stays underneath   │
│██████████████████████████│   the image    │┌────────────────────────┐│
│█  creative (not mirrored)█│   does not     ││ App Store sheet   Done ││
│██████████████████████████│                ││                        ││
│      [   تثبيت   ]       │                │└────────────────────────┘│
└──────────────────────────┘                └──────────────────────────┘
```
**States:**
- *Loading:* no container; it opens only when the creative file is decoded.
- *Error:* the container never opens on a missing creative (FR-63).
- *Landscape device:* the same layout; the portrait creative is pillar-boxed.
- *Rotation:* keeps the countdown (FR-44).

**Accessibility (NFR-16).**
- Close is labeled "Close"; during the countdown it is announced as "Close available in N seconds".
- Install is labeled "Install <name>".
- Targets are ≥ 48 dp / 44 pt; button text follows the system font size; the creative is decorative.

**Editor placeholder (FR-75):** the existing uGUI full-screen in `PromoView`, unchanged.

## 12. Performance budget
| NFR | Budget | How design meets it |
|---|---|---|
| NFR-01 | iOS ≤ 1.5 MB | Thin profile, one static framework, only `:sdk` exported (spike #1) |
| NFR-02 | Android ≤ 300 KB | Pre-shrunk AAR with the needed stdlib parts renamed in (ADR-0007); measured +29–32 KB (spike #2) |
| NFR-03 | ≤ 1 ms avg, ≤ 4 ms worst frame | Core on its own thread; main thread only marshals state (spike #14) |
| NFR-04 | Init ≤ C# + 10 % | Lazy start, cached answer read off main thread (spike #13) |
| NFR-05 | ≤ 2 × creative + 5 MB | Decode sampled to screen size, release on close |

## 13. Alternatives & ADRs
| ADR | Decision | Status |
|---|---|---|
| [0001](adr/0001-layered-kmp-core-thin-dependencies.md) | Layered KMP core, thin dependency set (with amendments) | Accepted |
| [0002](adr/0002-kmp-core-go-no-go.md) | KMP core go with B1; open criteria #1, #4, #5, #7 carried as risks | Accepted |
| [0003](adr/0003-android-container-dialog.md) | Android container: full-screen Dialog on the current Activity | Accepted (audio on focus loss checked on device) |
| [0004](adr/0004-editor-uses-csharp-backend.md) | Unity Editor runs the C# backend, replay stub later | Accepted |
| [0005](adr/0005-bridge-protocol-v1.md) | Bridge protocol v1: typed calls + one message channel | Accepted |
| [0006](adr/0006-build-time-promoted-games.md) | Build-time promoted-games list generates manifests and Info.plist | Accepted |
| [0007](adr/0007-no-edm4u.md) | No EDM4U: pre-shrunk AAR with no dependencies | Accepted |
| [0008](adr/0008-backend-selection-rollback-import.md) | Backend selection, remote rollback, legacy import | Accepted |
| [0009](adr/0009-unity-ios-shell-objc.md) | Unity iOS shell in Objective-C++; Swift facade for native hosts | Accepted |

## 14. Traceability
Every FR/NFR → design element: [traceability-design.md](evidence/3-design/traceability-design.md).

## 15. Rollout & migration
C# backend default; KMP backend opt-in per game; pilot; flip default; remote rollback flag (FR-73, FR-74). Detail pending.

## 16. Future / deferred
Ad SDK and MAX adapters, rewarded/interstitial, GD World, video/playable renderers, consent, attribution, batching events, desktop core for the Editor.
