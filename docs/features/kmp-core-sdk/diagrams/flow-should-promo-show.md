# Should a promo show? (flowchart)
Traces to: FR-27, FR-30, FR-31, FR-47, FR-48, FR-55, FR-61, FR-62, FR-63, FR-82. Every decision here runs in the core; shells only render the result.

```mermaid
flowchart TD
    A[Level change, answer applied, session change or promo closed] --> B{SDK initialized with a valid URL?}
    B -- no --> X[No icon]
    B -- yes --> C{Good answer available, fresh or cached, younger than max age?}
    C -- no --> X
    C -- yes --> D{enabled true?}
    D -- no --> K[Kill switch: close open promo, hide icon, pause events] --> X
    D -- yes --> E{show true?}
    E -- no --> X
    E -- yes --> H{Server hold-out for this player?}
    H -- yes --> HO[Record holdout once per session] --> X
    H -- no --> F{Full-screen count below max per session?}
    F -- no --> X
    F -- yes --> G{level >= icon_after_level?}
    G -- no --> X
    G -- yes --> I{First item in answer order that is not installed?}
    I -- none --> X
    I -- found --> J{Icon and creative images cached and valid?}
    J -- no --> M[Record error missing_images once per session] --> X
    J -- yes --> S[Icon eligible: position from variant or server decision]
    S --> T{Already visible for this item?}
    T -- yes --> U[Keep it, no new seen]
    T -- no --> V[Show icon, record seen icon]
```
