# Future host load → show (sequence, extension path)
Traces to: FR-90–FR-96. Built later (ad SDK / MAX adapter feature); required now as the API shape plus a test host.

```mermaid
sequenceDiagram
    autonumber
    participant M as Host (MAX adapter, native app or test host)
    participant C as KMP core (sdk API)
    participant K as Consent + signal providers
    participant B as Brain
    participant R as Renderer registry (native)
    participant Me as Measurement hook
    M->>C: load(placement, format)
    C->>K: allowed signals for this request
    K-->>C: signals that passed consent
    C->>B: POST /v1/promo (capabilities, signals)
    B-->>C: answer (decision, creative type, tracking)
    alt format and creative type supported, assets cached
        C-->>M: ready
        M->>C: show(placement)
        C->>R: renderer for creative type
        R-->>C: shown
        C->>Me: impression
        C-->>M: opened
        R->>C: click / close
        C->>Me: click, store open
        C-->>M: closed (and reward for rewarded, later)
    else unsupported or failed
        C-->>M: failed(reason)
    end
```
