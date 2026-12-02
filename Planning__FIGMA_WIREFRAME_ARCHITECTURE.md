# Phase 5 — Figma wireframe architecture

**Status:** foundation established 13 November 2026. This is the accepted internal planning baseline, pending separate client validation. It does not approve inventory amendments or complete any product screen.

## Workspace

The existing, locally connected [SafarSaathi Figma Design file](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi) is the primary design workspace. The Figma Starter plan allows three pages in this file; eight requested areas are therefore represented by named pages and native sections.

| Area | Native location | Node |
| --- | --- | --- |
| Design overview and conventions | Page `00 • Overview and foundations` | [section](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=31-2) `31:2` |
| Foundations and design tokens | Same page | [section](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=31-12) `31:12` |
| Component library | Page `01 • Component library` | [core controls](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=28-2) `28:2`; [navigation and feedback](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=30-2) `30:2` |
| User journeys and navigation | Page `02 • Wireframe workbench` | [section](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=31-41) `31:41` |
| Android low-fidelity wireframes | Same page | [section](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=31-44) `31:44` |
| Web admin low-fidelity wireframes | Same page | [section](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=31-47) `31:47` |
| Scenario and state variations | Same page | [section](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=31-50) `31:50` |
| High-fidelity designs | Same page; reserved, empty | [section](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=31-53) `31:53` |

## Source of truth and naming

The 62 IDs and 14 owning modules remain those in [SCREEN_INVENTORY.md](SCREEN_INVENTORY.md) and [FEATURE_MODULES.md](FEATURE_MODULES.md). [DECISION_REGISTER.md](DECISION_REGISTER.md), including D33–D53, governs behavior; [SCREEN_DATA_MAPPING.md](SCREEN_DATA_MAPPING.md) and [DATA_SCHEMA_DEFINITIONS.md](DATA_SCHEMA_DEFINITIONS.md) govern data references. Earlier conditional wording in journeys and transitions is superseded by the confirmed decisions as described in [DATA_MODEL_VALIDATION_REPORT.md](DATA_MODEL_VALIDATION_REPORT.md). No original planning document is changed by this foundation.

Future product frame names use `[screen ID] · [short title] · [scenario ID] · [state]`. Group frames within the platform area by owning `M##` module. An Android or web frame with no existing screen ID is a demonstration or a proposed inventory amendment, never silently a new screen. Use `DEMO-` IDs only for validation fixtures. The [screen registry](FIGMA_SCREEN_REGISTRY.md) records one row for every existing screen ID and lists example frames separately.

## Feature packet workflow

For each Phase 6 packet, review its requirements and decisions, define a small synthetic scenario file, build the corresponding Android/admin states together, link actions in Figma, and update the registry with node IDs, scenario IDs and review status. Paired passenger, driver and admin views must use one consistent booking or entitlement record. Recheck server-controlled clocks, offline restrictions, and sensitive-data boundaries; prototype behavior is illustrative and never authority for those rules.

The first recommended module is **M01 Identity, language and role access**, paired with the relevant M14 recovery states in the first packet of [WIREFRAME_EXECUTION_PLAN.md](WIREFRAME_EXECUTION_PLAN.md). D42/D53 already settle A01 email/password and reset behavior; D43/D52 settle existing-screen privacy/help/deletion entry points while hosted content remains pending.

## Later visual phase

Promote the same screen frames and component instances: replace grayscale semantic values, approve brand assets and type, style the existing components, add required light/dark modes and accessibility evidence, then attach Android Compose and Vue implementation references. Retain screen IDs, scenario IDs, component relationships and node links. If the Starter plan's variable-mode or page limits obstruct that work, decide on a plan upgrade or documented single-mode alternatives at that phase.
