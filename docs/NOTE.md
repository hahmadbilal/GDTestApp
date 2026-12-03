# Note: what I built and the decisions I made

Unity version used: **6000.6.11f1**. Android test device: **Samsung Galaxy A57 (SM-A576B)**.

## Finished

- **Part A**, all of sections 0–7:
  - The game-facing API: `Init`, `SetLevel`, `OnPromoOpened` and `OnPromoClosed`.
  - The promo request and its refresh.
  - The round icon, placed by A/B variant and gated by level.
  - The full-screen promo: the picture fits inside the screen and is never stretched. A Close countdown, then an Install button.
  - The per-session cap with the 30-minute session rule.
  - Remote config.
  - Sticky A/B assignment.
  - Events kept on disk and sent at least once, with deduplication by `event_id`.
- **Native Android part:** a dependency-free Java `.aar` with the installed check (Android 11+ `<queries>`) and Play Store opening, with a web fallback. It has unit tests.
- **Sample and server:**
  - A sample scene with a server URL field.
  - A one-click APK build.
  - A fake server with every failure mode from section 7, switchable from a web page.
- **EditMode tests** for parsing, defaults, clamping, A/B split, sessions, backoff and the event queue.
- **iOS (Part B2 plan, then built):** `canOpenURL` installed check, the App Store sheet with a web fallback, the `LSApplicationQueriesSchemes` post-build step and a privacy manifest. Tested on the iOS Simulator only.
- **Docs:** integration guide, iOS plan (B2) and Part C answers.

## Not finished

- **No automated play-mode tests.** The UI and the runner are covered by manual testing against the fake server only.
- **No visual polish.** There are no animations, and only `still` creatives are supported. Other kinds of creative are skipped.

## Next, with more time

1. PlayMode tests that drive the runner against an in-process fake server, covering every failure mode.
2. A CI job that builds the `.aar`, runs both test suites and builds the APK on Unity 2020.3 and Unity 6.
3. Batched event upload (one request for many events) and gzip.
4. A remote kill switch per SDK version, sent in the promo answer.

## Decisions on the open cases (section 4)

| Case | Decision | Why |
| --- | --- | --- |
| `show: true` with `enabled: false` | Off. `enabled: false` wins: nothing shown (an open full-screen promo closes at once), no events sent, next request at `refresh_seconds`. Other setting changes that arrive while the promo is open wait until it closes. | `enabled` is the kill switch. A kill switch that another field can override is not one. |
| Weights not adding to 100 | Weights are relative. 30/30 is 50/50 and 1/3 is 25/75. Variants with weight ≤ 0, no name or a repeated name are dropped. | Never fail the whole answer over arithmetic. The intent of the weights is clear. |
| No experiment, or no usable variant | No experiment: icon top right, events carry empty `experiment_id` and `variant`. | Empty strings keep the event format the same, and the server can tell "not in a test". |
| Unknown `icon_position` | `top_right`. | It is the `control` position in the sample. |
| Missing `config` or missing fields | Defaults: enabled, level 0, close delay 3 s, 1 full-screen per session, refresh 300 s, retry 60 s. | Safe defaults. One full-screen per session errs on the side of the player. |
| Out-of-range numbers | Clamped: refresh 30 s–24 h, retry 10 s–1 h, close delay 0–30 s, cap ≤ 100. | A typo on the server (`refresh_seconds: 1`) must not turn millions of phones into a DDoS. |
| Items | The first item that can be shown and is not already installed. An item needs a valid package name, an http(s) icon and a `still` creative. | The server orders items; the plug-in only skips what it cannot show. |
| Cap reached for the session | The icon hides too. | The icon only leads to the full-screen promo. An icon that does nothing on tap is a broken button. |
| Variant stickiness | The variant is stored per experiment id, so later weight edits do not move existing players. A new id places everyone again. | Moving players mid-test would mix their data across variants. |

## Decisions on failures (section 7)

- **Time-outs:** the promo request has 5 s, events 10 s, pictures 15 s.
  - A 10 s slow server therefore counts as a failure, and the player sees no promo.
  - Everything runs in coroutines with `UnityWebRequest`, so nothing waits on the main thread.
- **Retries:** after a failure the next promo request waits `retry_seconds`, doubling with every further failure up to 15 min, with ±20 % jitter.
  - Events retry from 5 s up to 10 min the same way.
  - Jitter stops a fleet of phones from hitting a server that has just recovered in the same second.
- **What counts as failure:** an HTTP error, a time-out, a body over 256 KB, a body that is not a JSON object, or broken JSON. Pictures that fail to load (404, not an image, larger than 4096 px) mean nothing is shown, never a half-drawn promo. A 4xx on an event other than 408/429 drops that event, because it would fail forever.
- **Error events (beyond the brief):** when a promo cannot be shown, the plug-in queues an `error` event with a `reason` (`timeout`, `offline`, `http_<status>`, `bad_answer`, `missing_images`). Each reason is sent once per session, so a failing server is not flooded by retries. It uses the same queue as other events, so errors from an offline phone arrive once it is back online; a server that is down is better seen in its own logs.
- **Last good answer:** kept in memory for two refresh periods, so a single missed refresh does not make the icon flicker. After that the icon hides. It is **not** saved to disk, so a phone that is offline at launch shows nothing, as the brief asks.
- **Defensive code:**
  - Every public call, every coroutine step and every native call is wrapped in try/catch.
  - The game's own event handlers are called one by one, so a throwing handler cannot break the plug-in.
  - A watchdog restarts the fetch loop if it ever stalls.
- **The server URL** in the sample APK is a text field. It is saved on the device and applied without a restart.

## Checking that the A/B split is really 50/50 (section 5)

- Count distinct players per variant from the first event each player sends in the experiment, and run a chi-square goodness-of-fit test (a "sample ratio mismatch" check) against the configured weights. A p-value below about 0.001 means the split is broken, not unlucky.
- Repeat the check by app version, country and day. A mismatch that shows up in only one slice points to the cause, for example an old SDK version or one game.
- Events only start once a player reaches `icon_after_level`, so this check covers players who reached that level. To cover every assigned player, I would add the variant to the `/v1/promo` request.
