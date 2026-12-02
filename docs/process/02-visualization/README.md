# Step 2 — Visualization

Source files of the design canvas (low fidelity → high fidelity), seven portrait screens each:

| Screen | Low fidelity | High fidelity |
| --- | --- | --- |
| 01 Game, below icon level | `Main.dc.html` | `HifiGame.dc.html` |
| 02 Icon, control (top right) | `LofiIconRight.dc.html` | `HifiIconRight.dc.html` |
| 03 Icon, variant left | `LofiIconLeft.dc.html` | `HifiIconLeft.dc.html` |
| 04 Promo, landscape, countdown | `LofiPromoCountdown.dc.html` | `HifiPromoCountdown.dc.html` |
| 05 Promo, portrait, Close ready | `LofiPromoReady.dc.html` | `HifiPromoReady.dc.html` |
| 06 Install → store | `LofiStore.dc.html` | `HifiStore.dc.html` |
| 07 No promo, any failure | `LofiNoPromo.dc.html` | `HifiNoPromo.dc.html` |

`canvas.json` holds the layout and the per-screen notes that map each screen to requirement IDs in [01-REQUIREMENTS.md](../01-REQUIREMENTS.md).
