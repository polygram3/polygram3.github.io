# M01 visual QA report — Phase 6B

**Review date:** 2026-11-14. Reviewed rendered native Figma frames from page `02 • Wireframe workbench` in the existing [SafarSaathi file](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi). The linked PNGs below are QA evidence; the editable source remains in Figma.

## Structural checks

- 43/43 product frames returned as vertical Auto Layout frames: 38 Android `360×800` and 5 A01 web `1440×900`.
- Each product frame contains existing component instances; no flattened image was used as a product screen and no new component variant was added.
- Scenario captions sit beside frames. The eight handoff stubs are outside the product-frame total.
- Neutral grayscale, consistent spacing and a primary-action hierarchy were observed on the sampled renderings. This is a low-fidelity review, not a contrast, touch-target or assistive-technology certification.

## Sampled rendering

| Area | Evidence | Result |
| --- | --- | --- |
| S01 English/Hindi | [English](m01-s01-qa.png), [Hindi](m01-s01-hi-qa.png) | Entry text and selection buttons fit; duplicate language labels remain a cleanup item. |
| S02 English/Hindi and error | [English](m01-s02-qa.png), [Hindi](m01-s02-hi-qa.png), [expired code](m01-s02-expired-qa.png) | Input, code and recovery states fit within Android bounds. |
| S03 name and failure | [Hindi](m01-s03-qa.png), [save failed](m01-s03-save-failed-qa.png) | Required name and failure are visible; error wording is repeated beside and inside the component. |
| S05 access and break | [approved](m01-s05-approved-qa.png), [break](m01-s05-break-qa.png), [failed break](m01-s05-break-failed-qa.png) | Distinct access states and primary actions visible. |
| S09 language | [Hindi](m01-s09-hi-qa.png) | Hindi labels fit; plain-text labels repeat selection controls. |
| A01 English only | [sign-in](m01-a01-signin-qa.png), [loading](m01-a01-loading-qa.png), [denied](m01-a01-denied-qa.png) | 1440×900 layout renders; default sign-in includes a “Checking staff access…” line that should be reserved for loading. |
| S04 permissions | [passenger Hindi corrected](m01-s04-pass-hi-fixed-qa.png), [driver GPS Hindi](m01-s04-gps-hi-qa.png) | A Hindi passenger line overflow was found in the [earlier render](m01-s04-pass-hi-qa.png); it was resized and the new render fits. |
| S07 resolver | [Hindi](m01-s07-hi-qa.png) | Protected-link recovery is visible and fits. |

## Corrections and open visual work

The S04 Hindi passenger permission description overflowed its text bounds in the first export. Its text box was increased and the corrected export shows no clipping. No other sampled frame showed cropped content or overlapping components.

The low-fidelity frames still contain redundant plain-text labels adjacent to some component labels (notably S01, S09, S03 error and S04 permission state). A01's default sign-in frame also shows a loading-status sentence too early. These are **open visual/content defects**, not approved copy decisions. They should be corrected before a design sign-off; the local bridge disconnected before final cleanup. The current file is useful for journey review, but the copy hierarchy needs refinement.

English/Hindi checks were sampled across core and support states, including the longer Hindi permission content. A01 followed the documented English-only scope. Assamese is pending approved translations. Exact touch target dimensions, screen-reader order, contrast and every variant's wrap behavior remain for Phase 6C validation. Existing variable binding could not be re-audited after the bridge disconnected. Figma desktop also displayed an unsynced-changes warning, so cloud persistence must be confirmed before relying on these exports as the saved file state.

## Phase 6C-2 full-frame review — 15 November 2026

The live local bridge exported **43/43** fixture-referenced product frames to [phase6c2-qa](phase6c2-qa/) and they were visually inspected in four contact sheets. The 38 Android frames remain 360×800; the five A01 frames remain 1440×900. Read-back found 253 direct children: 164 text nodes and 89 component instances. Every frame had at least one of each. All 43 direct-child layouts fit within frame bounds with no geometric overlap at the reference size; this calculation does not certify glyph-level clipping, responsive widths or nested instance contents. All 12 Hindi-bearing frames were included, with no obvious clipped or overlapped Hindi text in their rendered reference-size images. A01 stayed English-only.

| Finding | Frames / nodes | Current evidence | Resolution |
| --- | --- | --- | --- |
| Repeated language labels | S01 `37:47`, `37:87`; S09 `37:218`, `37:234`; S02 `37:40`, `39:441` | Plain text repeats selected/unselected component labels, lengthening the path to Continue/Save. | Open P1; retain one visible control label and verify pre-OTP interaction. |
| Repeated field/error wording | S03 `37:54`, `37:129`, `38:332`, `39:453`; S05 break failure `39:447`; S09 save failure `39:458` | Text sits above an instance showing the same value or message; Error state has a large mostly empty 145 px region. | Open P2; use one explanation and one action without changing fixtures. |
| Permission hierarchy | S04 `38:344`, `38:349`, `38:354`, `38:359` | The long passenger rationale is formatted as a heading, while action text repeats inside the 145 px Permission state and the primary button. The prior Hindi passenger overflow is no longer visible in the current render. | Open P2; use heading plus body rationale and a compact, non-redundant permission component. |
| Premature A01 loading message | Default `37:293`; loading `39:465` | The current default frame has no “Checking staff access…” line. It appears in the dedicated checking frame only. | Already absent at Phase 6C-2 inspection; no correction attributed to this pass. |
| Action targets presented as text | S01 privacy, S02 Change language/Edit number, S04 Open settings copy, S09 privacy/help/deletion, A01 Reset password | Several are 17–19 px text nodes without a demonstrated 48×48 Android target or verified keyboard/focus semantics. | Open P1. Use existing List item/Button or a measured link target; preserve approved hosted-content placeholders. |
| State clarity | S01 unresolved `37:78`; S07 `38:364`, `38:369` | Checking and resolved error/sign-in messages share a frame, weakening the loading/error distinction. | Open P2; separate the message and enabled action by actual state. |

**Corrections made this pass: 0.** The current desktop warns that changes will not sync; the local `.fig` copy passes archive integrity but has not been independently verified to contain the latest 43-frame state. The bridge subsequently disconnected. Native Figma edits and post-edit re-renders therefore remain blocked under the request's preservation condition. Three variable collections and 20 definitions were visible, but per-node binding completeness could not be certified. No shared component was modified or damaged.
