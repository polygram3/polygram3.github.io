# Phase 5 — Figma design foundations

**Current foundation (16 November 2026):** The live three-page file keeps `00 • Overview and foundations`, `01 • Component library`, and `02 • Designs`. The [SafarSaathi foundations board](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=126-1754) documents the approved logo assets, brand palette, Light and Dark semantic mappings, typography, dimensions, layout, accessibility and localization. [The token source](../DesignSystem/tokens.json) contains both palettes; Figma Starter has one Light semantic variable mode. The older grayscale details below describe the removed Phase 5 wireframe system and are retained only as history.

**Figma specimen:** [Foundations and design tokens](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=31-12) (`31:12`). These are low-fidelity conventions, not final brand approval.

| Rule | Android reference | Web admin reference |
| --- | --- | --- |
| Base frame | 360 × 800 dp reference; adapt to device width and system insets | 1440 × 900 px reference; fluid content |
| Content | 16 dp side insets; vertical Auto Layout | 240 px side rail, 24 px gutters; main content grows |
| Spacing | 4, 8, 12, 16, 24, 32 | Same neutral scale |
| Grid | 4 dp baseline; content follows safe area | 12-column content grid as a later alignment guide; rail stays separate |
| Type | Inter wireframe styles 12/14/16/20/24; source language strings must be tested | Inter wireframe styles 12/14/16/20/24; English admin |
| Targets | Minimum 48 × 48 dp for actionable Android controls | Clear focus/hover state and keyboard reachability |
| Responsiveness | Reflow content with Auto Layout; avoid fixed absolute child positions | Keep rail/content hierarchy; use wrapping or narrower panels as viewport changes |

Three local Figma variable collections contain 20 variables: `Wireframe / Gray` (10 colors), `Wireframe / Spacing` (6), and `Wireframe / Radius` (4). Six `Wireframe/*` text styles cover Caption, Body, Body strong, Label, Heading and Title. Native component fills, strokes, gaps and radii are bound to the relevant variables. The Starter file currently uses one `Value` mode; a future dark/light design will require plan-capability review before adding modes.

The grayscale values are `#FFFFFF` surface, `#F5F5F5` canvas, `#ECECEC` muted surface, `#202020` ink, `#626262` muted ink, `#B8B8B8` border, `#3B3B3B` action, `#FFFFFF` action ink, `#D9D9D9` disabled and `#696969` warning. Status meaning must also appear in words or icons, never color alone. For final design, check contrast of all text and controls, text scaling in Assamese/Hindi/English, logical focus order, screen-reader labels, motion reduction, touch size and error descriptions.

The repository contains planning documents and a client handoff, but no supplied logo/image library or original HTML ZIP. [UNRESOLVED_QUESTIONS.md](UNRESOLVED_QUESTIONS.md) UQ13 retains the asset and visual-fidelity input. Do not infer final colors or use the old prototype as verified behavior. SafarSaathi branding is reserved for the high-fidelity phase.
