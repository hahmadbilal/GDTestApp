Proof for: G3.4 architecture diagram present and rendering (03-design.md §2b)
Date: 2026-12-16   Commit/build: 5ed5e3d (03-design.md v1.0)   Produced by: local run on Games-MacBook-Pro-2.local, Claude desktop built-in browser, Mermaid 11 from jsdelivr
How to reproduce: copy `docs/features/kmp-core-sdk/03-design.md` into an empty folder `<d>`, run `python3 docs/features/kmp-core-sdk/evidence/2-requirements/mermaid-render-check.py <d> <out>`, serve `<out>` with `python3 -m http.server 8766 --bind 127.0.0.1`, open http://127.0.0.1:8766/ and read `window.results`

| Field | Value |
|---|---|
| Result | **PASS**: 1 of 1 Mermaid block rendered |
| Diagram | Component diagram: Unity game, Android and iOS shells and bridges, KMP core layers, server, stores, future hosts; trust boundaries listed under it |

## window.results (verbatim)
```json
{"mermaid":"11","results":[{"file":"03-design.md","block":1,"ok":true,"svgBytes":39855}]}
```

Note: the first render showed Unity's iOS bridge going through the Swift facade, which contradicted ADR-0009. The diagram was corrected (ObjC++ bridge and shell call `:sdk` directly; Swift facade only for native hosts) and rendered again; the result above is from the corrected version committed in 5ed5e3d.
