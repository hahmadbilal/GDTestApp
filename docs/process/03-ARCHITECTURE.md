# Step 3 — Architecture

## 1. Happy path (sequence)

```mermaid
sequenceDiagram
  autonumber
  participant G as Game
  participant A as GDPromo
  participant R as Runner
  participant N as Native
  participant S as Server
  participant V as PromoView
  participant Q as EventQueue

  G->>A: Init(appKey, url)
  A->>R: GetOrCreate().Configure()
  A-->>G: returns at once
  R->>N: GetInstalledPackages()
  R->>S: POST /v1/promo (app_key, player, installed, level)
  S-->>R: 200 JSON
  R->>R: Parse + sanitize, assign variant
  R->>S: GET icon, GET creative
  G->>A: SetLevel(3)
  R->>V: ShowIcon(position)
  R->>Q: seen (icon)
  V->>R: icon tapped
  R->>V: ShowFullscreen(creative, close_delay)
  R->>Q: seen (fullscreen)
  R-->>G: OnPromoOpened
  alt Install
    V->>R: Install tapped
    R->>Q: tapped
    R->>N: OpenStore(item)
  else Close (after countdown)
    V->>R: Close tapped
    R->>Q: closed
  end
  R-->>G: OnPromoClosed
  Q->>S: POST /v1/events (one by one, retried)
```

---

## 2. Icon visibility and `seen`

```mermaid
flowchart TD
  R[[RefreshIcon]] --> C1{settings and enabled and show and items?}
  C1 -- no --> HIDE
  C1 -- yes --> C2{icon + creative textures ready?}
  C2 -- no --> HIDE
  C2 -- yes --> C3{full-screen closed?}
  C3 -- no --> HIDE
  C3 -- yes --> C4{"level ≥ icon_after_level? · E-31"}
  C4 -- no --> HIDE
  C4 -- yes --> C5{"shown this session < max_fullscreen_per_session? · E-32"}
  C5 -- no --> HIDE
  C5 -- yes --> SHOW[ShowIcon at variant corner]
  SHOW --> NEW{"was hidden before, or item changed? · E-33"}
  NEW -- yes --> SEEN[track seen · icon]
  NEW -- "no (refresh kept it) · E-34" --> NOSEEN([no event])
  HIDE[hide icon · mark not visible]
```
