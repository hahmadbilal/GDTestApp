Proof for: G3.11 (every FR/NFR maps to a design element)
Date: 2026-12-16   Commit/build: branch docs/kmp-core-design, 03-design.md v1.0   Produced by: Ahmad Bilal (approver) with the design author, recorded in the working session
How to reproduce: for each ID below, open the cited section of docs/features/kmp-core-sdk/03-design.md; the ID list is every `| FR-… |`/`| NFR-… |` row of 02-srs.md v1.0

# Traceability: SRS v1.0 → design v1.0

99 requirements, 99 mapped, 0 gaps.

| Req | Requirement (short) | Design element |
|---|---|---|
| FR-01 | The SDK shall keep the game-facing C# API: `Init(string, string)`, `SetLevel(int)`, `Level… | §3.2 C# `GDPromo` unchanged; `IPromoBackend` |
| FR-02 | Every game-facing call shall return without waiting on network, disk or native UI. | §3.1 `start`/`setLevel` return at once; §7 work off the frame thread |
| FR-03 | No game-facing call or callback shall let an exception escape into game code. | §3.1 no call throws; §7 per-handler try/catch |
| FR-04 | `Init` shall accept only http/https URLs, trimming spaces and a trailing `/`; any other va… | §3.1 `start` URL rules; errors.json `INVALID_SERVER_URL` |
| FR-05 | Calling `Init` again with the same values shall do nothing; with a new URL it shall ask th… | §3.1 `start` restart with generation counter; §4 cache keyed by server/app key |
| FR-06 | `SetLevel` before `Init` shall store the level and use it once initialized. | §3.1 `setLevel` stored before start |
| FR-07 | `OnPromoOpened` and `OnPromoClosed` shall be raised exactly once per open/close, on the Un… | §3.1 *opened*/*closed* once; §3.5 `OnCoreMessage` on Unity main thread; §7 table |
| FR-10 | The SDK shall send `POST {server}/v1/promo` on `Init`, then every `refresh_seconds`. | §8 refresh rule; §6 `/v1/promo` |
| FR-11 | The request shall carry `app_key`, `player`, `installed`, `level` (parity) plus the additi… | §6 request body |
| FR-12 | `player` shall be a random UUID created on first launch and kept across launches; never a … | §4 KV `gdpromo.core.player_id`; §9 inventory |
| FR-13 | `installed` shall list which promotable packages are installed, from a per-game build-time… | §3.4b build-time list; ADR-0006; `InstalledApps` port |
| FR-14 | A promo request shall time out after 5 s total (connect + read), measured by the core. | §8 5 s total timeout in `FetchPolicy` |
| FR-15 | A response body larger than 256 KB shall be rejected as `bad_answer`. | §6 / §8 256 KB cap |
| FR-16 | If a fetch has not finished 30 s after it started, the SDK shall start a new one and ignor… | §8 watchdog |
| FR-20 | Bodies that are empty, not a JSON object, cut off, or HTML shall be rejected as `bad_answe… | §5 schema + §9 strict reader; errors.json `BAD_ANSWER` |
| FR-21 | Unknown fields at any level shall be ignored. | §3.5/§5 unknown fields ignored |
| FR-22 | Missing values shall default to: `enabled` true, `icon_after_level` 0, `close_delay_second… | §5 defaults column |
| FR-23 | Values shall be clamped: `refresh_seconds` 30–86400, `retry_seconds` 10–3600, `icon_after_… | §5 clamp column |
| FR-24 | An item shall be dropped unless it has a valid package name, an http(s) `icon_url` ≤ 2048 … | §5 item rules; contracts config schema |
| FR-25 | At most 20 valid items shall be kept, in answer order. | §5 `items[]` first 20 |
| FR-26 | A package name is valid when it has ≥ 2 dot-separated parts, each starting with an ASCII l… | §5 `store_id` pattern (shared rule) |
| FR-27 | `show: true` with `enabled: false` shall mean off. | §5 `show`/`enabled` rule |
| FR-28 | Unknown `icon_position` values shall fall back to `top_right`. | §5 `icon_position` fallback |
| FR-30 | The icon shall be eligible only when: enabled, `show` true, the session cap is not reached… | §8 launch/prefetch rules; engine eligibility in `:domain` (§2) |
| FR-31 | The item shown shall be the first item in answer order that is not installed. | §2 selection in `:domain` |
| FR-32 | When the server sends a decision for this player (contract fields, FR-82), the SDK shall f… | §5 `decision.variant` |
| FR-36 | Right before the icon is shown, and again right before the full-screen promo opens, the SD… | §3.1 `iconTapped` re-check |
| FR-37 | An item whose package (Android) or App Store id/scheme (iOS) is the host app's own shall b… | §2 selection skips host package (`ownPackage`) |
| FR-33 | The host shall render the round icon from a local image file supplied by the core, at the … | §11 icon; §3.5 `state.icon_path` |
| FR-34 | Tapping the icon shall be reported to the core, which decides whether to open the full-scr… | §3.1 `iconTapped` |
| FR-35 | The icon shall disappear as soon as it stops being eligible. | §11 icon removed next frame; §3.5 `state` |
| FR-40 | The full-screen promo shall be shown by a native container (Android, iOS) over the game, b… | §7 container (ADR-0003, ObjC++ shell ADR-0009) |
| FR-41 | The container shall show the creative whole, scaled to fit without stretching (landscape c… | §11 letterbox; §7 creative decode |
| FR-42 | The container shall draw only a Close control and one Install button over the creative. | §11 two controls only |
| FR-43 | Close shall appear after `close_delay_seconds`, with a countdown until then; Close and bac… | §3.1 `closeRequested`; §11 countdown |
| FR-44 | The container shall respect safe areas and both orientations, and survive configuration ch… | §7 Dialog survives config changes (ADR-0003) |
| FR-38 | In right-to-left locales the container shall mirror the positions of Close and Install; th… | §11 layout C (RTL) |
| FR-39 | iOS: the container shall be presented from the top-most view controller; if a view control… | §3.1 `promoShowFailed`; errors.json `PRESENT_BLOCKED`; §7 top-most VC |
| FR-45 | If the app goes to background (no longer visible) while the full-screen promo is open, the… | §7 background with promo open |
| FR-46 | The SDK shall document, per platform, when `OnPromoOpened` fires relative to the container… | §7 "When OnPromoOpened fires"; ADR-0003 |
| FR-47 | At most `max_fullscreen_per_session` full-screen promos shall open per session. | §3.1 `promoShown` counts toward cap |
| FR-50 | Install shall record `tapped`, then open the store page for the item. | §3.1 `installTapped`; §10 `tapped` |
| FR-51 | Android: open the Play app (`market://`), else the web page built from `store_url` if it i… | §3.1 `StoreLauncher` port (Android shell); §9 URL rules |
| FR-52 | iOS: open the in-app App Store sheet for `app_store_id`; if it is 0 or the sheet fails to … | §3.1 `installTapped` waits for sheet; §11 layout D |
| FR-53 | The store launcher shall report whether the store actually opened; failure closes the prom… | §3.1 `StoreLauncher` result; errors.json `STORE_FAILED` |
| FR-54 | The installed check shall query only packages (Android) or schemes (iOS) from the game's b… | §3.4b build-time list, 50-scheme check; ADR-0006 |
| FR-55 | A new session shall start at launch and on return to foreground after > 30 min in backgrou… | §7 lifecycle + monotonic clock fix |
| FR-56 | Each player shall be placed in one variant by FNV-1a (64-bit) over `"<player>:<experiment … | §2 `VariantAssigner` (FNV-1a) in `:domain`; spike golden vectors |
| FR-57 | The assignment shall be stored per experiment and kept across restarts and weight edits; a… | §4 KV assignment keys |
| FR-58 | Variants with weight ≤ 0, empty names or duplicate names shall be dropped; an experiment w… | §5 experiment rules |
| FR-48 | `enabled: false` shall close an open promo at once, hide the icon, and pause event sending… | §3.1 `dismissPromo(kill_switch)`; §8 sending paused |
| FR-49 | Any other setting change that arrives while the promo is open shall be applied after it cl… | §3.1 `promoDismissed` applies pending settings; §8 |
| FR-60 | A failed fetch (timeout, offline, HTTP error, bad answer) shall show no new promo and retr… | §8 retry backoff |
| FR-61 | When a fetch fails, the SDK shall keep using the last good answer it has (in memory or on … | §4 `answer.json`; §8 last good answer |
| FR-62 | The last good answer and its images shall be kept on disk. At launch, if a cached answer a… | §8 launch from cache |
| FR-63 | Image downloads shall time out after 15 s; images ≤ 8 px or > 4096 px in either dimension,… | §8 image rules; `ImageProbe` port; errors.json `MISSING_IMAGES` |
| FR-64 | The image cache shall be capped at 20 MB and evict least recently used files; cached files… | §4 `images/` LRU |
| FR-65 | Events shall be sent to `POST {server}/v1/events` with `app_key`, `player`, `type`, `targe… | §6 `/v1/events`; contracts event schema |
| FR-66 | `seen` once per appearance of the icon or full-screen; a refresh that keeps the icon is no… | §10 `seen` rules |
| FR-67 | `tapped` on Install, `closed` on close, `error` with reason (`timeout`, `offline`, `http_<… | §10 events table; errors.json wire reasons |
| FR-68 | Events shall be stored durably before sending, up to 500 (oldest dropped), and survive cra… | §4 `events.log` append + compaction |
| FR-69 | An event shall be removed only after the server accepts it (2xx); 400/404/422 and other 4x… | §6 response handling; §8 event retry |
| FR-69a | Storing and sending events shall not run on the main thread, and shall batch writes (no fu… | §4 append on `WorkQueue`; §7 table |
| FR-70 | On first run, the KMP backend shall import the C# backend's player id (`gdpromo.player_id`… | §4 legacy import steps 1–3; ADR-0008 |
| FR-71 | On first run, the KMP backend shall import queued events from `<persistentDataPath>/gdprom… | §4 legacy import step 4 |
| FR-72 | Switching between the C# and KMP backends, in either direction and any number of times, sh… | §4 identity mirror; §3.5 `identity` |
| FR-73 | The game or the build shall be able to select the C# or KMP backend; the default is C# unt… | §3.2 `GDPromoSettings.Backend`; ADR-0008 |
| FR-74 | A remote rollback shall be possible: a server flag in the answer makes the next launch use… | §5 `client.legacy_backend`; §3.5 `backend`; ADR-0008 |
| FR-75 | In the Unity Editor (no native layer) the SDK shall run against a stub that replays record… | §3.2 Editor; ADR-0004 |
| FR-76 | The SDK shall log through one switch (`VerboseLogging`): errors always, details only when … | §10 logs; §3.1 `setVerboseLogging` |
| FR-80 | Requests shall add `sdk_version`, `platform` (`android`/`ios`), `host` (`unity`, later `ma… | §6 request additions |
| FR-81 | Answers may carry a `schema_version`; the client shall accept versions it knows and treat … | §5 `schema_version` |
| FR-82 | Answers may carry a server decision (`variant`, `holdout`) per player; `holdout: true` sha… | §5 `decision.holdout`; §10 `holdout` event |
| FR-83 | No separate tracking-URL fields are added: the SDK shall use the URLs the answer already p… | §6 no tracking-URL fields |
| FR-84 | Unknown formats or creative types in an answer shall be skipped, and the rest used. | §5 unknown `format`/`kind` skipped |
| FR-90 | The core's public API shall offer load → show for a placement, usable without Unity. | §3.3 extension path `load`/`show` |
| FR-91 | Adding an ad format shall not require changing existing formats or the engine's public beh… | §3.3 format registry |
| FR-92 | Adding a creative renderer (e.g. video) shall not require changing the core. | §3.3 renderer by creative `kind` |
| FR-93 | Every signal and identifier that leaves the device shall pass a consent check; with no con… | §9 `ConsentProvider` port |
| FR-94 | Signal providers shall be pluggable and limited to declared keys. | §3.1 ports (signal providers via `ConsentProvider`-gated keys, §9) |
| FR-95 | Measurement hooks shall receive impression, click and store-open notifications with item a… | §10 `MeasurementHook` port |
| FR-96 | New event types shall be added without changing the queue or sender. | §4 event log is type-agnostic; §3.3 |
| NFR-01 | Size, iOS | §12; §3.4b static xcframework |
| NFR-02 | Size, Android | §12; ADR-0007 |
| NFR-03 | Main thread | §7 main-thread budget |
| NFR-04 | Init time | §8 launch from cache; §12 |
| NFR-05 | Memory | §7 sampled decode; §12 |
| NFR-06 | Network | §6 request size; §8 prefetch |
| NFR-07 | Dependencies | §3.4b no dependencies; ADR-0007 |
| NFR-08 | Compatibility, Unity | §3.4b build matrix |
| NFR-09 | Compatibility, Android | §3.4b toolchain |
| NFR-10 | Compatibility, iOS | §3.4 ObjC++ shell (ADR-0009); §3.4b iOS 12.0 framework |
| NFR-11 | Stability | §10 dashboards split by backend |
| NFR-12 | Offline | §8 failure handling |
| NFR-13 | Privacy | §9 inventory, privacy manifest |
| NFR-14 | Backward compatibility | §3 compatibility; contracts keep v0.1 wire names |
| NFR-15 | Parity | §3.4b conformance fixtures (`contracts/`) |
| NFR-16 | Accessibility | §11 accessibility |
| NFR-17 | Build | §3.4b build-time generation; ADR-0006 |
