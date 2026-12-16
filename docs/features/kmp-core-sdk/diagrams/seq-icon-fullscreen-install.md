# Icon → full-screen → install (sequence)
Traces to: FR-07, FR-33, FR-34, FR-40–FR-47, FR-50–FR-53, FR-66, FR-67.

```mermaid
sequenceDiagram
    autonumber
    actor P as Player
    participant I as Unity icon button
    participant U as Unity bridge + dispatcher
    participant C as KMP core
    participant N as Native container (Android / iOS)
    participant St as Store (Play / App Store)
    participant G as Game (C#)
    C-->>U: icon eligible (file path, position)
    U->>I: show icon
    C->>C: record seen icon
    P->>I: tap icon
    I->>U: icon tapped
    U->>C: onIconTapped
    C->>C: check eligibility and session cap
    C->>N: show(creative file, close delay)
    N-->>C: shown
    C->>C: count full-screen for session, record seen fullscreen
    C-->>U: opened
    U->>G: OnPromoOpened (main thread, once)
    Note over N: Close hidden during countdown, back ignored
    alt Install
        P->>N: tap Install
        N->>C: install tapped
        C->>C: record tapped
        C->>St: open store page (launcher reports opened or failed)
        alt iOS in-app sheet
            St-->>C: sheet dismissed
        end
        C->>N: dismiss
    else Close after delay
        P->>N: tap Close or back
        N->>C: close tapped
        C->>N: dismiss
    end
    C->>C: record closed, apply pending settings
    C-->>U: closed
    U->>G: OnPromoClosed (main thread, once)
```
