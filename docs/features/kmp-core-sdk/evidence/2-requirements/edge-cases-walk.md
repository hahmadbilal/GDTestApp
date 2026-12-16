Proof for: G2.5 edge-case checklist walked (02-srs.md §8)
Date: 2026-12-16   Commit/build: branch feature/kmp-core-sdk, 02-srs.md v0.2 (updated with the owner's answers of 2026-12-16)   Produced by: Ahmad Bilal, analysis written in the working session
How to reproduce: walk `.claude/skills/requirements-srs/references/edge-cases.md` item by item against 02-srs.md v0.1

# Edge-case walk: KMP core for the GDPromo SDK

Every item of the team checklist, in order, with the requirement that covers it or "N/A — reason". "Later" means it belongs to a later feature on this core and is covered here only by an extension point.

## Lifecycle & threading
| Item | Handling | Req |
|---|---|---|
| API called before SDK init | `SetLevel` stored; other calls safe no-ops | FR-06, FR-03 |
| Init called twice | Same values no-op; new URL switches server, late answer ignored | FR-05 |
| Init on background thread | Facade marshals to the core thread; returns at once | FR-02, FR-07 |
| Activity destroyed/recreated (rotation, dark mode, multi-window) while loading or showing | Container survives configuration changes; no reopen, no second `seen` | FR-44 |
| App backgrounded mid-show | Closed at once; `closed` and `OnPromoClosed` once; focus loss without leaving the screen does not close it (owner decision) | FR-45 |
| Process death and restore | Promo not restored after process death; queued events and player state persisted | FR-68, FR-12 |
| Callback delivered after host released listener | Callbacks go through the facade's event list; removed handlers are not called; no native reference to game objects | FR-03, FR-07 |
| Calls from Unity thread vs Android main thread | Core runs on its own serial thread; Unity callbacks dispatched to Unity main thread; native UI on the platform main thread | FR-07, NFR-03 |

## Network & config
| Item | Handling | Req |
|---|---|---|
| Offline at first launch (no cached config) | No promo, `error offline` once, retry with backoff | FR-60, FR-67 |
| Offline launch with a cached answer | Cached promo shown; latest answer fetched when the network returns and applied on the next opportunity (owner decision) | FR-62 |
| Slow/flaky network; timeouts | 5 s total promo timeout, 15 s images, 10 s events; backoff | FR-14, FR-63, FR-69 |
| Config fetch fails | Keep the last good answer (memory or disk) until replaced or older than the maximum age | FR-60, FR-61 |
| Malformed JSON | Rejected as `bad_answer` | FR-20 |
| Unknown fields | Ignored | FR-21 |
| Missing fields | Defaults | FR-22 |
| Old schema version | Higher major `schema_version` → no promo, one `bad_answer` | FR-81 |
| Remote kill switch on/off mid-session | Off closes promo at once and pauses events, also when it arrives after an offline period with a cached promo; on resumes at next answer | FR-48, FR-62 |
| Clock skew (campaign dates, daily caps) | No campaign dates or daily caps in scope; clock going backwards never starts a session; cache window uses wall clock with skew tolerated by refetch | FR-55, FR-62 |

## Storage & resources
| Item | Handling | Req |
|---|---|---|
| Low disk (creative cache can't write) | Write failure = image missing → no promo, `missing_images`; events kept in memory until a write succeeds | FR-63, FR-68 |
| Cache corrupted | Validated before use; corrupt file re-downloaded; corrupt queue file starts clean (parity TC-EM-26) | FR-64, FR-68 |
| Cache eviction | LRU with a 20 MB cap; current answer's images evicted last | FR-64 |
| Low memory / large images; OOM on decode | Images > 4096 px rejected; native decode sampled to screen size | FR-63, NFR-05 |
| App update with old cache/schema on disk | Cache entries versioned; unknown version discarded; v0.1 state imported once | FR-70, FR-71, FR-81 |

## Device & OS
| Item | Handling | Req |
|---|---|---|
| minSdk to latest Android | minSdk 25 (Android 7.1); tested on API 25 and the newest | NFR-09 |
| Android 11+ package visibility | Only build-time list queried; `<queries>` generated | FR-13, FR-54 |
| No Play Store (Huawei, Amazon, China, emulators); Play disabled | Web fallback to Play page | FR-51 |
| Screen sizes, notches, foldables | Safe areas, fit-without-stretch, configuration changes | FR-33, FR-41, FR-44 |
| RTL locales | Close/Install positions mirror in RTL `[proposed, add in design]` | FR-42 (design to specify) |
| Font scaling, TalkBack | Labels, 48 dp / 44 pt targets, scalable text | NFR-16 |

## Privacy & policy
| Item | Handling | Req |
|---|---|---|
| GDPR/CMP consent denied or unknown | Consent port gates all new signals; with no provider only today's data is sent; full consent handling later | FR-93 |
| COPPA / Families policy; under-age users | Later (consent feature). Today: no device/ad id collected | NFR-13, FR-93 |
| Limit ad tracking / Advertising ID zeroed | N/A — the SDK never reads the advertising id | FR-12, NFR-13 |
| Data safety declarations | Unchanged except documented additions | NFR-13 |

## Ads / monetisation interaction
| Item | Handling | Req |
|---|---|---|
| Paid ad and cross-promo both ready — which wins? Mediation no-fill path | Later (ad SDK in MAX); load→show API returns ready/failed so MAX can decide | FR-90 |
| Frequency caps across formats and sessions | Per-session full-screen cap now; cross-format caps later through the format registry | FR-47, FR-91 |
| Capped user; first session / tutorial | Cap hides icon; level gate keeps it out of the tutorial | FR-47, FR-30 |
| Rewarded: reward exactly once, early close, callback after kill | Later (rewarded format) | FR-91 (extension) |
| Revenue cannibalisation | N/A for the client — measured with the server hold-out | FR-82 |

## Cross-promo specific
| Item | Handling | Req |
|---|---|---|
| Promoted game already installed | Skipped; next item used | FR-30, FR-31 |
| Installed between load and show | Installed check re-run before the icon is shown and on each fetch `[proposed, specify in design]` | FR-31 |
| Self-promotion | Item whose package equals the host's own package is skipped `[proposed]` | FR-31 (add in design) |
| Game not available in user's country/device | Server's job (brain decides); client uses store fallback if the page fails | FR-53 |
| Store link broken / app unpublished | Launcher reports failure; promo closes | FR-53 |
| Referrer missing or stripped | Later (attribution) | FR-95 |
| Same user sees same campaign repeatedly | Session cap; server decides repeats | FR-47 |
| Campaign expires while creative is cached | Cached answer used until the next successful fetch, bounded by the maximum age | FR-61, FR-62, X-12 |
| Attribution conflicts with the MMP or paid UA install | Later (attribution); measurement hook defined | FR-95 |

## Integration & compatibility
| Item | Handling | Req |
|---|---|---|
| Different versions of shared deps (OkHttp, Kotlin stdlib, Play Services) | Only `kotlin-stdlib`, low apiVersion; no OkHttp or Play Services | NFR-07 |
| R8/ProGuard stripping; missing consumer rules | Consumer rules shipped; release build with R8 full mode tested | NFR-09 |
| Public API change breaking integrations | C# API unchanged | FR-01, NFR-14 |
| Unity wrapper out of sync with native | Bridge contract tests (Phase 4) | FR-90 (contract) |

## Unity
| Item | Handling | Req |
|---|---|---|
| Called from Editor Play mode | Defined stub behavior | FR-75 |
| Callbacks on a native thread | Dispatched to Unity main thread | FR-07 |
| Scene change / GameObject destroyed while showing | Container owned by native shell; close still reported | FR-07, X-7 |
| `Time.timeScale = 0`, `OnApplicationPause`, audio | Game pauses on `OnPromoOpened` (its choice); pause forwarded to core for sessions; timing documented per platform | FR-46, FR-55 |
| IL2CPP High stripping removes bridge code | Bridge preserved (`link.xml`/`[Preserve]`); tested with High stripping | NFR-08 |
| Conflicting Android deps / CocoaPods (EDM4U) | stdlib only; EDM4U decision Q-8 | NFR-07 |
| Custom Gradle templates / main manifest override | Manifest entries merged from the AAR, not from the game's template; checked on a project with custom templates | NFR-17 |
| Oldest vs newest Unity; Activity vs GameActivity | Build matrix 2022.3.62f2, 6000.3.6f1, 6000.6.11f1; container works with both activity types | NFR-08, FR-40 |
| Unity-rendered vs native view: z-order, touch blocking, safe areas, orientation | Icon in Unity above game UI; full-screen native over Unity, blocks touches | FR-33, FR-40, FR-44 |

## iOS
| Item | Handling | Req |
|---|---|---|
| `canOpenURL` needs `LSApplicationQueriesSchemes`; 50-scheme limit | Generated from build list; build fails above 50 | FR-54 |
| `SKStoreProductViewController` fails to load | Fallback to App Store URL | FR-52 |
| ATT not determined / denied; IDFA zeros; IDFV changes | N/A — SDK reads neither IDFA nor IDFV now; later through consent/signals ports | NFR-13, FR-93 |
| Privacy manifest missing or wrong | Shipped and reviewed | NFR-13 |
| Background during presentation; another VC already presented | Closed on background; present from the top-most VC, skip if one is being dismissed `[specify in design]` | FR-45, FR-40 |
| Low Power Mode, memory warnings, older devices | Memory budget; release cached images on warning; framework runs on iOS 12.0 | NFR-05, NFR-10 |
| Rotation, iPad split view, notch/Dynamic Island | Safe areas, configuration changes | FR-44 |

## Standalone SDK (future)
| Item | Handling | Req |
|---|---|---|
| Host app not a game (Compose, SwiftUI, Flutter, React Native) | Later; native-first load→show API with no Unity dependency | FR-90 |
| Host integrates both standalone SDK and Unity package (duplicate classes) | Later; one core artifact shared by both, decided at standalone packaging | N/A now — no standalone SDK ships in this feature |

## Items marked for design
RTL mirroring, re-check of installed state before showing, self-promotion skip, and top-most view controller presentation are recorded above as `[proposed]` or `[specify in design]` and carried into Q-3 of the SRS.
