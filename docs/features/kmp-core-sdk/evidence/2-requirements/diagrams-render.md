Proof for: G2.4 flowchart + sequence diagrams present and rendering (02-srs.md §7)
Date: 2026-12-16   Commit/build: 8899e7dd19ed (diagram files unchanged since)   Produced by: local run on Games-MacBook-Pro-2.local, Claude desktop built-in browser (Chrome 156), Mermaid 11 from jsdelivr
How to reproduce: `python3 docs/features/kmp-core-sdk/evidence/2-requirements/mermaid-render-check.py docs/features/kmp-core-sdk/diagrams <tmp-dir>`, serve `<tmp-dir>` with `python3 -m http.server 8765 --bind 127.0.0.1`, open http://127.0.0.1:8765/ and read `window.results`

| Field | Value |
|---|---|
| Result | **PASS**: 7 of 7 Mermaid blocks rendered |
| Diagrams | 1 flowchart, 4 sequence diagrams, 2 state diagrams in 6 files |

## window.results (verbatim)
```json
{"mermaid":"11","results":[{"file":"flow-should-promo-show.md","block":1,"ok":true,"svgBytes":52350},{"file":"seq-event-delivery.md","block":1,"ok":true,"svgBytes":32150},{"file":"seq-future-host-load-show.md","block":1,"ok":true,"svgBytes":36110},{"file":"seq-icon-fullscreen-install.md","block":1,"ok":true,"svgBytes":44075},{"file":"seq-init-fetch.md","block":1,"ok":true,"svgBytes":39410},{"file":"state-answer-and-promo.md","block":1,"ok":true,"svgBytes":21185},{"file":"state-answer-and-promo.md","block":2,"ok":true,"svgBytes":19865}]}
```

## Note
A first run before commit found 2 parse errors (a `;` inside a sequence message ends the statement in Mermaid). They were fixed before commit 8899e7d; this result is from the committed files.
