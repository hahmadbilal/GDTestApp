# KMP core for the GDPromo SDK — Software Requirements Specification
**Version:** 1.0 · **Date:** 2026-12-16 · **Author:** Ahmad Bilal · **Status:** Approved ([sign-off](evidence/2-requirements/signoff-srs.md)) · **Traces to:** [01-plan.md](01-plan.md) v0.3 · v0.2–v0.3 applied the owner's answers to Q-1–Q-4; v1.0 adds the four accepted edge-case requirements FR-36–FR-39

## 1. Introduction
**1.1 Purpose.** States what the client SDK must do after its logic moves into a shared KMP core: the behavior it must keep from the current C# plug-in, the new behavior (native full-screen container, disk cache, contract additions), and the extension paths the plan requires. It says *what*, not *how*; class names and module layout belong in `03-design.md`.

**1.2 Scope.** The client SDK used by Unity games on Android and iOS: KMP core, native full-screen container, store launch, installed-app check, Unity facade, bridge and icon button. Out of scope as built features (plan §4): the ad SDK product and MAX adapters, rewarded/interstitial, GD World, video/playable, consent, attribution integrations, the brain and DSP. For those, only the extension points are required here (FR-90 to FR-98).

**1.3 Definitions.**
| Term | Meaning |
|---|---|
| Core | The shared KMP code that holds all client-side business logic |
| Shell | Platform code with no decisions: native container, store launcher, installed check, Unity bridge, Unity icon button |
| Host | The app that embeds the SDK: a Unity game now; a MAX adapter or a native app later |
| Brain | The server that answers promo requests (today `server/fake_server.py`; later the engine in the roadmap) |
| Answer | The JSON body of `POST /v1/promo` |
| Item | One promoted game in the answer |
| Session | Starts at process launch, or on return to foreground after more than 30 minutes in background |
| C# backend | Today's C# implementation, kept as the default until the KMP backend reaches parity |
| `[proposed]` | A concrete requirement I wrote for a vague or new need; needs the approver's confirmation |
| Parity ref | The current requirement (U-/A-/I-) and test (TC-) that pin today's behavior |

**1.4 References.** [01-plan.md](01-plan.md) · [ADR-0001](adr/0001-layered-kmp-core-thin-dependencies.md) · [roadmap](diagrams/roadmap-engine-network.webp) · [KMP assessment](../../../KMP-conversion-assessment.md) · [current requirements](../../process/01-REQUIREMENTS.md) · [current test cases](../../process/04-TEST-CASES.md) · [decision note](../../NOTE.md) · [iOS plan](../../IOS_PLAN.md) · [impact search proof](evidence/2-requirements/)

## 2. Overall description
**2.1 Product perspective.** The client SDK is the center of the roadmap: it connects the brain to supply. Today one C# runtime (2,235 lines incl. UI) does everything, and 2 Java and 2 Objective-C entry points do the installed check and store launch. After this feature, the core decides, the shells render and report, and the Unity package keeps its public API. The same core later backs the ad SDK in MAX and native apps.

**2.2 Actors.**
| Actor | Interest |
|---|---|
| Player | Plays undisturbed; sees an icon, may open a promo, may install a game |
| Game developer (studio) | Integrates with `Init` and `SetLevel`; pauses and resumes the game on callbacks; builds without manual steps |
| Live-ops / campaign manager | Changes config, experiments and the kill switch on the server without a game release |
| Brain (promo server) | Receives requests, returns answers; later decides with rules, ML and bids |
| Events endpoint | Receives events; drops duplicates by `event_id` |
| OS and stores | Google Play, App Store, package visibility, `canOpenURL` |
| Unity engine | Main thread, pause/resume, IL2CPP, Editor Play mode |
| Future: MAX mediation, outside-app developer, MMP (Adjust/AppsFlyer/Singular), consent platform | Use the extension points (FR-90 to FR-98) |

**2.3 Assumptions and dependencies.**
- The `/v1/promo` and `/v1/events` endpoints keep their current shape; additions are backward compatible.
- Ahmad Bilal owns the contract with the current server (`server/fake_server.py`) and agrees the additions (FR-80 to FR-84) in Phase 3; the fake server is updated to match.
- Games keep calling the existing C# API; no game code change is needed to adopt the KMP backend.
- JDK 17 or 21 is installed before any Kotlin build.

**2.4 Constraints.**
- Size budgets: iOS ≤ 1.5 MB, Android ≤ 300 KB after R8 (plan §3).
- `kotlin-stdlib` is the only required runtime dependency (ADR-0001).
- Android 11+ package visibility: only declared packages may be queried; no `QUERY_ALL_PACKAGES`.
- iOS: `canOpenURL` works only for schemes in `LSApplicationQueriesSchemes`, limited to 50; privacy manifest required.
- The player id is never a device or advertising id (today's U-10).
- The Unity package stays shippable at every step: the C# backend remains selectable until the switch-over.

## 3. Use cases
### UC-01 Studio integrates the SDK
- Actor: Game developer · Preconditions: Unity project on a supported version
- Main flow: 1. Add the package. 2. Call `Init(appKey, serverUrl)` and `SetLevel(level)`. 3. Subscribe to `OnPromoOpened` / `OnPromoClosed`. 4. Build Android and iOS without editing Gradle files, manifests or Xcode settings by hand.
- Alternate: select the C# or KMP backend (FR-73). · Exceptions: invalid URL → SDK stays idle, no exception (FR-04).
- Postconditions: the SDK runs; the game's code is unchanged from today's integration.

### UC-02 Player reaches the level and sees the icon
- Actor: Player · Preconditions: SDK initialized, answer received with a promotable item
- Main flow: 1. Game calls `SetLevel(n)` with n ≥ `icon_after_level`. 2. Core decides the icon is eligible. 3. Unity shows the round icon at the variant's position. 4. One `seen`(icon) event is recorded.
- Alternate: level below threshold → no icon until it is reached. · Exceptions: images fail → no icon, `error` event `missing_images`.

### UC-03 Player opens the full-screen promo
- Actor: Player · Preconditions: icon visible, session cap not reached
- Main flow: 1. Player taps the icon. 2. Native container shows the creative full screen. 3. `OnPromoOpened` fires once on the Unity main thread. 4. `seen`(fullscreen) recorded. 5. Close appears after `close_delay_seconds` with a countdown.
- Alternate: Android back during countdown is ignored; after it, back closes. · Exceptions: kill switch arrives while open → container closes (FR-48).

### UC-04 Player installs the promoted game
- Main flow: 1. Player taps Install. 2. `tapped` recorded. 3. Store opens (Android: Play app, else web; iOS: in-app App Store sheet, else App Store URL). 4. Promo closes; on iOS it stays open until the sheet is dismissed.
- Exceptions: store cannot open → promo closes, no crash.

### UC-05 Player closes the promo
- Main flow: Close (or back after the delay) → container dismissed → `closed` recorded → `OnPromoClosed` fires once → pending settings applied → icon may return (new `seen`).

### UC-06 Live-ops changes config or pulls the kill switch
- Actor: Live-ops · Main flow: 1. Edit config on the server. 2. Next refresh delivers it. 3. Core applies it; while a promo is open only `enabled:false` takes effect at once, other changes wait until close.
- Postconditions: no game release needed.

### UC-07 Server misbehaves
- Actor: Brain · Flows: slow, down, broken JSON, HTTP 5xx, missing pictures, offline at launch → game keeps running; the cached promo is shown if one is available (FR-61, FR-62), otherwise no promo; one `error` event per reason per session; retry with backoff. When the network is back, the next fetch replaces the cache and a kill switch takes effect at once.

### UC-08 Events are delivered
- Main flow: event recorded → persisted → sent → removed only after the server accepts it. Alternate: offline → kept and resent later with the same `event_id`. Exception: permanent 4xx → dropped.

### UC-09 Player upgrades from a C# backend build
- Main flow: first launch of the KMP backend imports the player id, experiment assignment and queued events written by the C# backend (FR-70, FR-71). Postconditions: same player id, same variant, no lost or duplicated events.

### UC-10 Developer runs in the Unity Editor
- Main flow: Play mode with no native layer → defined stub behavior (FR-75); no exceptions.

### UC-11 Future host loads and shows an ad (extension path)
- Actor: MAX adapter or native app (later feature) · Main flow: host calls the core's load for a placement → ready or failed → host calls show → native container → callbacks. Required now only as the API shape and a test double (FR-90, FR-91).

## 4. Functional requirements
Written once, platform-neutral; each must hold on Unity-Android and Unity-iOS and, later, standalone SDKs. "Parity" means the behavior must match the current C# backend as pinned by the listed tests.

### 4.1 Public API and lifecycle
| ID | Requirement | Pri | Acceptance criteria (Given/When/Then) | Traces to |
|---|---|---|---|---|
| FR-01 | The SDK shall keep the game-facing C# API: `Init(string, string)`, `SetLevel(int)`, `Level`, `IsPromoOpen`, `VerboseLogging`, `OnPromoOpened`, `OnPromoClosed`, with the same names and signatures. | Must | Given a game compiled against v0.1, when it is rebuilt against the new package, then it compiles and runs without code changes. | Plan G2-API · U-1–U-7 |
| FR-02 | Every game-facing call shall return without waiting on network, disk or native UI. | Must | Given a server that answers after 3 s, when `Init` and `SetLevel` are called, then each returns in < 100 ms and frames keep advancing. | U-6 · TC-PM-02 |
| FR-03 | No game-facing call or callback shall let an exception escape into game code. | Must | Given any failure inside the SDK, when the game calls the API, then no exception reaches the caller; given a throwing `OnPromoOpened` handler, then other handlers still run. | U-6 · TC-EM-29 |
| FR-04 | `Init` shall accept only http/https URLs, trimming spaces and a trailing `/`; any other value leaves the SDK idle. | Must | Given `ftp://x`, `""`, `null` or `not a url`, when `Init` is called, then no request is sent and nothing throws. | U-5 · TC-EM-27, TC-PM-30 |
| FR-05 | Calling `Init` again with the same values shall do nothing; with a new URL it shall ask the new server and ignore answers from the old one. | Must | Given `Init(k,u1)` then `Init(k,u2)`, then the next request goes to u2 and a late answer from u1 is discarded. | U-5 · TC-PM-29 |
| FR-06 | `SetLevel` before `Init` shall store the level and use it once initialized. | Must | Given `SetLevel(4)` then `Init`, then the first request carries `level: 4`. | U-12 · TC-EM-30 |
| FR-07 | `OnPromoOpened` and `OnPromoClosed` shall be raised exactly once per open/close, on the Unity main thread. | Must | Given a promo opens and closes, then each event fires once, and the handler runs on the main thread (assert thread id). | U-3, U-4 · TC-PM-14, TC-PM-15 |

### 4.2 Asking the server
| ID | Requirement | Pri | Acceptance criteria | Traces to |
|---|---|---|---|---|
| FR-10 | The SDK shall send `POST {server}/v1/promo` on `Init`, then every `refresh_seconds`. | Must | Given `refresh_seconds: 60`, then requests are sent at init and about every 60 s (virtual time). | U-8 · TC-PM-01 |
| FR-11 | The request shall carry `app_key`, `player`, `installed`, `level` (parity) plus the additions in FR-80. | Must | Given init with key `k`, then the body has the four fields with correct values. | U-9 · TC-PM-01 |
| FR-12 | `player` shall be a random UUID created on first launch and kept across launches; never a device or advertising id. | Must | Given the SDK is restarted, then `player` is unchanged; it matches the UUID format. | U-10 · TC-PM-28 |
| FR-13 | `installed` shall list which promotable packages are installed, from a per-game build-time list (not hard-coded in the SDK). | Must | Given `com.example.game1` is installed and in the game's list, then `installed` contains it; a package not in the list is never queried. | U-11, A-2, A-3 · TC-PM-12, TC-MAN-01 |
| FR-14 | A promo request shall time out after 5 s total (connect + read), measured by the core. | Must | Given a server that answers after 10 s, then the request is abandoned at 5 s ± 0.5 s and counts as `timeout`. | U-42 · TC-PM-03 |
| FR-15 | A response body larger than 256 KB shall be rejected as `bad_answer`. | Must | Given a 300 KB body, then the answer is rejected and no promo shows. | Impact §16 (`MaxBodyBytes`) |
| FR-16 | If a fetch has not finished 30 s after it started, the SDK shall start a new one and ignore the late answer of the old one. | Must | Given the first answer is held 3 s and the watchdog is set to 1 s, then a new fetch starts and the late answer starts no extra fetch. | TC-PM-31 |

### 4.3 Reading the answer (parity: same clamps and defaults)
| ID | Requirement | Pri | Acceptance criteria | Traces to |
|---|---|---|---|---|
| FR-20 | Bodies that are empty, not a JSON object, cut off, or HTML shall be rejected as `bad_answer`. | Must | Given each of `""`, `[]`, `null`, cut-off JSON, HTML, then rejected. | U-44 · TC-EM-03 |
| FR-21 | Unknown fields at any level shall be ignored. | Must | Given extra top-level and nested fields, then parsing succeeds and values are unchanged. | U-27 · TC-EM-02 |
| FR-22 | Missing values shall default to: `enabled` true, `icon_after_level` 0, `close_delay_seconds` 3, `max_fullscreen_per_session` 1, `refresh_seconds` 300, `retry_seconds` 60. | Must | Given an answer with no `config` and no timing fields, then these defaults apply. | U-25 · TC-EM-05 |
| FR-23 | Values shall be clamped: `refresh_seconds` 30–86400, `retry_seconds` 10–3600, `icon_after_level` ≥ 0, `close_delay_seconds` ≤ 30 (negative/NaN → 3), `max_fullscreen_per_session` ≤ 100 (negative → 1). | Must | Given `refresh_seconds: 1` and a cap of 10 000, then 30 and 100 are used. | U-25 · TC-EM-06 |
| FR-24 | An item shall be dropped unless it has a valid package name, an http(s) `icon_url` ≤ 2048 chars, and at least one creative of kind `still` (or no kind) with an http(s) URL; `store_url` is kept only if it starts with `https://play.google.com/`; `app_store_id` ≤ 0 or missing → 0. | Must | Given items with a bad package, no icon, only a video creative, `http://evil/x` store URL, then the first three are dropped and the fourth keeps no store URL. | U-13 · TC-EM-07, TC-EM-12 |
| FR-25 | At most 20 valid items shall be kept, in answer order. | Must | Given 25 valid items, then the first 20 remain in order. | TC-EM-08 |
| FR-26 | A package name is valid when it has ≥ 2 dot-separated parts, each starting with an ASCII letter and containing only letters, digits or `_`, total ≤ 255 chars. The same rule applies everywhere a package name is checked. | Must | Given `com.example.game2` → valid; `com..x`, `1com.x`, `com`, `com.ex-ample` → invalid. | TC-EM-07, TC-JV-01, TC-JV-02 |
| FR-27 | `show: true` with `enabled: false` shall mean off. | Must | Given that answer, then no promo is eligible. | U-28 · TC-EM-04 |
| FR-28 | Unknown `icon_position` values shall fall back to `top_right`. | Must | Given `"middle"`, then top-right. | U-15 · TC-EM-11 |

### 4.4 Eligibility and selection
| ID | Requirement | Pri | Acceptance criteria | Traces to |
|---|---|---|---|---|
| FR-30 | The icon shall be eligible only when: enabled, `show` true, the session cap is not reached, level ≥ `icon_after_level`, a valid answer is current, its images are loaded, and at least one item is not installed. | Must | Given each condition false in turn, then no icon. | U-16, U-17 · TC-PM-09 to TC-PM-12, TC-PM-18 |
| FR-31 | The item shown shall be the first item in answer order that is not installed. | Must | Given items A (installed) and B, then B is shown. | TC-PM-12 |
| FR-32 | When the server sends a decision for this player (contract fields, FR-82), the SDK shall follow it instead of its own variant and item choice. | Should | Given an answer with a server-chosen variant, then the server's variant is used and stored. | Plan §1 client vs server |
| FR-36 | Right before the icon is shown, and again right before the full-screen promo opens, the SDK shall re-check whether the item's game is installed; if it now is, the next eligible item is used, or nothing. | Must | Given item B shown, when B is installed while the game runs and the player taps the icon, then B's promo does not open and the next non-installed item (or no icon) is used. | Edge-case walk (owner accepted 2026-12-16) |
| FR-37 | An item whose package (Android) or App Store id/scheme (iOS) is the host app's own shall be skipped. | Must | Given the host `com.example.game2` and an item for `com.example.game2`, then that item is never shown. | Edge-case walk (owner accepted 2026-12-16) |

### 4.5 Icon (Unity button)
| ID | Requirement | Pri | Acceptance criteria | Traces to |
|---|---|---|---|---|
| FR-33 | The host shall render the round icon from a local image file supplied by the core, at the position the core gives, inside the safe area, above game UI. | Must | Given an eligible icon with position `top_left`, then the icon appears top-left inside the safe area. | U-14, U-15 · TC-PM-13 |
| FR-34 | Tapping the icon shall be reported to the core, which decides whether to open the full-screen promo. | Must | Given an eligible icon, when tapped, then the full-screen promo opens. | U-18 · TC-PM-14 |
| FR-35 | The icon shall disappear as soon as it stops being eligible. | Must | Given a visible icon, when the kill switch or `show:false` arrives, then it is removed by the next frame after the answer is applied. | U-17 · TC-PM-10, TC-PM-11 |

### 4.6 Native full-screen container
| ID | Requirement | Pri | Acceptance criteria | Traces to |
|---|---|---|---|---|
| FR-40 | The full-screen promo shall be shown by a native container (Android, iOS) over the game, blocking touches to the game while open. | Must | Given the icon is tapped, then a native view covers the screen and taps do not reach the game. | Plan §4 · U-18 |
| FR-41 | The container shall show the creative whole, scaled to fit without stretching (landscape creative on a portrait screen is letter-boxed). | Must | Given a 16:9 creative on a portrait phone, then the full image is visible with its aspect ratio intact. | U-19 |
| FR-42 | The container shall draw only a Close control and one Install button over the creative. | Must | Visual check against the hi-fi layout. | U-20 |
| FR-43 | Close shall appear after `close_delay_seconds`, with a countdown until then; Close and back are ignored before that. | Must | Given `close_delay_seconds: 2`, then Close does nothing at 1 s and closes at 2 s. | U-21 · TC-PM-15, TC-MAN-05 |
| FR-44 | The container shall respect safe areas and both orientations, and survive configuration changes (rotation, multi-window, dark mode) without closing or reopening. | Must | Given a rotation while open, then the promo stays open, countdown continues, no second `seen`. | Edge cases (lifecycle) |
| FR-38 | In right-to-left locales the container shall mirror the positions of Close and Install; the creative itself is not mirrored. | Must | Given an Arabic or Hebrew device locale, then Close is on the opposite side to the left-to-right layout and the image is unchanged. | Edge-case walk (owner accepted 2026-12-16) |
| FR-39 | iOS: the container shall be presented from the top-most view controller; if a view controller is being presented or dismissed at that moment, the promo shall not open (no `seen`, no count) and the icon stays. | Must | Given another view controller on screen, then the promo appears above it; given one being dismissed, then nothing opens and the icon remains. | Edge-case walk (owner accepted 2026-12-16) |
| FR-45 | If the app goes to background (no longer visible) while the full-screen promo is open, the promo shall be closed at once: `closed` recorded, `OnPromoClosed` raised once (delivered when Unity resumes), container dismissed so the player returns to the game, not to the promo. Losing focus without leaving the screen (notification shade, system dialog) does not close it, and neither does backgrounding caused by the SDK's own store launch, which follows FR-50–FR-52. | Must | Given an open promo, when the player presses Home and returns after 5 s, then the game is shown, one `closed` event, one `OnPromoClosed`; given the notification shade is pulled down, then the promo stays open. | Owner decision 2026-12-16 (Q-3) |
| FR-46 | The SDK shall document, per platform, when `OnPromoOpened` fires relative to the container appearing and whether Unity is paused (decided in Phase 3 with the Activity vs overlay choice). | Must | Integration guide states it; device test confirms it. | Plan risk |
| FR-47 | At most `max_fullscreen_per_session` full-screen promos shall open per session. | Must | Given cap 1, when one promo has been opened and closed, then the icon is gone for the session. | U-23 · TC-PM-18 |

### 4.7 Store and installed check
| ID | Requirement | Pri | Acceptance criteria | Traces to |
|---|---|---|---|---|
| FR-50 | Install shall record `tapped`, then open the store page for the item. | Must | Given Install, then `tapped` is queued and the store launcher is asked for that item. | U-22, U-37 · TC-PM-16 |
| FR-51 | Android: open the Play app (`market://`), else the web page built from `store_url` if it is a Play https URL, else the standard Play web URL for the package. | Must | Given no Play app, then the browser opens `https://play.google.com/store/apps/details?id=<pkg>`. | A-4 · TC-JV-03, TC-MAN-02 |
| FR-52 | iOS: open the in-app App Store sheet for `app_store_id`; if it is 0 or the sheet fails to load, open the App Store URL; the promo stays open until the sheet is dismissed. | Must | Given a sheet, then the promo closes only after Done. | I-3 · TC-PM-17, TC-MAN-07 |
| FR-53 | The store launcher shall report whether the store actually opened; failure closes the promo without a crash. | Must | Given an invalid package, then the result is "failed", the promo closes, no exception. | Assessment §4.3 · TC-JV-05 |
| FR-54 | The installed check shall query only packages (Android) or schemes (iOS) from the game's build-time list, and the build shall generate the matching `<queries>` and `LSApplicationQueriesSchemes` entries (max 50 schemes, build fails above that). | Must | Given a list of 3 games, then the merged manifest has 3 `<queries>` packages and Info.plist 3 schemes; given 51 schemes, then the build fails with a clear message. | A-3, I-2 · Impact §9, §19 |

### 4.8 Session, A/B and caps
| ID | Requirement | Pri | Acceptance criteria | Traces to |
|---|---|---|---|---|
| FR-55 | A new session shall start at launch and on return to foreground after > 30 min in background; the clock going backwards shall not start one; a new session resets the full-screen count and error de-duplication and triggers a fetch. | Must | Background 29 min → same session; 31 min → new session, cap reset, new request. | U-24 · TC-EM-19–21, TC-PM-19 |
| FR-56 | Each player shall be placed in one variant by FNV-1a (64-bit) over `"<player>:<experiment id>"` against relative weights, giving the same result as the C# backend for the same inputs. | Must | Golden vectors from the C# implementation match bit-for-bit; 20 000 ids split within ±2 % of weights. | U-29 · TC-EM-18 |
| FR-57 | The assignment shall be stored per experiment and kept across restarts and weight edits; a new experiment id places again; a stored variant that no longer exists is replaced. | Must | Per TC-EM-14 to TC-EM-17. | U-30, U-31 |
| FR-58 | Variants with weight ≤ 0, empty names or duplicate names shall be dropped; an experiment with none left is no experiment. | Must | Per TC-EM-09, TC-EM-10. | U-28 |

### 4.9 Kill switch, settings and failures
| ID | Requirement | Pri | Acceptance criteria | Traces to |
|---|---|---|---|---|
| FR-48 | `enabled: false` shall close an open promo at once, hide the icon, and pause event sending until enabled again. | Must | Promo open, answer with `enabled:false` → container closes, `OnPromoClosed` once; queued events not sent. | U-26 · TC-PM-11, TC-PM-22 |
| FR-49 | Any other setting change that arrives while the promo is open shall be applied after it closes. | Must | Per TC-PM-23. | U-25 |
| FR-60 | A failed fetch (timeout, offline, HTTP error, bad answer) shall show no new promo and retry after `retry_seconds × 2^(failures−1)`, capped at 900 s, with ±20 % jitter. | Must | Delays grow and are capped; each within ±20 % of nominal. | U-48 · TC-EM-22, TC-PM-03–08 |
| FR-61 | When a fetch fails, the SDK shall keep using the last good answer it has (in memory or on disk) instead of hiding the promo, as long as that answer is younger than the cache maximum age of 7 days. A newer good answer always replaces it, and an answer with `enabled: false` hides everything at once (FR-48). This replaces v0.1's rule that hid the promo after `2 × refresh_seconds + 5 s` without a new answer. | Must | Good answer, then server down for 3 refreshes → icon still shown; server back with `enabled:false` → icon hidden on that answer; answer older than the maximum age → no promo. | Owner decisions 2026-12-16 (Q-3, 7 days confirmed) · changes U-48 / TC-MAN-04 |
| FR-62 | The last good answer and its images shall be kept on disk. At launch, if a cached answer and all its images are available (and younger than 7 days, FR-61), the SDK shall use it straight away, then fetch the latest answer as soon as the network allows and apply it on the next opportunity (at once for the kill switch; after close if a promo is open, per FR-49). | Must | Good answer cached, app killed, relaunched offline → icon shows when eligible; network returns with changed settings → new settings applied after the next fetch; with `enabled:false` → icon hidden, open promo closed. | Owner decision 2026-12-16 (Q-3) · NOTE.md known gap |
| FR-63 | Image downloads shall time out after 15 s; images ≤ 8 px or > 4096 px in either dimension, or that fail to decode, count as missing; missing images make the item unshowable and record `missing_images`. | Must | Given a 404 icon, then no icon and one `error` event with the item id. | U-46 · TC-PM-07, TC-PM-35 |
| FR-64 | The image cache shall be capped at 20 MB and evict least recently used files; cached files shall be validated before use; images of the cached answer are evicted last. | Must | Given a full cache, when a new image is stored, then the oldest unused file is removed; a corrupt file is re-downloaded. | Owner decision 2026-12-16 (Q-3) |

### 4.10 Events
| ID | Requirement | Pri | Acceptance criteria | Traces to |
|---|---|---|---|---|
| FR-65 | Events shall be sent to `POST {server}/v1/events` with `app_key`, `player`, `type`, `target_id`, `experiment_id`, `variant`, `event_id`, `ts` (parity), plus `reason` for `error`. | Must | Every event has all fields; `event_id` unique; `ts` within 5 s of creation, in Unix seconds. | U-34, U-35 · TC-PM-27 |
| FR-66 | `seen` once per appearance of the icon or full-screen; a refresh that keeps the icon is not a new `seen`; the icon reappearing after a close is. | Must | Per TC-PM-20, TC-PM-21. | U-36 |
| FR-67 | `tapped` on Install, `closed` on close, `error` with reason (`timeout`, `offline`, `http_<status>`, `bad_answer`, `missing_images`, `no_request`) at most once per reason per session. | Must | Per TC-EM-31–36, TC-PM-32–37. | U-37, U-38, U-54 |
| FR-68 | Events shall be stored durably before sending, up to 500 (oldest dropped), and survive crashes at any point of a write: a crash during a write loses at most the event being written. | Must | Kill the process between temp write and replace → on restart all previously stored events are present. | U-39 · Assessment §4.1 |
| FR-69 | An event shall be removed only after the server accepts it (2xx); 400/404/422 and other 4xx except 408/429 drop it; others retry with backoff from 5 s to 600 s; a resend keeps its `event_id`. | Must | Per TC-EM-28, TC-PM-24–26. | U-40, U-41 |
| FR-69a | Storing and sending events shall not run on the main thread, and shall batch writes (no full-queue rewrite on the main thread per event). | Must | Main-thread time per event < 0.5 ms on the reference device (NFR-03). | Assessment §4.2 |

### 4.11 Migration, backends and tooling
| ID | Requirement | Pri | Acceptance criteria | Traces to |
|---|---|---|---|---|
| FR-70 | On first run, the KMP backend shall import the C# backend's player id (`gdpromo.player_id`) and assignment (`gdpromo.experiment_id`, `gdpromo.variant`). | Must | Given values written by v0.1, when the KMP backend starts, then requests use the same player id and events the same variant. | Impact §10 |
| FR-71 | On first run, the KMP backend shall import queued events from `<persistentDataPath>/gdpromo/events.json` (and `.tmp`), send them with their original `event_id`, and not import them twice. | Must | Given 3 queued v0.1 events, then 3 events with the same ids reach the server once. | Impact §11 |
| FR-72 | Switching between the C# and KMP backends, in either direction and any number of times, shall never lose or change the player id; the A/B assignment is kept as well. | Must | KMP backend used, then C# selected, then KMP again → the same `player` in every request and the same variant in every event. | Owner decision 2026-12-16 (Q-3) |
| FR-73 | The game or the build shall be able to select the C# or KMP backend; the default is C# until the switch-over milestone. | Must | Given the setting, then the selected backend runs; only one runs at a time. | Plan §4 |
| FR-74 | A remote rollback shall be possible: a server flag in the answer makes the next launch use the C# backend; removing it returns to the KMP backend on the following launch. The player id is kept (FR-72). | Must | Given the flag, then the next launch uses the C# backend with the same player id; flag removed → KMP backend on the launch after. | Owner decision 2026-12-16 (Q-3) · G7 kill switch |
| FR-75 | In the Unity Editor (no native layer) the SDK shall run against a stub that replays recorded core messages or a live desktop core (decided in Phase 3), show the icon with uGUI and a placeholder full-screen, and never throw. | Must | Play mode with no device: icon appears for the sample server, tap shows the placeholder, callbacks fire. | Assessment §6.1, UC-10 |
| FR-76 | The SDK shall log through one switch (`VerboseLogging`): errors always, details only when verbose. | Should | Given verbose off, then only errors are logged. | U-7 |

### 4.12 Contract additions (agreed by the contract owner, Ahmad Bilal, in Phase 3)
| ID | Requirement | Pri | Acceptance criteria | Traces to |
|---|---|---|---|---|
| FR-80 | Requests shall add `sdk_version`, `platform` (`android`/`ios`), `host` (`unity`, later `max`, `native`), and `capabilities` (formats and creative types the client can render). | Must | Request body contains the four fields; server ignoring them changes nothing. | Plan §6.2 · ANSWERS.md §2 |
| FR-81 | Answers may carry a `schema_version`; the client shall accept versions it knows and treat a higher major version as no promo, without errors beyond one `bad_answer` event. | Must | Given `schema_version: 2` on a v1 client → no promo, one `bad_answer`. | Edge: old schema |
| FR-82 | Answers may carry a server decision (`variant`, `holdout`) per player; `holdout: true` shall mean no promo is shown and a `holdout` event is recorded once per session. | Must | Given `holdout: true`, then no icon, one `holdout` event per session. | Owner decision 2026-12-16 (Q-3) · roadmap 10 % hold-out |
| FR-83 | No separate tracking-URL fields are added: the SDK shall use the URLs the answer already provides for each item as given (icon, creative, store), and click-outs go through the item's store URL. | Must | Given an item, then only its provided URLs are requested; Install opens its store URL per FR-51/FR-52. | Owner decision 2026-12-16 (Q-3, reading confirmed) |
| FR-84 | Unknown formats or creative types in an answer shall be skipped, and the rest used. | Must | Given an item with only a `video` creative and one with `still`, then the `still` item is shown. | Plan §6.2 |

### 4.13 Extension paths (interfaces now, built later)
| ID | Requirement | Pri | Acceptance criteria | Traces to |
|---|---|---|---|---|
| FR-90 | The core's public API shall offer load → show for a placement, usable without Unity. | Must | A test host (no Unity) loads and shows through the API and gets ready/failed/opened/closed callbacks. | Plan §6.2 hosts |
| FR-91 | Adding an ad format shall not require changing existing formats or the engine's public behavior. | Must | A test format added in tests only registers and runs; existing tests unchanged. | Plan §6.2 formats |
| FR-92 | Adding a creative renderer (e.g. video) shall not require changing the core. | Must | A test renderer registered in a shell test is chosen for its creative type. | Plan §6.2 creatives |
| FR-93 | Every signal and identifier that leaves the device shall pass a consent check; with no consent provider registered, only today's data (`player`, `installed`, `level`) is sent. | Must | A test consent provider that denies → request has no fields beyond today's; one that allows → test signal included. | Plan §6.2 consent |
| FR-94 | Signal providers shall be pluggable and limited to declared keys. | Should | A test provider adds `session_count`; an undeclared key is dropped. | Plan §6.2 signals |
| FR-95 | Measurement hooks shall receive impression, click and store-open notifications with item and event ids, without blocking. | Should | A test hook receives all three for one flow, in order, with the same ids. | Plan §6.2 measurement |
| FR-96 | New event types shall be added without changing the queue or sender. | Should | A test event type is queued and sent by the existing pipeline. | Plan §6.2 events |

## 5. Non-functional requirements
| ID | Category | Requirement (with number) | How verified |
|---|---|---|---|
| NFR-01 | Size, iOS | Thinned install size of the sample app grows ≤ 1.5 MB (stretch ≤ 1.0 MB), arm64 | App Thinning Size Report, with vs without |
| NFR-02 | Size, Android | Release APK grows ≤ 300 KB after R8 (stretch ≤ 150 KB) | APK diff with vs without, sample + one real game |
| NFR-03 | Main thread | Game-facing calls return in < 100 ms (parity); SDK main-thread work ≤ 1 ms per frame on average and ≤ 4 ms worst frame (confirmed 2026-12-16) on the reference device | Unity Profiler capture, 5 min session with failures |
| NFR-04 | Init time | `Init` to first request sent ≤ current C# value + 10 % (baseline TBD, open question) | Device measurement, 10 cold starts each |
| NFR-05 | Memory | Peak SDK memory with a full-screen promo open ≤ 2 × decoded creative size + 5 MB (confirmed 2026-12-16) | Android Studio / Instruments memory capture |
| NFR-06 | Network | One promo request per refresh; request ≤ 2 KB; answer cap 256 KB; one image download per URL per cache lifetime | Proxy capture over 30 min |
| NFR-07 | Dependencies | Only `kotlin-stdlib` at runtime on Android; one static Kotlin framework on iOS; no AndroidX | Gradle dependency report; `otool -L` / link map |
| NFR-08 | Compatibility, Unity | Supported Unity versions: **2022.3.62f2** (oldest) and **6000.3.6f1**; the sample project's 6000.6.11f1 stays in the build matrix as the development version. IL2CPP with Medium and High stripping works on each | Build matrix (Android + iOS per version) + device smoke test |
| NFR-09 | Compatibility, Android | **minSdk 25 (Android 7.1)**; compileSdk latest; Java 11 bytecode; the AAR builds and runs in each Unity version's Gradle/AGP (Unity 2022.3's older toolchain included); works with R8 full mode | Build + device runs on API 25 and the newest API |
| NFR-10 | Compatibility, iOS | Min iOS **12.0** for Unity 2022.3.62f2 games and **15.0** for Unity 6000.3.6f1 games, so the iOS framework and Swift facade must run on **iOS 12.0**; arm64 device + arm64/x86_64 simulator | Simulator + device runs on the oldest available iOS and the newest |
| NFR-11 | Stability | Zero SDK crashes and ANRs in the device test pass; crash/ANR rate no higher than C# backend in pilot | Test report; pilot dashboards |
| NFR-12 | Offline | Every failure mode in UC-07 ends with the cached promo (FR-61, FR-62) or no promo, and no frame drops > NFR-03 | TC-PM-02–08 equivalents + profiler |
| NFR-13 | Privacy | No device or advertising id collected; privacy manifest lists every API with a required reason; Play Data safety entries unchanged except as documented | Manifest review, code search |
| NFR-14 | Backward compatibility | v0.1 game code compiles unchanged; events from v0.1 accepted by the same server | Sample compiled against old API; server test |
| NFR-15 | Parity | 100 % of the conformance fixtures and scenarios derived from the 138 current tests pass on common, Android and iOS | Conformance runs (`run_proof.py`) |
| NFR-16 | Accessibility | Close and Install have accessibility labels; touch targets ≥ 48 dp / 44 pt; text scales with system font size | TalkBack/VoiceOver check |
| NFR-17 | Build | No manual Gradle, manifest or Xcode edits for the game; Android and iOS builds succeed from a clean Unity project | Clean-project build log |

## 6. Impact analysis
Backed by [impact search proof](evidence/2-requirements/) (24 searches over the Unity package, sample game, Android library, iOS plug-in, server and docs at commit `0fcc59e`).
| Existing flow / API / module | Change | Risk | Regression test |
|---|---|---|---|
| Public API `GDPromo` (7 members; used by `SampleGame.cs` lines 39–115) | Signatures kept; body calls the selected backend | M | FR-01 compile test; TC-PM-01, TC-PM-14 on KMP backend |
| `GDPromoRunner` (569 lines: fetch, watchdog, expiry, kill switch, pick, events) | Logic moves to the core; C# keeps a thin presenter for the icon and the C# backend until switch-over | H | All TC-PM scenarios as commonTest + Unity smoke on both backends |
| `ResponseParser`, `Model/*` (clamps, defaults, item rules) | Ported to the core with identical rules | H | TC-EM-01–12 as shared fixtures; differential run C# vs KMP |
| `VariantAssigner` (FNV-1a, PlayerPrefs keys) | Ported; golden vectors; keys imported | H | TC-EM-13–18 + golden vectors; FR-70 import test |
| `SessionTracker`, `Backoff`, `Clock` | Ported | M | TC-EM-19–22 in virtual time |
| `EventQueue` (non-atomic replace, main-thread rewrite) | Rewritten: atomic, off main thread, batched writes; v0.1 file imported | H | TC-EM-23–26 + crash-during-write test + FR-71 import |
| `EventSender` (one request per event, 5–600 s backoff) | Ported; batching is a later option, same server contract | M | TC-PM-24–27 |
| `PromoHttp` (UnityWebRequest, 256 KB cap) | Replaced by platform HTTP in the core; total timeout enforced in common code | M | FR-14, FR-15 tests on both platforms |
| `ImageCache` (in-memory textures) | Disk cache in the core (20 MB, LRU); native decode; Unity loads icon from file | M | TC-PM-07, TC-PM-35; FR-63, FR-64 tests |
| Last-good-answer expiry (`GDPromoRunner.cs:321`, 2 × refresh + timeout; TC-MAN-04) | **Behavior change:** the cached answer keeps showing through failures until replaced or older than the maximum age (FR-61, FR-62) | M | New scenarios: failures keep cached promo; kill switch after recovery; max age reached |
| Promo open when the app goes to background (today it stays open) | **Behavior change:** closes at once (FR-45) | M | Device test: Home with promo open → game on return, one `closed` |
| `PromoView` full-screen (uGUI, sort order 30000, safe area, EventSystem creation) | Replaced by native container on device; kept as Editor placeholder | H | FR-40–FR-46 device tests; TC-MAN-05 |
| `PromoView` icon | Stays uGUI; driven by core state | L | TC-PM-09, TC-PM-13, TC-PM-20/21 |
| `NativeBridge` (2 `AndroidJavaClass` calls, 2 `DllImport`, hard-coded 4 games) | Replaced by the KMP bridge; game list moves to build-time config | H | FR-13, FR-54 tests; TC-MAN-01, TC-MAN-07 |
| `GDPromoNative.java` (`getInstalledPackages`, `openStore`) + hard-coded `<queries>` | Moves into the Android shell; queries generated | M | TC-JV-01–05 ported; merged-manifest check |
| `GDPromoNative.mm` (`canOpenURL`, store sheet, `UnitySendMessage` callback) | Store sheet moves to the Swift shell; callback via the new bridge | H | TC-PM-17 equivalent; TC-MAN-07 on a real iPhone |
| `IosPostBuild.cs` (`LSApplicationQueriesSchemes`) | Reads the build-time list; adds framework embedding | M | Post-build Info.plist check; 50-scheme limit test |
| Unity lifecycle (`OnApplicationPause`, `Update`, back key) | Forwarded to the core as lifecycle events; back key handled by the native container | M | TC-PM-19; FR-44, FR-45 device tests |
| PlayerPrefs keys `gdpromo.player_id`, `gdpromo.experiment_id`, `gdpromo.variant` | Imported once into core storage | H | FR-70, FR-72 |
| `<persistentDataPath>/gdpromo/events.json(.tmp)` | Imported once | H | FR-71 |
| Endpoints `/v1/promo`, `/v1/events` | Unchanged; request gains FR-80 fields | L | `server/test_fake_server.py` + new field test |
| `android-plugin/` (Java 11, minSdk 22 → 25, no deps, no AndroidX) | Replaced by the KMP Gradle build; kept until switch-over | M | AAR content check; dependency report |
| `INTEGRATION.md` ("no Kotlin runtime" promise, setup steps) | Updated: Kotlin stdlib, backend switch, pause semantics | L | Doc review |
| `package.json` (`"unity": "2020.3"`, v0.1.0) | Minimum becomes 2022.3; version bump per semver | M | Build matrix 2022.3.62f2, 6000.3.6f1, 6000.6.11f1 |
| Test suites (106 Unity results, 5 JUnit, 27 Python) | Logic tests move to commonTest; C# keeps bridge/presenter/stub tests | M | Conformance suite count ≥ current coverage |

## 7. Diagrams
- [Should a promo show? (flowchart)](diagrams/flow-should-promo-show.md)
- [Init and fetch (sequence)](diagrams/seq-init-fetch.md)
- [Icon → full-screen → install (sequence)](diagrams/seq-icon-fullscreen-install.md)
- [Event delivery (sequence)](diagrams/seq-event-delivery.md)
- [Future host load → show (sequence)](diagrams/seq-future-host-load-show.md)
- [Answer and promo lifecycle (state)](diagrams/state-answer-and-promo.md)

## 8. Edge cases
The full checklist walk, item by item, is in [edge-cases-walk.md](evidence/2-requirements/edge-cases-walk.md). Feature-specific cases added by this migration:
| # | Case | Handling | Req ID |
|---|---|---|---|
| X-1 | Upgrade from v0.1 with queued events and a stored player id | Imported once, same ids | FR-70, FR-71 |
| X-2 | Crash between temp write and replace of the event file | Recover from temp on load | FR-68 |
| X-3 | Both backends initialized in the same process | Only the selected one runs | FR-73 |
| X-4 | Rollback from KMP to C# backend and back | Player id never lost; assignment kept | FR-72, FR-74 |
| X-5 | Kotlin variant hash differs from C# for non-ASCII player or experiment ids | Golden vectors include non-ASCII; UTF-8 bytes on both sides | FR-56 |
| X-6 | `org.json` / `NSJSONSerialization` read numbers or booleans differently (e.g. `1` vs `true`, `3.0` vs `3`) | Shared fixtures run on both platforms | FR-21–FR-24, NFR-15 |
| X-7 | Native container open while Unity loads a new scene or destroys the SDK object | Container belongs to the native shell, not to a Unity object; close still reported | FR-44, FR-07 |
| X-8 | Answer with a higher `schema_version` | No promo, one `bad_answer` | FR-81 |
| X-9 | Unknown creative type or format | Skipped | FR-84 |
| X-10 | Hold-out player taps nothing but data is still needed | `holdout` event once per session | FR-82 |
| X-11 | Kotlin/Native and the Swift facade must run on iOS 12.0, and the Kotlin AAR must build with Unity 2022.3's older Gradle/AGP and R8 | Checked in the spike on both Unity versions; if a Kotlin version can't target iOS 12.0, pin an older one or treat it as a no-go input | NFR-09, NFR-10 |
| X-12 | Cached promo shown offline after the campaign ended on the server | Accepted until the next successful fetch; never older than 7 days | FR-61, FR-62 |

## 9. Open questions
| # | Question | Owner | Due |
|---|---|---|---|
| Q-1 | ~~Oldest Unity version and min iOS~~ **Resolved 2026-12-16:** Unity 2022.3.62f2 (iOS 12.0) and 6000.3.6f1 (iOS 15.0) | Ahmad Bilal | Done |
| Q-2 | ~~minSdk~~ **Resolved 2026-12-16:** Android 7.1 (API 25) | Ahmad Bilal | Done |
| Q-3 | **Resolved 2026-12-16:** all proposed items confirmed; edge-case additions accepted as FR-36–FR-39 | Ahmad Bilal | Done |
| Q-4 | ~~Brain contract owner~~ **Resolved 2026-12-16:** Ahmad Bilal owns the request/response contract with the current server (`server/fake_server.py`); FR-80–FR-84 are agreed by him in Phase 3 | Ahmad Bilal | Phase 3 |
| Q-5 | Editor behavior: replay recorded messages vs a desktop build of the core (FR-75) | Ahmad Bilal | Phase 3 |
| Q-6 | Android container: Activity vs overlay View (FR-46) | Ahmad Bilal | Phase 3 (spike) |
| Q-7 | SDK init-time baseline on the C# backend (NFR-04) | Ahmad Bilal | Before Phase 6 |
| Q-8 | Is EDM4U acceptable as a hard requirement for games? | Ahmad Bilal | Phase 3 |
