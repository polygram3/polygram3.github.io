# Phase 5 — Figma component catalog

## M02 refinement — 16 November 2026

[Info/DetailItem](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=158-2365) is a new native component in the Cards/content section. Its vertical Auto Layout contains a label/status row, value row, optional description, and divider. Editable component properties are Label, Value, Description, Status, Action, and Icon; four Boolean properties independently show the optional description, status, leading icon, and trailing action. The master uses Light semantic variables for text, chip, action, and divider colors; approved, error, and info state tones use instance-level semantic overrides. The 60 instances across 20 M02 product-state frames replace repeated independent text groups. M01's Settings availability row and existing notices serve different layouts and were retained.

The component's labels and values are text properties for future language substitution. Existing approved M02 label keys used in instances are recorded in [the Figma text map](../DesignSystem/figma-text-map.json). Remaining scenario labels and data values need approved translations before a full Hindi preview.

**Current high-fidelity library (16 November 2026):** The three-page file uses `01 • Component library`. Button `28:9` and Text input `28:14` were moved into its Actions and Inputs sections without changing their IDs. Current M01 components include Language option `85:545`, Driver access summary `100:808`, Settings availability row `100:973`, Inline error notice `100:1062`, Admin text field `100:1256`, Inline success notice `100:1705`, Back control `126:1812`, and Brand hero `143:1835`. The other Phase 5 IDs below are historical references to content manually removed from the file. Do not recreate them merely to satisfy the old catalog. Shared component masters now use the single-mode Light semantic color variables; Dark values are in [the token source](../DesignSystem/tokens.json).

The local [component library page](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=27-4) contains 16 native, editable component families. They use Auto Layout. Variant axes are kept small until feature packets establish more needs. Material 3 and Simple Design System libraries were inspected for reference; this grayscale library is local and tailored to the planning contract.

| Family | Figma node | Initial variants or usage |
| --- | --- | --- |
| Button | [28:9](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=28-9) | Primary, Secondary, Disabled |
| Text input | [28:14](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=28-14) | Default, Error |
| Selection control | [28:19](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=28-19) | Unselected, Selected |
| Status label | [28:26](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=28-26) | Neutral, Approved, Attention |
| Loading indicator | [28:27](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=28-27) | Text placeholder, no animation yet |
| App bar | [30:3](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=30-3) | Title and context action |
| Bottom navigation | [30:6](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=30-6) | Three example destinations; final tabs require feature review |
| Admin side navigation | [30:10](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=30-10) | Queue, issues, bookings, settings |
| Card | [30:16](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=30-16) | Summary content |
| List item | [30:19](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=30-19) | Record and metadata |
| Dialog | [30:22](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=30-22) | Explicit confirmation |
| Bottom sheet | [30:26](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=30-26) | Task choices |
| Empty state | [30:31](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=30-31) | No records |
| Error state | [30:34](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=30-34) | Retry/recovery guidance |
| Approval state | [30:37](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=30-37) | Pending review with reason area |
| Permission state | [30:40](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=30-40) | Point-of-need rationale and defer path |

Component text is illustrative. A Phase 6 frame must override it with scenario values and the screen's approved actions. Do not interpret the example bottom-navigation tabs or placeholders as approved navigation changes. Build feature-specific variants only when an approved state requires them. Preserve these component IDs while changing low-fidelity styling into high-fidelity styling later.
