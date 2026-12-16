# Answer and promo lifecycle (state)
Traces to: FR-14, FR-16, FR-43, FR-45, FR-47–FR-49, FR-55, FR-60–FR-62. Updated in SRS v0.2: cached answer kept through failures; promo closes on background.

## Answer (fetch) lifecycle
```mermaid
stateDiagram-v2
    [*] --> Idle
    Idle --> Cached: cached answer and images on disk, younger than max age
    Idle --> Fetching: init with valid URL / refresh due / new session
    Cached --> Fetching: fetch as soon as the network allows
    Fetching --> Current: valid answer
    Fetching --> Backoff: timeout, offline, HTTP error, bad answer
    Fetching --> Fetching: watchdog 30 s (old answer ignored)
    Backoff --> Fetching: retry delay elapsed (last good answer still used)
    Current --> Fetching: refresh_seconds elapsed
    Current --> Expired: older than max age without a new answer
    Expired --> Fetching: retry
    Current --> Disabled: enabled false
    Disabled --> Fetching: refresh due
```

## Promo lifecycle
```mermaid
stateDiagram-v2
    [*] --> Hidden
    Hidden --> IconShown: eligible (seen icon)
    IconShown --> Hidden: not eligible (kill switch, show false, expired, level, cap)
    IconShown --> Countdown: icon tapped and cap not reached (seen fullscreen, OnPromoOpened)
    Countdown --> Closable: close_delay_seconds elapsed
    Countdown --> Closed: kill switch / app goes to background
    Closable --> Closed: kill switch / app goes to background
    Closable --> StoreOpen: Install (tapped)
    Closable --> Closed: Close or back
    StoreOpen --> Closed: store opened externally or iOS sheet dismissed
    Closed --> Hidden: closed event, OnPromoClosed, pending settings applied
```
