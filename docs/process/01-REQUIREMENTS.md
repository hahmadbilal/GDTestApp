# Step 1 — Requirements

Source: *SDK Engineer Test — Candidate Brief* (Game District, 1 Dec 2026).
IDs let later steps (designs, flowcharts, tests) trace back to each requirement.

Priority from the brief: Part A (Unity + Android) robust → Part C answers → Part B (iOS) → bonuses and polish.
Guiding rule: the plug-in must **never crash, freeze or slow down the game**, even when the server misbehaves.

**Status** (checked against branch `feature/ios-native`, 3 Dec 2026):
✅ Done · ⚠️ Partial or not yet proven · ❌ Not started

| Area | ✅ | ⚠️ | ❌ |
| --- | --- | --- | --- |
| Unity plug-in | 53 | 1 | 0 |
| Android | 5 | 1 | 0 |
| iOS | 6 | 1 | 0 |
| Server | 11 | 0 | 0 |
| Deliverables | 4 | 1 | 1 |

---

## Unity plug-in

### Game-facing API
- **U-1** `GDPromo.Init(string appKey, string serverUrl)` starts the plug-in. — ✅ `Runtime/GDPromo.cs`
- **U-2** `GDPromo.SetLevel(int level)` — the game calls it whenever the player's level changes. — ✅
- **U-3** `event Action GDPromo.OnPromoOpened` — the game pauses gameplay and audio. — ✅
- **U-4** `event Action GDPromo.OnPromoClosed` — the game resumes. — ✅
- **U-5** Calling `Init` more than once is safe. — ✅ same values are a no-op, a new URL refetches
- **U-6** Every call returns immediately; nothing the game calls waits on the network. — ✅ coroutines + try/catch on every call
- **U-7** Extra API members may be added, but these names must stay exactly as given. — ✅ added `Level`, `IsPromoOpen`, `VerboseLogging`

### Asking the server
- **U-8** Send `POST {server}/v1/promo` when `Init` is called, and again every `refresh_seconds`. — ✅ `GDPromoRunner.Fetch`
- **U-9** Request body: `app_key`, `player`, `installed`, `level`. — ✅ `PromoRequestDto`
- **U-10** `player` is a random id (e.g. UUID) created on first launch and kept; never the device id or advertising id. — ✅ UUID in PlayerPrefs
- **U-11** `installed` lists which of `com.example.game1`–`game4` are on the device (provided by the native layer). — ✅ `NativeBridge`
- **U-12** `level` is the last value passed to `SetLevel`, or 0 if never called. — ✅
- **U-13** Read the answer: `show`, `refresh_seconds`, `retry_seconds`, `config`, `items`. — ✅ `ResponseParser` with clamping and defaults

### Icon
- **U-14** Show a round icon over the game using `icon_url`. — ✅ `UI/PromoView.cs`
- **U-15** Place it where the player's experiment variant says (`icon_position`). — ✅
- **U-16** Show it only once the player has reached `icon_after_level`. — ✅
- **U-17** Hide it when `show` is false, `enabled` is false, there are no items, or anything went wrong. — ✅

### Full-screen promo
- **U-18** Tapping the icon opens the first creative across the whole screen. — ✅
- **U-19** A sideways (landscape) picture is shown whole, never stretched. — ✅ `AspectRatioFitter` FitInParent
- **U-20** The plug-in draws only two things on top: a **Close** button and one large **Install** button. — ✅
- **U-21** Close appears after `close_delay_seconds`, with a small countdown until then. — ✅
- **U-22** Install opens the store page for that game. — ✅ via native layer
- **U-23** At most `max_fullscreen_per_session` full-screen promos per session. — ✅ `SessionTracker`
- **U-24** A session starts at app launch, or when the app returns to the foreground after more than 30 minutes in the background. — ✅

### Remote config
- **U-25** Every value in `config` changes the plug-in's behaviour without a new game build. — ✅
- **U-26** `enabled: false` switches the plug-in off completely: nothing shown, no further calls until the next refresh. — ✅ also pauses event sending and closes an open promo
- **U-27** Unknown new fields in the answer are ignored and never cause errors. — ✅ `JsonUtility` ignores them
- **U-28** Decide and document the open cases: `show: true` with `enabled: false`; weights not adding to 100; no experiment. — ✅ `docs/NOTE.md`

### A/B testing
- **U-29** Put each player into one variant using the weights. — ✅ `VariantAssigner` (FNV-1a hash, relative weights)
- **U-30** The same player always lands in the same variant, also after a restart. — ✅ stored per experiment id
- **U-31** A new experiment `id` places players again. — ✅
- **U-32** Every event carries the experiment id and variant. — ✅
- **U-33** Write 3–4 sentences on how to check the split is really 50/50 in real data. — ✅ `docs/NOTE.md`

### Events
- **U-34** Send `POST {server}/v1/events` with `app_key`, `player`, `type`, `target_id`, `experiment_id`, `variant`, `event_id`, `ts`. — ✅ `Events/EventSender.cs`
- **U-35** `event_id` is unique and created when the event happens; `ts` is Unix seconds at that moment. — ✅
- **U-36** `seen` once per appearance; a refresh that keeps the icon on screen is not a new `seen`. — ✅
- **U-37** `tapped` — the player tapped Install. — ✅
- **U-38** `closed` — the player closed the full-screen promo. — ✅
- **U-39** Events survive a lost connection: keep them and send them later. — ✅ queue on disk, atomic write, max 500
- **U-40** Never block the game while sending. — ✅ coroutine, one event per request
- **U-41** A resent event keeps the same `event_id` so the server can drop duplicates. — ✅ removed from queue only after server accepts
- **U-54** *(added beyond the brief)* `error` — a promo could not be shown; carries a `reason` (`timeout`, `offline`, `http_<status>`, `bad_answer`, `missing_images`), sent at most once per reason per session. — ✅ `Events/ErrorReasons.cs`

### When things go wrong
All six cases are handled in code (5 s promo timeout, backoff with jitter, last good answer kept for two refresh periods) and covered by PlayMode tests that run the real plug-in against a test server (TC-PM-03 to TC-PM-08).
- **U-42** Server slow (10 s): game keeps running smoothly; no promo. — ✅ TC-PM-02, TC-PM-03
- **U-43** Server down: same. — ✅ TC-PM-04
- **U-44** Broken JSON: same. — ✅ TC-PM-05, TC-EM-03
- **U-45** HTTP 500: same. — ✅ TC-PM-06
- **U-46** Pictures that do not exist: same. — ✅ TC-PM-07
- **U-47** Phone offline at launch: same. — ✅ TC-PM-04, TC-PM-08
- **U-48** Decide and explain time-outs, retries and keeping the last good answer. — ✅ `docs/NOTE.md`

### Sample game and packaging
- **U-49** Ship the plug-in as a Unity package. — ✅ UPM package `com.gamedistrict.promo`
- **U-50** Include a small sample game scene that uses it. — ✅ generated by `SampleProjectSetup`
- **U-51** The server address can be changed inside the sample APK. — ✅ text field + Apply, saved on device
- **U-52** Use Unity 2022.3 LTS or a Unity 6 LTS, and state the exact version. — ⚠️ 6000.6.11f1 is stated; confirm it is an LTS release
- **U-53** Short steps to open the project and build the APK. — ✅ `README.md`

---

## Android

- **A-1** Native library in Kotlin or Java, packaged as an `.aar`, called by the Unity plug-in. — ✅ Java, prebuilt `gdpromo.aar` in the package
- **A-2** The installed-games check lives in the native library. — ✅ `GDPromoNative.getInstalledPackages`
- **A-3** Check installed games the way Google allows today (Android 11+ package visibility). — ✅ `<queries>` for the four games, no `QUERY_ALL_PACKAGES`
- **A-4** Opening the Google Play page lives in the native library. — ✅ `market://` with web fallback; unit tests in `android-plugin`
- **A-5** Everything else may stay in C#. — ✅
- **A-6** Deliver an APK of the sample scene, with the server address changeable inside it. — ⚠️ built at `unity/Builds/GDPromoSample.apk` but gitignored; needs a release asset or zip

---

## iOS (Part B — choose one)

Both options are done: the plan (B2) and a build (B1).

**B1 — build**
- **I-1** Same behaviour on iPhone as on Android. — ✅ shared C# runtime
- **I-2** Check which test games are installed. — ✅ `canOpenURL` + `LSApplicationQueriesSchemes` post-build step
- **I-3** Open the App Store page inside the game. — ✅ `SKStoreProductViewController` with Safari fallback
- **I-4** Needs a Mac and an iPhone. — ⚠️ tested on the Simulator only; the in-game App Store sheet needs a real iPhone

**B2 — plan**
- **I-5** How the plug-in checks which games are installed, and the limits. — ✅ `docs/IOS_PLAN.md` §1
- **I-6** How the store opens inside the game. — ✅ `docs/IOS_PLAN.md` §2
- **I-7** What Apple's review might reject. — ✅ `docs/IOS_PLAN.md` §3

---

## Server

- **S-1** Provide a fake server and include it so reviewers can run it. — ✅ `server/fake_server.py`, Python 3 standard library only
- **S-2** `POST /v1/promo` returns the answer format from the brief. — ✅ from `server/promo.json`
- **S-3** `POST /v1/events` accepts events; duplicates dropped by `event_id`. — ✅
- **S-4** Can be made slow (10 s). — ✅ `/admin` mode `slow`
- **S-5** Can be switched off (down). — ✅ stop the process
- **S-6** Can return broken JSON. — ✅ mode `broken_json`
- **S-7** Can return HTTP 500. — ✅ mode `error500`
- **S-8** Can point to pictures that do not exist. — ✅ mode `missing_images`
- **S-9** A setting can be changed on the server and the plug-in follows it without a rebuild. — ✅ `promo.json` re-read on every request
- **S-10** Most logic on the server; plug-in shows, follows settings and reports. — ✅
- **S-11** *(added beyond the brief)* Accepts `error` events with a `reason` and shows them on `/admin`. — ✅

---

## Deliverables and written work

- **D-1** Git repository with the Unity package, sample scene and fake server; history not squashed. — ✅
- **D-2** One-page integration guide for a game developer who has never seen it. — ✅ `docs/INTEGRATION.md` (~700 words)
- **D-3** Android APK of the sample scene. — ⚠️ same as A-6
- **D-4** 3–5 minute screen video: promo working → server off and slow → a setting changed. — ❌ to record
- **D-5** Short note: finished, not finished, next steps, decisions on §4 and §7. — ✅ `docs/NOTE.md`
- **D-6** Part C answers, one page in total (packaging for 40–60 games, first hour after a bug, install attribution). — ✅ `docs/ANSWERS.md` (~760 words)

## Constraints

- About 3 working days, 20 hours at most; return within 7 days.
- AI tools allowed; you must be able to explain and change any part of the code live in a 45-minute call.
- The work must be your own; no help from other people.

---

## Open items

1. **A-6 / D-3** — publish the APK (GitHub release or zip).
2. **D-4** — record the video.
3. **I-4** — test on a real iPhone, or present iOS as "B2 plan + build checked on the Simulator".
4. **U-52** — confirm the Unity version is an LTS release.
