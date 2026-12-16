# Event delivery (sequence)
Traces to: FR-65–FR-69a, FR-48, FR-71.

```mermaid
sequenceDiagram
    autonumber
    participant C as KMP core
    participant Q as Durable event store (atomic file)
    participant H as HTTP
    participant E as Events endpoint /v1/events
    C->>C: event created (event_id, ts now)
    C->>Q: append off main thread (batched, max 500, oldest dropped)
    loop while queue not empty, enabled true, backoff elapsed
        Q-->>C: oldest event
        C->>H: POST /v1/events (10 s timeout)
        H->>E: request
        alt 2xx
            E-->>C: accepted
            C->>Q: remove event
        else 400 / 404 / 422 or other 4xx except 408, 429
            E-->>C: permanent rejection
            C->>Q: drop event
        else 408, 429, 5xx, timeout, offline, lost answer
            C->>C: keep event (same event_id), backoff 5 s to 600 s
        end
    end
    Note over Q: Write = temp file then atomic replace. On load, recover from temp if main file missing
```
