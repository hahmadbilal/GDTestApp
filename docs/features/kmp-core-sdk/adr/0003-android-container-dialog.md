# ADR-0003: Android full-screen container is a Dialog on the current Activity

**Status:** Accepted (2026-12-16) · **Decider:** Ahmad Bilal · **Design:** [03-design.md](../03-design.md) §7

## Context
FR-40–FR-46 need a native full-screen over the Unity game that survives configuration changes, handles back, and has documented pause behavior. SRS Q-6 asked: separate Activity or overlay in Unity's Activity.

## Options
1. **Full-screen `Dialog` attached to the current Activity** (used by the spike's native host).
2. Separate translucent `Activity`.
3. `View` added to Unity's decor view.

## Decision
Option 1. Unity's Activity declares `configChanges` for rotation, size and UI mode, so the Dialog stays attached through them (FR-44). The OS does not pause Unity (only a focus change), which matches iOS. No manifest entry is merged into games. The Dialog's own window receives back (FR-43). Process death needs no restore. Option 3 was rejected because Unity's view takes key and touch focus and the SDK would have to fight it for back and accessibility.

## Consequences
- `OnPromoOpened` fires in the Dialog's `onShow` (FR-46).
- Risk: whether Unity mutes audio on the focus change is checked on a device (spike #12) and written in the integration guide. If it is a problem, Option 2 is the fallback and this ADR is superseded.
- The container is owned by the Android shell, not by any Unity object (X-7).
