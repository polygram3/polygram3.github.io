# Phase 5 — Figma prototype conventions

Use Figma `On click → Navigate to` for approved screen-to-screen routes, `Back` for return, `Open overlay` for a simple dialog or bottom sheet, and `Change to` for a component variant where the state change is local. The [transition specification](SCREEN_TRANSITIONS.md) supplies guards and outcomes; D33–D53 supersede its older conditional wording. A prototype link demonstrates a route, not a server-authoritative mutation.

| Case | Representation |
| --- | --- |
| Button action | Link to the approved destination or a labeled result frame; do not imply a write succeeded before confirmation. |
| Back | Return to source while retaining active requests/bookings; dismissing a task surface means no mutation. |
| Dialog/bottom sheet | Overlay with explicit confirm/cancel actions; preserve the parent screen ID. |
| Form/loading/error | Component variants or separate states of the same screen ID. |
| Role and approval | Separate labeled scenario frames, with current eligibility and reason visible. |
| Success/failure/offline | Link to distinct outcome frames when Figma cannot simulate the server clock, state race, or reconnect. Include action ID/current-state annotations where relevant. |
| External surface | Label as `EXT` and show the return route; never assign a SafarSaathi screen ID to OS permission, email reset, maps, share, hosted legal/deletion page or gateway UI. |

Prototype frames use `[screen ID] · [title] · [scenario ID] · [state]`; hotspot names use `[action] → [destination]`. A modal or state variant retains its parent ID. Use separate frames for 45-second request expiry, versioned fare, atomic seat races, T−15 cutoff, pass/shift expiry, offline reconciliation, and staged deletion; these cannot be faithfully executed as business logic by a Figma prototype. Current server state always wins over an old notification or cached image. Do not expose PIN or participant phone details in export/public scenario frames.

The demonstration has an [Android entry frame](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=32-2) with a native Button instance that navigates to an [Android state frame](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=32-18); the second frame's button uses Figma Back. These are prototype-capability tests only.
