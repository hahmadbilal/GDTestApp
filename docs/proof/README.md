# Proof — the plug-in running on a real phone

Captured on 3 Dec 2026 from `main` at `acb9b76`.

| | |
| --- | --- |
| Phone | Samsung Galaxy A57 (SM-A576B), Android, USB debugging |
| Build | `unity/Builds/GDPromoSample.apk`, Unity 6000.6.11f1, IL2CPP ARM64 |
| Server | `python3 server/fake_server.py` on a Mac, reached by the phone over the internet through a Cloudflare quick tunnel (`https://…trycloudflare.com`) |
| Evidence | Phone screenshots (`adb exec-out screencap`), the plug-in's `[GDPromo]` log lines (`adb logcat`), and the server's `/admin` page |

The phone's player was placed in the `left` variant of the `icon_position_test` experiment, so the icon shows top-left.

## Video

https://github.com/user-attachments/assets/dd57c4a1-6743-4ac0-b578-a0bd9bfacc78

**[20-demo-video.mp4](20-demo-video.mp4)** — 3 min 39 s, 1920×1080, no sound. The phone's screen recording is on the left; the right side says what is being shown, the server's mode and the plug-in's log lines.

[<img src="20-demo-video-poster.png" width="720">](20-demo-video.mp4)

1. Promo working: level gate, full-screen promo with Close countdown, Install opens Google Play, session cap
2. Server failures: slow, HTTP 500, broken JSON, missing pictures — no promo, game keeps running at 60 FPS
3. Server down, then started again: the promo comes back by itself, without restarting the game
4. A setting changed on the server: the icon moves from top-left to bottom-left on the next refresh, no rebuild
5. Kill switch (`enabled: false`): the promo is switched off on the next refresh
6. Events on the server, including `error` events and a dropped duplicate
7. Automated test totals

Waiting for the next refresh is sped up (2× or 4×, marked on screen); everything else is real time.

## 1. Promo working

| Level 0: no icon | Level 3: icon appears | Promo opens, Close counts down | Close available |
| --- | --- | --- | --- |
| <img src="01-level0-no-icon.png" width="190"> | <img src="02-level3-icon.png" width="190"> | <img src="03-fullscreen-countdown.png" width="190"> | <img src="04-fullscreen-close-ready.png" width="190"> |

| Closed: game resumes | Install opens Google Play | Session cap (2) reached: icon gone |
| --- | --- | --- |
| <img src="05-closed-game-resumed.png" width="190"> | <img src="06-install-opens-play-store.png" width="190"> | <img src="07-session-cap-reached.png" width="190"> |

- The icon waits for `icon_after_level: 3` and sits where the variant says.
- The landscape creative is shown whole, never stretched; only Close and Install are drawn on top.
- Close appears after `close_delay_seconds: 3`, with a countdown.
- Install opens the Play Store app for `com.example.game2`. "Item not found" is expected: it is a placeholder package from the brief.
- After `max_fullscreen_per_session: 2` promos, the icon stays hidden for the session.
- Plug-in log for this run:

```
[GDPromo] configured for https://therapist-teenage-masters-lists.trycloudflare.com
[GDPromo] event seen (icon) for item 412
[GDPromo] event seen (fullscreen) for item 412
[GDPromo] event closed (fullscreen) for item 412
[GDPromo] event seen (icon) for item 412
[GDPromo] event seen (fullscreen) for item 412
[GDPromo] event tapped (fullscreen) for item 412
```

## 2. Server failures — the game keeps running, no promo

Each case was set on `/admin`, then the app was started and taken to level 3. Every screen shows **Level 3, no promo, 60 FPS**.

| Slow (10 s) | HTTP 500 | Broken JSON | Missing pictures | Server down |
| --- | --- | --- | --- | --- |
| <img src="08-slow.png" width="150"> | <img src="09-error500.png" width="150"> | <img src="10-broken-json.png" width="150"> | <img src="11-missing-images.png" width="150"> | <img src="12-server-down.png" width="150"> |

What the plug-in logged:

| Case | Log |
| --- | --- |
| Slow | `promo request failed: 0 Request timeout` → `event error (timeout)` → `next promo request in 71s` |
| HTTP 500 | `next promo request in 51s` → `event send failed (HTTP/1.1 500 Internal Server Error), retry in 4s`; the events endpoint also fails in this mode, so events stay queued |
| Broken JSON | `promo answer rejected: invalid JSON: … Missing a closing quotation mark in string.` → `event error (bad_answer)` |
| Missing pictures | `image …/does-not-exist-icon.png failed: HTTP/1.1 404 Not Found` → `promo pictures could not be loaded; nothing will be shown` → `event error (missing_images)` |
| Server down | Cloudflare answers 502 → `event send failed (HTTP/1.1 502 Bad Gateway), retry in 6s` |

**Recovery without a restart.** The server was started again while the app kept running. On its next scheduled retry (47 s later) the icon came back, and the `http_502` error recorded while the server was down was delivered from the queue.

<img src="13-recovered-after-server-back.png" width="190">

## 3. Settings changed on the server, no rebuild

| Before: `left` variant at `top_left` | After saving `bottom_left` on `/admin` |
| --- | --- |
| <img src="14-setting-before-top-left.png" width="190"> | <img src="15-setting-after-bottom-left.png" width="190"> |

The change was saved at 22:04:53; the app picked it up on its next refresh (`refresh_seconds: 60`) and moved the icon, without a restart.

**Kill switch.** Switching the server to answer `config.enabled: false` removed the icon on the next refresh. Recorded on the phone: [19-kill-switch-live.mp4](19-kill-switch-live.mp4) (80 s, the icon disappears about 45 s in).

<img src="16-kill-switch-enabled-false.png" width="190">

## 4. Events on the server

The `/admin` page after the runs above. Counters: **8 promo requests, 11 events, 4 errors, 1 duplicate dropped** (a resent event recognised by its `event_id`).

<img src="18-admin-recent-events.png" width="900">

- `seen` (icon and full-screen), `closed` and `tapped`, each with item 412 and the experiment and variant.
- `error` events with their reason: `http_502` (server down), `bad_answer`, `missing_images`, `timeout`. Errors raised before the app had any answer carry no experiment or variant.
- Every event has its own `event_id` and the same anonymous `player` id.

Full page, including the live settings editor and the exact answer the game gets: [17-admin-page.png](17-admin-page.png).

## 5. Automated tests

From [../process/06-TEST-RESULTS.md](../process/06-TEST-RESULTS.md):

| Suite | Result |
| --- | --- |
| Unity EditMode | 69 / 69 passed |
| Unity PlayMode | 37 / 37 passed |
| Fake server | 27 / 27 passed |
| Android library | 5 / 5 passed |
| **Total** | **138 / 138 passed** |

## Not shown here

- **iPhone:** iOS was built and checked on the Simulator only; the in-game App Store sheet needs a real iPhone.
- **Phone offline at launch:** covered by PlayMode tests, not captured on the phone.
- **Narration:** the video has on-screen captions but no voice-over.
