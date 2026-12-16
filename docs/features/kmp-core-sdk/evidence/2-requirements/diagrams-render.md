Proof for: G2.4 flowchart + sequence diagrams present and rendering (02-srs.md §7)
Date: 2026-12-16   Commit/build: 7891099 (SRS v0.2 diagrams)   Produced by: local run on Games-MacBook-Pro-2.local, Claude desktop built-in browser (Chrome 156), Mermaid 11 from jsdelivr
How to reproduce: `python3 docs/features/kmp-core-sdk/evidence/2-requirements/mermaid-render-check.py docs/features/kmp-core-sdk/diagrams <tmp-dir>`, serve `<tmp-dir>` with `python3 -m http.server 8765 --bind 127.0.0.1`, open http://127.0.0.1:8765/ and read `window.results`

| Field | Value |
|---|---|
| Result | **PASS**: 7 of 7 Mermaid blocks rendered |
| Diagrams | 1 flowchart, 4 sequence diagrams, 2 state diagrams in 6 files |

## window.results (verbatim)
```json
{"mermaid":"11","results":[{"file":"flow-should-promo-show.md","block":1,"ok":true,"svgBytes":52381},{"file":"seq-event-delivery.md","block":1,"ok":true,"svgBytes":32150},{"file":"seq-future-host-load-show.md","block":1,"ok":true,"svgBytes":36110},{"file":"seq-icon-fullscreen-install.md","block":1,"ok":true,"svgBytes":44075},{"file":"seq-init-fetch.md","block":1,"ok":true,"svgBytes":40102},{"file":"state-answer-and-promo.md","block":1,"ok":true,"svgBytes":23834},{"file":"state-answer-and-promo.md","block":2,"ok":true,"svgBytes":21042}]}
```

## History
- 8899e7d (SRS v0.1): 7 of 7 rendered after fixing 2 parse errors before commit (`;` inside sequence messages).
- 7891099 (SRS v0.2): rerun after the flowchart, init sequence and state diagrams changed for the cache and background rules. 7 of 7 rendered.
