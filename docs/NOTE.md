# What I built and why

I used **Unity 6000.6.11f1** and tested the Android sample on a **Samsung Galaxy A57 (SM-A576B)**.

## What's finished

The plug-in handles server requests, remote settings, the level-gated icon, full-screen promos, sticky A/B assignment and session limits. The game uses `Init`, `SetLevel`, `OnPromoOpened` and `OnPromoClosed`; it stays responsible for pausing and resuming its own gameplay.

The native Android library checks our known game packages and opens Google Play, with a web fallback. The sample has an editable server URL, and the fake server lets me switch failure modes and settings while the app runs. Events are saved locally and retried with the same `event_id`; the server drops duplicates.

The [test results](process/06-TEST-RESULTS.md) record **138 passing tests**, including 37 PlayMode tests. The [phone screenshots and captioned demo](proof/README.md) show the promo flow, server failures, recovery and live setting changes. The APK and Unity package are available in [v0.1.0](https://github.com/hahmadbilal/GDTestApp/releases/tag/v0.1.0).

I also built the iOS native bridge and store fallback. I'm primarily an Android engineer: I tested that flow on the Simulator, but the actual App Store screen and installed-game detection still need a real iPhone.

## What still needs work

Some Android checks remain unverified on the phone: the installed-game request contents, offline-at-launch behaviour and server-URL persistence after restart. The UI is basic and supports only still images. A Kids-category parental gate and install attribution are not implemented.

With more time, I'd finish those device checks, add CI across the supported Unity versions, batch event uploads and make the kill switch target specific SDK versions.

## Decisions on remote settings

| Case | My choice |
| --- | --- |
| `show: true`, but `enabled: false` | Disable wins. Hide the icon, close any open promo, pause event sending and wait until the next refresh. Other setting changes wait until the promo closes. |
| Weights don't total 100 | Treat them as relative weights: 30/30 gives a 50/50 split. Drop invalid or duplicate variants. |
| No usable experiment | Put the icon top-right and send empty experiment/variant values. An unknown position also falls back to top-right. |
| Missing settings | Use defaults: level 0, close delay 3 s, one full-screen per session, refresh 300 s and retry 60 s. |
| Bad numbers | Clamp refresh to 30 s–24 h, retry to 10 s–1 h, close delay to 0–30 s and the session cap to 100. |
| Choosing an item | Use the first valid, uninstalled item in the server's order. Skip unsupported creatives; iOS also needs an `app_store_id`. |
| Session cap reached | Hide the icon too, so it doesn't become a button that does nothing. |
| Experiment weights change | Keep existing assignments. A new experiment ID assigns players again. |

## When something fails

Requests run through `UnityWebRequest` coroutines. Timeouts are **5 s for promos, 10 s for events and 15 s for images**. Failed promo requests retry with exponential backoff, capped at 15 minutes, with ±20% jitter; events retry from 5 seconds up to 10 minutes.

Bad responses or missing images don't leave a half-loaded promo on screen. Responses over 256 KB and images over 4096 pixels are rejected. Permanent event errors (4xx except 408/429) are dropped; temporary failures stay queued. An `error` event records each failure reason once per session.

I keep the last valid answer in memory for two refresh periods, then hide the promo. Nothing is cached to disk, so an offline launch shows no promo. Game callbacks are isolated, and a watchdog replaces stalled fetches and ignores their late answers.

## How I'd check the A/B split

I'd count each player once per experiment and compare the totals with the configured weights using a sample-ratio check. A very small p-value would prompt investigation, rather than prove the assignment is broken. I'd also compare results by game, version and day. Current events only cover players eligible to see a promo; checking every assignment would need separate assignment reporting.
