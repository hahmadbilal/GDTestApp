# Init and fetch (sequence)
Traces to: FR-02, FR-04–FR-06, FR-10–FR-16, FR-20–FR-28, FR-49, FR-60–FR-62, FR-70, FR-71, FR-80.

```mermaid
sequenceDiagram
    autonumber
    participant G as Game (C#)
    participant U as Unity facade + bridge
    participant C as KMP core
    participant S as Platform services (HTTP, storage, files)
    participant B as Brain /v1/promo
    G->>U: Init(appKey, serverUrl)
    U->>C: init(appKey, url, level) on core thread
    U-->>G: returns at once (< 100 ms)
    C->>C: validate and normalize URL (invalid: stay idle)
    C->>S: first run? import v0.1 player id, variant, queued events
    C->>S: load cached answer and images (used at once if younger than max age)
    C->>S: installed check for build-time list
    C->>S: POST /v1/promo {app_key, player, installed, level, sdk_version, platform, host, capabilities}
    S->>B: HTTP request (5 s total timeout in core)
    alt 200 and valid JSON object
        B-->>S: answer
        S-->>C: body (<= 256 KB)
        C->>C: parse, sanitize (defaults, clamps, item rules, max 20)
        C->>S: save answer to disk cache, download images (15 s each)
        alt promo open and enabled true
            C->>C: hold settings until close
        else
            C->>C: apply settings, resolve variant, pick item
        end
        C->>C: next fetch in refresh_seconds
        C-->>U: state (icon file path, position or no icon)
    else timeout, offline, HTTP error, bad answer, stalled > 30 s
        C->>C: record error reason once per session
        C->>C: keep using the last good answer (memory or disk)
        C->>C: retry in retry_seconds x 2^(n-1), max 900 s, +-20 % jitter
        C->>C: late answer of an abandoned fetch is ignored
    end
```
