# Step 3 — Architecture and edge-case flows

Requirement IDs (U-, A-, I-, S-) refer to [01-REQUIREMENTS.md](01-REQUIREMENTS.md). Edge cases are numbered **E-1 … E-57** (catalogue in §12) so step 4 can write one or more tests per case.

---

## 1. Component architecture

```mermaid
flowchart LR
  subgraph Game["Game (C#)"]
    G[Game code]
  end

  subgraph Plugin["Unity plug-in · com.gamedistrict.promo"]
    API["GDPromo<br/>static API"]
    R["GDPromoRunner<br/>MonoBehaviour, DontDestroyOnLoad"]
    P["ResponseParser<br/>→ PromoSettings"]
    VA["VariantAssigner"]
    ST["SessionTracker"]
    Q["EventQueue<br/>events.json"]
    ES["EventSender<br/>coroutine"]
    H["PromoHttp<br/>UnityWebRequest"]
    IC["ImageCache"]
    V["PromoView<br/>uGUI icon + full screen"]
    NB["NativeBridge"]
    KV[("PlayerPrefs<br/>player id, variant")]
  end

  subgraph Android["Android .aar (Java)"]
    AN["GDPromoNative<br/>getInstalledPackages · openStore"]
  end

  subgraph iOS["iOS (Objective-C++)"]
    IN["GDPromoNative.mm<br/>canOpenURL · SKStoreProductViewController"]
  end

  subgraph Server["Server (fake_server.py)"]
    SP["POST /v1/promo"]
    SE["POST /v1/events<br/>dedupe by event_id"]
    SS["GET /static/*.png"]
    SA["/admin<br/>failure modes"]
  end

  G -- "Init · SetLevel" --> API
  API -- "OnPromoOpened · OnPromoClosed" --> G
  API --> R
  R --> P & VA & ST & IC & V & NB
  R -- Track --> Q
  ES --> Q
  VA --> KV
  R --> KV
  R -- "promo request" --> H
  ES -- "one event per POST" --> H
  H --> SP & SE
  IC --> SS
  NB -- JNI --> AN
  NB -- DllImport --> IN
  IN -. "UnitySendMessage<br/>OnStoreSheetClosed" .-> R
```

| Layer | Owns | Never does |
| --- | --- | --- |
| `GDPromo` | Public API, events, level | Network, waiting, throwing |
| `GDPromoRunner` | Fetch loop, settings, item choice, icon/promo state, tracking | Blocking calls on the main thread |
| Core (`ResponseParser`, `VariantAssigner`, `SessionTracker`, `Backoff`) | Pure logic, testable in EditMode | Unity scene access |
| Events (`EventQueue`, `EventSender`) | Durable at-least-once delivery | Drop an event before the server accepts it (except permanent 4xx / cap) |
| `NativeBridge` + native | Installed check, opening the store | Let an exception cross JNI / P-Invoke |
| Server | Decides what to show, settings, experiment | — |

---

## 2. Happy path (sequence)

```mermaid
sequenceDiagram
  autonumber
  participant G as Game
  participant A as GDPromo
  participant R as Runner
  participant N as Native
  participant S as Server
  participant V as PromoView
  participant Q as EventQueue

  G->>A: Init(appKey, url)
  A->>R: GetOrCreate().Configure()
  A-->>G: returns at once
  R->>N: GetInstalledPackages()
  R->>S: POST /v1/promo (app_key, player, installed, level)
  S-->>R: 200 JSON
  R->>R: Parse + sanitize, assign variant
  R->>S: GET icon, GET creative
  G->>A: SetLevel(3)
  R->>V: ShowIcon(position)
  R->>Q: seen (icon)
  V->>R: icon tapped
  R->>V: ShowFullscreen(creative, close_delay)
  R->>Q: seen (fullscreen)
  R-->>G: OnPromoOpened
  alt Install
    V->>R: Install tapped
    R->>Q: tapped
    R->>N: OpenStore(item)
  else Close (after countdown)
    V->>R: Close tapped
    R->>Q: closed
  end
  R-->>G: OnPromoClosed
  Q->>S: POST /v1/events (one by one, retried)
```

---

## 3. Fetch loop and server failures

```mermaid
flowchart TD
  U([Update every frame]) --> URL{serverUrl set?}
  URL -- no --> X([do nothing])
  URL -- yes --> WD{fetching for > 30 s?}
  WD -- yes --> RST[clear fetching flag · E-9] --> DUE
  WD -- no --> DUE{not fetching and now ≥ nextFetchAt?}
  DUE -- no --> EXP
  DUE -- yes --> F[Start Fetch coroutine]
  F --> B{build request ok?}
  B -- "no (native threw) · E-8" --> RETRY
  B -- yes --> POST["POST /v1/promo · 5 s timeout"]
  POST --> CHG{server URL changed meanwhile?}
  CHG -- "yes · E-7" --> DROP([ignore answer])
  CHG -- no --> OK{HTTP 2xx and body ≤ 256 KB?}
  OK -- "timeout · E-1" --> RETRY
  OK -- "down / offline · E-2, E-6" --> RETRY
  OK -- "500 · E-4" --> RETRY
  OK -- "too large · E-5" --> RETRY
  OK -- yes --> PARSE{JSON object and parses?}
  PARSE -- "broken / not an object / empty · E-3" --> RETRY
  PARSE -- yes --> GOOD["reset failures<br/>retry = retry_seconds<br/>next = refresh_seconds<br/>expire = 2 × refresh + 5 s"]
  GOOD --> OPEN{full-screen open?}
  OPEN -- "yes and enabled · E-20" --> PEND[keep as pending, apply on close]
  OPEN -- "no, or enabled:false · E-19" --> APPLY[[ApplySettings]]
  RETRY["failures++<br/>delay = retry × 2^(n−1), max 15 min, ±20 % jitter"] --> NEXT([nextFetchAt = now + delay])
  EXP{last good answer expired? · E-10} -- yes --> CLR[clear settings and item → icon hides]
  EXP -- no --> ICON[[RefreshIcon]]
  CLR --> ICON
```

---

## 4. Applying settings (remote config)

```mermaid
flowchart TD
  A[[ApplySettings]] --> EN{config.enabled?}
  EN -- "false · E-11, E-12" --> OFF["assignment = none<br/>clear item, close promo<br/>event sending paused"]
  EN -- true --> AB[[Resolve variant]]
  AB --> PICK["first item that is valid,<br/>not installed and promotable"]
  PICK --> SH{show and item found?}
  SH -- "show:false · E-13" --> CLEAR[clear item → no icon]
  SH -- "no items / all installed · E-14, E-15" --> CLEAR
  SH -- "iOS item without app_store_id · E-16" --> CLEAR
  SH -- yes --> SAME{same id, icon and creative as ready item?}
  SAME -- "yes · E-17" --> KEEP[keep textures, no reload, no new seen]
  SAME -- no --> LOAD["load icon, then creative<br/>15 s timeout each"]
  LOAD --> IMG{both loaded and 8–4096 px?}
  IMG -- "404 / not image / too big · E-5b" --> CLEAR
  IMG -- "newer load started · E-18" --> STALE([discard result])
  IMG -- yes --> READY[ready item → RefreshIcon]
```

### Parser sanitising (no field can break the plug-in)

```mermaid
flowchart LR
  J[JSON body] --> T{"starts with an opening brace?"}
  T -- no --> R1([reject · E-3])
  T -- yes --> JU["JsonUtility.FromJson<br/>unknown fields ignored · E-21"]
  JU --> CFG{config present?}
  CFG -- "no · E-22" --> DEF[defaults: enabled, level 0, close 3 s, cap 1]
  CFG -- yes --> CL["clamp · E-23<br/>refresh 30 s–24 h · retry 10 s–1 h<br/>close 0–30 s · cap ≤ 100 · level ≥ 0"]
  DEF & CL --> ITEMS["items: keep valid package name,<br/>http(s) icon, a 'still' creative · max 20 · E-24"]
  ITEMS --> EXPR{experiment with id and ≥ 1 variant<br/>of weight > 0, unique name?}
  EXPR -- "no · E-25" --> NONE[no experiment]
  EXPR -- yes --> EXPOK[experiment kept]
```

---

## 5. A/B assignment

```mermaid
flowchart TD
  S[[Resolve experiment, player]] --> N{experiment?}
  N -- "none · E-25" --> NA["experiment_id = '' · variant = ''<br/>icon top right"]
  N -- yes --> ST{stored experiment id = this id<br/>and stored variant still exists?}
  ST -- "yes · E-26" --> KEEP[use stored variant]
  ST -- "new id · E-27" --> H
  ST -- "variant removed · E-28" --> H
  H["bucket = FNV-1a(player:experiment) mod Σweights<br/>weights relative · E-29"] --> SAVE[store id + variant] --> USE[use variant]
  USE & KEEP --> POS{icon_position known?}
  POS -- "unknown · E-30" --> TR[top_right]
  POS -- yes --> OK[that corner]
```

---

## 6. Icon visibility and `seen`

```mermaid
flowchart TD
  R[[RefreshIcon]] --> C1{settings and enabled and show and items?}
  C1 -- no --> HIDE
  C1 -- yes --> C2{icon + creative textures ready?}
  C2 -- no --> HIDE
  C2 -- yes --> C3{full-screen closed?}
  C3 -- no --> HIDE
  C3 -- yes --> C4{"level ≥ icon_after_level? · E-31"}
  C4 -- no --> HIDE
  C4 -- yes --> C5{"shown this session < max_fullscreen_per_session? · E-32"}
  C5 -- no --> HIDE
  C5 -- yes --> SHOW[ShowIcon at variant corner]
  SHOW --> NEW{"was hidden before, or item changed? · E-33"}
  NEW -- yes --> SEEN[track seen · icon]
  NEW -- "no (refresh kept it) · E-34" --> NOSEEN([no event])
  HIDE[hide icon · mark not visible]
```

---

## 7. Full-screen promo lifecycle

```mermaid
stateDiagram-v2
  [*] --> Hidden
  Hidden --> Countdown: icon tapped and ShouldShowIcon<br/>seen(fullscreen) · OnPromoOpened · session count +1
  Countdown --> CloseReady: close_delay_seconds elapsed
  Countdown --> Countdown: Close / Back ignored · E-35
  Countdown --> Hidden: Install (Android / external)<br/>tapped · OnPromoClosed
  CloseReady --> Hidden: Close or Back<br/>closed · OnPromoClosed
  CloseReady --> Hidden: Install (Android / external)<br/>tapped · OnPromoClosed
  Countdown --> StoreSheet: Install on iOS (in-app sheet)<br/>tapped
  CloseReady --> StoreSheet: Install on iOS (in-app sheet)<br/>tapped
  StoreSheet --> Hidden: sheet dismissed (OnStoreSheetClosed)<br/>OnPromoClosed · E-36
  Countdown --> Hidden: enabled:false / answer expired / URL changed · E-19
  CloseReady --> Hidden: enabled:false / answer expired / URL changed · E-19
  Hidden --> [*]
  note right of Hidden
    Pending settings received while open are applied
    right after closing (E-20). A game handler that
    throws does not stop other handlers (E-37).
  end note
```

---

## 8. Sessions

```mermaid
stateDiagram-v2
  [*] --> Session1: app launch · count = 0
  Session1 --> Background: OnApplicationPause(true)<br/>remember time
  Background --> SameSession: back ≤ 30 min · E-38
  Background --> NewSession: back > 30 min<br/>count = 0 · fetch now · E-39
  Background --> SameSession: clock moved backwards · E-40
  SameSession --> Background
  NewSession --> Background
```

---

## 9. Event pipeline

```mermaid
flowchart TD
  T[Track type, item] --> MK["event_id = new GUID<br/>ts = Unix seconds now<br/>experiment_id + variant"]
  MK --> ENQ[append to queue]
  ENQ --> CAP{"> 500 events? · E-41"}
  CAP -- yes --> TRIM[drop oldest]
  CAP -- no --> PER
  TRIM --> PER["write events.json.tmp → rename · E-42"]

  L([Sender loop]) --> W{queue empty, in backoff,<br/>enabled:false or no URL?}
  W -- "yes · E-43" --> WAIT[wait 1 s] --> L
  W -- no --> SEND["POST oldest event · 10 s timeout"]
  SEND --> RES{result}
  RES -- "2xx" --> RM[remove from queue] --> L
  RES -- "4xx except 408/429 · E-44" --> RMW[log and remove] --> L
  RES -- "timeout / offline / 5xx / 408 / 429 · E-45" --> BO["backoff 5 s → 10 min ±20 %<br/>same event_id resent later · E-46"] --> L
  FG([app foreground / Init]) --> RS[RetrySoon: clear backoff]
  BOOT([launch]) --> LD{events.json readable?}
  LD -- "corrupt · E-47" --> EMPTY[start empty]
  LD -- yes --> LOADQ[resume unsent events]
```

---

## 10. Native layer

```mermaid
flowchart TD
  subgraph Android
    A1[getInstalledPackages ctx, names] --> A2{ctx or names null?}
    A2 -- "yes · E-48" --> AE[return empty]
    A2 -- no --> A3["for each: valid name? → getPackageInfo<br/>(&lt;queries&gt; makes it visible on 11+)"]
    A3 -- NameNotFound --> A4[not installed]
    A3 -- "any Throwable · E-49" --> AP[return what was found so far]
    B1[openStore activity, pkg, url] --> B2{"activity null or bad package? · E-50"}
    B2 -- yes --> BF[return false]
    B2 -- no --> B3["runOnUiThread: market://details?id= in Play app"]
    B3 -- "Play missing · E-51" --> B4["open the play.google.com page in a browser"]
    B4 -- fails --> B5[log only]
  end
  subgraph iOS
    I1["canOpenURL gdgameN:// · E-52 needs LSApplicationQueriesSchemes"] --> I2[installed if true]
    I3[OpenAppStore id] --> I4{"id > 0 and StoreKit available?"}
    I4 -- yes --> I5[present SKStoreProductViewController · return 2]
    I5 -- "load fails · E-53" --> I6[dismiss, open apps.apple.com in Safari]
    I5 -- Done --> I7[UnitySendMessage OnStoreSheetClosed]
    I4 -- "no · E-54" --> I6
  end
```

---

## 11. Fake server

```mermaid
flowchart LR
  REQ[request] --> M{mode}
  M -- normal --> N["promo.json re-read<br/>base placeholder → client's host"]
  M -- slow --> SL[sleep 10 s, then answer]
  M -- error500 --> E5[HTTP 500]
  M -- broken_json --> BJ[200 + cut-off JSON]
  M -- missing_images --> MI[icon/creative → 404 URLs]
  M -- show_false --> SF[show: false]
  M -- disabled --> DI[config.enabled: false]
  EV["POST /v1/events"] --> VAL{required fields + known type?}
  VAL -- no --> E400[400]
  VAL -- yes --> DUP{event_id seen?}
  DUP -- yes --> CNT[count duplicate, 200]
  DUP -- no --> LOG[store, 200]
```

---

## 12. Edge-case catalogue

| ID | Edge case | Expected behaviour | Handled in | Req |
| --- | --- | --- | --- | --- |
| E-1 | Server answers after 10 s | 5 s timeout → no promo, retry with backoff, game unaffected | `PromoHttp`, `ScheduleRetry` | U-42 |
| E-2 | Server down / connection refused | Same as E-1 | `PromoHttp` | U-43 |
| E-3 | Broken JSON, non-object, empty body | Rejected, retry | `ResponseParser.TryParse` | U-44 |
| E-4 | HTTP 500 (any non-2xx) | Retry with backoff | `HandleFetchResult` | U-45 |
| E-5 | Body > 256 KB | Treated as failure | `PromoHttp.ToResult` | U-44 |
| E-5b | Icon/creative 404, not an image, > 4096 px | Nothing shown, never half-drawn | `ImageCache`, `LoadItem` | U-46 |
| E-6 | Offline at launch | No promo; recovers on a later retry | fetch loop | U-47 |
| E-7 | `Init` called again with a new URL while a request is in flight | Old answer ignored, new server asked at once | `Configure`, `Fetch` | U-5 |
| E-8 | Native installed-check throws | Request still sent with `installed: []`, or retried | `NativeBridge`, `Fetch` | U-11 |
| E-9 | Fetch coroutine stalls | 30 s watchdog lets a new fetch start | `Update` | U-6 |
| E-10 | Two refreshes fail in a row | Last good answer expires, icon hides | `Update` | U-48 |
| E-11 | `enabled: false` | Nothing shown, events paused, next call at `refresh_seconds` | `ApplySettings`, `EventSender` | U-26 |
| E-12 | `show: true` + `enabled: false` | Off (`enabled` wins) | `WantsPromo` | U-28 |
| E-13 | `show: false` | No icon | `ApplySettings` | U-17 |
| E-14 | No items / empty array | No icon | `ApplySettings` | U-17 |
| E-15 | Every item already installed | No icon | `PickItem` | U-11 |
| E-16 | iOS item without `app_store_id` | Skipped | `NativeBridge.CanPromote` | I-3 |
| E-17 | Refresh returns the same item | Textures kept, no new `seen` | `SameContent` | U-36 |
| E-18 | New answer arrives while pictures still loading | Old load discarded (generation counter) | `LoadItem` | U-25 |
| E-19 | Kill switch / answer expiry / URL change while promo open | Promo closes at once, `OnPromoClosed` fires | `ClearReadyItem` | U-26 |
| E-20 | Other settings change while promo open | Applied after it closes | `_pendingSettings` | U-25 |
| E-21 | Unknown new fields | Ignored | `JsonUtility` | U-27 |
| E-22 | `config` missing / fields missing | Safe defaults | `Sanitize` | U-25 |
| E-23 | Out-of-range numbers (`refresh_seconds: 1`, negative cap) | Clamped / defaulted | `Sanitize` | U-25 |
| E-24 | Invalid item (bad package, no http icon, no `still` creative) | Item skipped, others kept; max 20 | `SanitizeItem` | U-13 |
| E-25 | No experiment / no usable variant | Empty `experiment_id`/`variant`, icon top right | `SanitizeExperiment`, `Assignment.None` | U-28 |
| E-26 | Restart with same experiment | Same variant (stored) | `VariantAssigner` | U-30 |
| E-27 | New experiment id | Player placed again | `VariantAssigner` | U-31 |
| E-28 | Stored variant removed from experiment | Placed again | `VariantAssigner` | U-29 |
| E-29 | Weights not adding to 100 (30/30, 1/3) | Relative weights | `VariantAssigner.Pick` | U-28 |
| E-30 | Unknown `icon_position` | `top_right` | `ParsePosition` | U-15 |
| E-31 | Level below `icon_after_level` (incl. `SetLevel` before `Init`) | No icon until reached | `ShouldShowIcon` | U-16 |
| E-32 | Session cap reached | Icon hides for the rest of the session | `SessionTracker` | U-23 |
| E-33 | Icon re-appears after promo closes, or item changes | New `seen` | `RefreshIcon` | U-36 |
| E-34 | Refresh keeps icon on screen | No new `seen` | `RefreshIcon` | U-36 |
| E-35 | Close/Back tapped during countdown | Ignored | `OnClose`, `CloseAvailable` | U-21 |
| E-36 | iOS store sheet open | Promo stays logically open until sheet dismissed | `OnStoreSheetClosed` | I-3 |
| E-37 | Game's `OnPromoOpened`/`Closed` handler throws | Logged; other handlers and plug-in continue | `GDPromo.Raise` | U-6 |
| E-38 | Background ≤ 30 min | Same session, cap not reset | `SessionTracker` | U-24 |
| E-39 | Background > 30 min | New session, cap reset, fetch now | `SessionTracker`, `OnApplicationPause` | U-24 |
| E-40 | Device clock moved backwards | Treated as short pause | `SessionTracker` | U-24 |
| E-41 | More than 500 queued events | Oldest dropped | `EventQueue` | U-39 |
| E-42 | App killed mid-write | Atomic temp-file rename, queue intact | `FileEventStorage` | U-39 |
| E-43 | No URL yet / disabled / backoff | Sender idles, nothing lost | `EventSender` | U-40 |
| E-44 | Event rejected with 400 | Dropped (would fail forever) | `HttpResult.IsPermanentFailure` | U-41 |
| E-45 | Event send times out / 5xx / offline | Kept, retried with backoff | `EventSender` | U-39 |
| E-46 | Answer lost after server stored the event | Resent with same `event_id`, server dedupes | `EventSender`, server | U-41 |
| E-47 | `events.json` corrupt | Start with an empty queue | `EventQueue.Load` | U-39 |
| E-48 | Native called with null context/list | Empty result | `GDPromoNative` | A-2 |
| E-49 | PackageManager throws | Partial result, no crash | `GDPromoNative` | A-2 |
| E-50 | Bad package name / no activity for store | `false`, no crash | `GDPromoNative.openStore` | A-4 |
| E-51 | Play Store app missing | Browser page | `launchStore` | A-4 |
| E-52 | iOS scheme not whitelisted | `canOpenURL` false → treated as not installed; post-build adds schemes | `IosPostBuild` | I-2 |
| E-53 | App Store sheet fails to load | Dismiss, open Safari page | `GDPromoNative.mm` | I-3 |
| E-54 | No App Store id / StoreKit unavailable (Simulator) | Safari page | `GDPromoNative.mm` | I-3 |
| E-55 | `Init` with empty / non-http URL | Ignored with a warning | `NormalizeUrl` | U-5 |
| E-56 | `Init` called twice with same values | No-op | `Configure` | U-5 |
| E-57 | `Init` never called | Plug-in idle; `SetLevel` still stored | `GDPromo` | U-12 |
