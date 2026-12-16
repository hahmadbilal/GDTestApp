Proof for: G4.1 (test plan traces every FR/NFR/edge case to at least one test)
Date: 2026-12-16   Commit/build: branch feature/kmp-core-engine, 04-test-plan.md v1.0   Produced by: generated from 02-srs.md v1.0 by the test-plan author; checked: every SRS row has ≥ 1 TC
How to reproduce: compare the `| FR-… |` / `| NFR-… |` rows of 02-srs.md with §4 of 04-test-plan.md

# Traceability: requirements → tests

99 requirements, 99 with tests, 0 gaps; 12 edge cases mapped.

| Req | Requirement (short) | Tests |
|---|---|---|
| FR-01 | The SDK shall keep the game-facing C# API: `Init(string, string)`, `SetLevel(int | TC-001 |
| FR-02 | Every game-facing call shall return without waiting on network, disk or native U | TC-002, TC-003 |
| FR-03 | No game-facing call or callback shall let an exception escape into game code. | TC-004, TC-005 |
| FR-04 | `Init` shall accept only http/https URLs, trimming spaces and a trailing `/`; an | TC-006 |
| FR-05 | Calling `Init` again with the same values shall do nothing; with a new URL it sh | TC-007 |
| FR-06 | `SetLevel` before `Init` shall store the level and use it once initialized. | TC-008 |
| FR-07 | `OnPromoOpened` and `OnPromoClosed` shall be raised exactly once per open/close, | TC-009, TC-010 |
| FR-10 | The SDK shall send `POST {server}/v1/promo` on `Init`, then every `refresh_secon | TC-011 |
| FR-11 | The request shall carry `app_key`, `player`, `installed`, `level` (parity) plus  | TC-012 |
| FR-12 | `player` shall be a random UUID created on first launch and kept across launches | TC-013, TC-014 |
| FR-13 | `installed` shall list which promotable packages are installed, from a per-game  | TC-015, TC-016, TC-017 |
| FR-14 | A promo request shall time out after 5 s total (connect + read), measured by the | TC-018 |
| FR-15 | A response body larger than 256 KB shall be rejected as `bad_answer`. | TC-019 |
| FR-16 | If a fetch has not finished 30 s after it started, the SDK shall start a new one | TC-020 |
| FR-20 | Bodies that are empty, not a JSON object, cut off, or HTML shall be rejected as  | TC-021 |
| FR-21 | Unknown fields at any level shall be ignored. | TC-022 |
| FR-22 | Missing values shall default to: `enabled` true, `icon_after_level` 0, `close_de | TC-023 |
| FR-23 | Values shall be clamped: `refresh_seconds` 30–86400, `retry_seconds` 10–3600, `i | TC-024 |
| FR-24 | An item shall be dropped unless it has a valid package name, an http(s) `icon_ur | TC-025 |
| FR-25 | At most 20 valid items shall be kept, in answer order. | TC-026 |
| FR-26 | A package name is valid when it has ≥ 2 dot-separated parts, each starting with  | TC-027 |
| FR-27 | `show: true` with `enabled: false` shall mean off. | TC-028 |
| FR-28 | Unknown `icon_position` values shall fall back to `top_right`. | TC-029 |
| FR-30 | The icon shall be eligible only when: enabled, `show` true, the session cap is n | TC-030 |
| FR-31 | The item shown shall be the first item in answer order that is not installed. | TC-031 |
| FR-32 | When the server sends a decision for this player (contract fields, FR-82), the S | TC-032 |
| FR-36 | Right before the icon is shown, and again right before the full-screen promo ope | TC-033 |
| FR-37 | An item whose package (Android) or App Store id/scheme (iOS) is the host app's o | TC-034 |
| FR-33 | The host shall render the round icon from a local image file supplied by the cor | TC-035, TC-036 |
| FR-34 | Tapping the icon shall be reported to the core, which decides whether to open th | TC-037 |
| FR-35 | The icon shall disappear as soon as it stops being eligible. | TC-038, TC-039 |
| FR-40 | The full-screen promo shall be shown by a native container (Android, iOS) over t | TC-040, TC-041, TC-042 |
| FR-41 | The container shall show the creative whole, scaled to fit without stretching (l | TC-043, TC-044, TC-045 |
| FR-42 | The container shall draw only a Close control and one Install button over the cr | TC-046, TC-047, TC-048 |
| FR-43 | Close shall appear after `close_delay_seconds`, with a countdown until then; Clo | TC-049 |
| FR-44 | The container shall respect safe areas and both orientations, and survive config | TC-050, TC-051, TC-052 |
| FR-38 | In right-to-left locales the container shall mirror the positions of Close and I | TC-053, TC-054 |
| FR-39 | iOS: the container shall be presented from the top-most view controller; if a vi | TC-055, TC-056 |
| FR-45 | If the app goes to background (no longer visible) while the full-screen promo is | TC-057, TC-058, TC-059 |
| FR-46 | The SDK shall document, per platform, when `OnPromoOpened` fires relative to the | TC-060, TC-061, TC-062 |
| FR-47 | At most `max_fullscreen_per_session` full-screen promos shall open per session. | TC-063 |
| FR-50 | Install shall record `tapped`, then open the store page for the item. | TC-064 |
| FR-51 | Android: open the Play app (`market://`), else the web page built from `store_ur | TC-065, TC-066 |
| FR-52 | iOS: open the in-app App Store sheet for `app_store_id`; if it is 0 or the sheet | TC-067, TC-068 |
| FR-53 | The store launcher shall report whether the store actually opened; failure close | TC-069, TC-070 |
| FR-54 | The installed check shall query only packages (Android) or schemes (iOS) from th | TC-071 |
| FR-55 | A new session shall start at launch and on return to foreground after > 30 min i | TC-072 |
| FR-56 | Each player shall be placed in one variant by FNV-1a (64-bit) over `"<player>:<e | TC-073 |
| FR-57 | The assignment shall be stored per experiment and kept across restarts and weigh | TC-074 |
| FR-58 | Variants with weight ≤ 0, empty names or duplicate names shall be dropped; an ex | TC-075 |
| FR-48 | `enabled: false` shall close an open promo at once, hide the icon, and pause eve | TC-076 |
| FR-49 | Any other setting change that arrives while the promo is open shall be applied a | TC-077 |
| FR-60 | A failed fetch (timeout, offline, HTTP error, bad answer) shall show no new prom | TC-078 |
| FR-61 | When a fetch fails, the SDK shall keep using the last good answer it has (in mem | TC-079 |
| FR-62 | The last good answer and its images shall be kept on disk. At launch, if a cache | TC-080 |
| FR-63 | Image downloads shall time out after 15 s; images ≤ 8 px or > 4096 px in either  | TC-081 |
| FR-64 | The image cache shall be capped at 20 MB and evict least recently used files; ca | TC-082 |
| FR-65 | Events shall be sent to `POST {server}/v1/events` with `app_key`, `player`, `typ | TC-083 |
| FR-66 | `seen` once per appearance of the icon or full-screen; a refresh that keeps the  | TC-084 |
| FR-67 | `tapped` on Install, `closed` on close, `error` with reason (`timeout`, `offline | TC-085 |
| FR-68 | Events shall be stored durably before sending, up to 500 (oldest dropped), and s | TC-086 |
| FR-69 | An event shall be removed only after the server accepts it (2xx); 400/404/422 an | TC-087 |
| FR-69a | Storing and sending events shall not run on the main thread, and shall batch wri | TC-088 |
| FR-70 | On first run, the KMP backend shall import the C# backend's player id (`gdpromo. | TC-089, TC-090 |
| FR-71 | On first run, the KMP backend shall import queued events from `<persistentDataPa | TC-091, TC-092 |
| FR-72 | Switching between the C# and KMP backends, in either direction and any number of | TC-093, TC-094 |
| FR-73 | The game or the build shall be able to select the C# or KMP backend; the default | TC-095 |
| FR-74 | A remote rollback shall be possible: a server flag in the answer makes the next  | TC-096, TC-097 |
| FR-75 | In the Unity Editor (no native layer) the SDK shall run against a stub that repl | TC-098 |
| FR-76 | The SDK shall log through one switch (`VerboseLogging`): errors always, details  | TC-099 |
| FR-80 | Requests shall add `sdk_version`, `platform` (`android`/`ios`), `host` (`unity`, | TC-100, TC-101 |
| FR-81 | Answers may carry a `schema_version`; the client shall accept versions it knows  | TC-102 |
| FR-82 | Answers may carry a server decision (`variant`, `holdout`) per player; `holdout: | TC-103 |
| FR-83 | No separate tracking-URL fields are added: the SDK shall use the URLs the answer | TC-104 |
| FR-84 | Unknown formats or creative types in an answer shall be skipped, and the rest us | TC-105 |
| FR-90 | The core's public API shall offer load → show for a placement, usable without Un | TC-106 |
| FR-91 | Adding an ad format shall not require changing existing formats or the engine's  | TC-107 |
| FR-92 | Adding a creative renderer (e.g. video) shall not require changing the core. | TC-108 |
| FR-93 | Every signal and identifier that leaves the device shall pass a consent check; w | TC-109 |
| FR-94 | Signal providers shall be pluggable and limited to declared keys. | TC-110 |
| FR-95 | Measurement hooks shall receive impression, click and store-open notifications w | TC-111 |
| FR-96 | New event types shall be added without changing the queue or sender. | TC-112 |
| NFR-01 | Size, iOS | TC-113 |
| NFR-02 | Size, Android | TC-114 |
| NFR-03 | Main thread | TC-115 |
| NFR-04 | Init time | TC-116 |
| NFR-05 | Memory | TC-117 |
| NFR-06 | Network | TC-118, TC-119 |
| NFR-07 | Dependencies | TC-120 |
| NFR-08 | Compatibility, Unity | TC-121 |
| NFR-09 | Compatibility, Android | TC-122 |
| NFR-10 | Compatibility, iOS | TC-123 |
| NFR-11 | Stability | TC-124 |
| NFR-12 | Offline | TC-125, TC-126 |
| NFR-13 | Privacy | TC-127 |
| NFR-14 | Backward compatibility | TC-128, TC-129 |
| NFR-15 | Parity | TC-130, TC-131 |
| NFR-16 | Accessibility | TC-132 |
| NFR-17 | Build | TC-133 |

| Edge | Requirement | Slice |
|---|---|---|
| X-1 | FR-70, FR-71 | S2/S6 |
| X-2 | FR-68 | S2 |
| X-3 | FR-73 | S6 |
| X-4 | FR-72, FR-74 | S1/S6 |
| X-5 | FR-56 | S1 (golden vectors incl. non-ASCII) |
| X-6 | FR-21–FR-24 | S1 (shared fixtures) |
| X-7 | FR-44, FR-07 | S4/S5 |
| X-8 | FR-81 | S1 |
| X-9 | FR-84 | S1 |
| X-10 | FR-82 | S1 |
| X-11 | NFR-09, NFR-10 | S9 / Phase 6 |
| X-12 | FR-61, FR-62 | S1 |
