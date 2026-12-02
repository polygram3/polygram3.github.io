# M01 static functional wireframe sign-off record

**Status: Ready for Owner Approval**  
**Prepared:** 15 November 2026 (Asia/Kolkata)  
**Approval authority:** Project owner; no approval recorded in this document.  
**Design baseline:** [SafarSaathi · 02 Wireframe workbench](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=27-5), as locally verified in [Phase 6C-4 final validation](M01_PHASE6C4_FINAL_VALIDATION.md).

## Approval statement proposed to the owner

Approve the **static functional wireframe contract** for M01 Identity, language and role access, including its M14-owned S04/S07 support states only where they serve M01 scenarios. This covers the represented information, states, actions, guarded handoffs and English/Hindi review variants documented below. It records the 25-scenario disposition of **22 static Pass, 0 functional Fail, 3 Blocked by tooling**. The three blocked cases remain explicit future verification obligations. The approval does **not** certify prototype click-through, a real language preference write, Figma cloud persistence, full localization, high-fidelity design, external services, or production acceptance.

The owner may approve this exact scope after reviewing this record and its limitations. Until explicit approval, the module and registry remain **Ready for Owner Approval**. The later status **Approved — Static Functional Wireframe** must be entered only after that approval is received and recorded.

## Baseline and Figma references

The original **43 product frames** referenced by the M01 fixture set and **eight boundary stubs** were preserved. The 25 scenario fixtures contain 50 `figmaRefs`. Six additional S09 scenario variants were created without adding a screen ID or changing component definitions. Every listed node belongs to the existing SafarSaathi file; [the screen registry](FIGMA_SCREEN_REGISTRY.md) carries clickable links and ownership.

| Screen / owner | Existing fixture-referenced frame IDs in the approval baseline | Functional scope |
| --- | --- | --- |
| S01 / M01 | `37:47`, `37:78`, `37:83`, `37:87`, `37:74` | Launch, language start, restore, unresolved and expired session. |
| S02 / M01 | `37:40`, `39:435`, `37:94`, `39:441`, `37:100`, `37:112`, `37:106`, `37:118`, `37:124` | Phone OTP entry, verification examples, invalid/expired/rate/offline recovery. |
| S03 / M01 | `37:54`, `37:129`, `38:332`, `39:453` | Name setup, required input and save failure. |
| S05 / M01 | `37:175`, `38:338`, `37:188`, `37:194`, `37:182`, `39:447`, `40:497`, `37:200`, `37:206`, `37:212` | Role guard: applicant, approved, pending, break, underway, suspended and restricted states. |
| S09 / M01 | `37:227`, `37:218`, `37:234`, `39:458` | Restricted account, driver-origin language settings and Hindi save failure. |
| A01 / M01 | `37:293`, `39:465`, `37:304`, `37:288`, `37:299` | Staff sign-in, checking, denial, reset-requested and expired-session states. |
| S04 / M14 support | `38:344`, `38:349`, `38:354`, `38:359` | Passenger/driver permission denial and safe handoff wording for M01 scenarios. M14 module approval is separate. |
| S07 / M14 support | `38:364`, `38:369` | Protected-link sign-in-required state for M01-022. M14 module approval is separate. |

**Additional S09 variants:** passenger EN/HI `64:557`/`64:571`, active-ride EN/HI `64:585`/`64:599`, English save failure `64:613`, direct/interrupted-entry guard `67:660`, grouped in section `64:556`. **Boundary stubs, not completed screens:** P01 `38:411`, P02 `38:420`, D01 `38:414`, D02 `38:417`, D05 `38:423`, D10 `38:426`, D13 `38:432`, A02 `38:429`.

## Scenarios and represented journeys

All M01-001 through M01-025 fixtures are linked to at least one existing frame. The [final 25-row coverage matrix](M01_SCENARIO_COVERAGE_REPORT.md#phase-6c-4-final-static-reevaluation--15-november-2026) is the status source. M01-018, M01-022 and M01-024 are the three tooling-blocked scenarios; every other scenario has a static Pass. No blocked case was relabeled as a tested Pass.

| Journey slice represented by M01 fixtures | Screen / handoff scope |
| --- | --- |
| J01 account start and passenger access | S01→S02→S03/P01 with language, OTP and safe recovery variants. |
| J02 passenger entry boundary | Restored session to P01 stub; passenger workflow itself is later M05 scope. |
| J03–J04 driver application and role access boundary | S05→D02/D05/D01 stubs, with approved, pending, break, suspended and underway guards. |
| J05–J06 duty and active-work boundary | S05/S04→D10/D13 stubs; no M04/M07 workflow is approved here. |
| J11 staff access boundary | A01 sign-in, authorization example, denial, expiry and reset-requested state to A02 stub. |
| J12 current-state recovery boundary | S01/S02/S07 signed-out and stale-link entry, with server target resolution reserved for implementation. |

The S09 language route branches preserve passenger, driver or active-ride origin at the configured static level; failure remains in Settings. Hosted privacy/help/deletion items explicitly show unavailable states pending D43 approval. The approved screen inventory remains 62 IDs, and S04/S07 retain M14 ownership.

## Verified functional corrections

| Batch | Scenario IDs | Confirmed static correction |
| --- | --- | --- |
| 1 | M01-001, 007, 009 | Pre-OTP language controls and unavailable privacy state; rate-limit Edit number recovery; separate Auth error from recheck and route Retry to pending check. |
| 2 | M01-016, 017, 020 | Suspended passenger-return label matches P01; S04 OS handoff is explicit while manual pickup remains; denied staff returns to sign-in without A02 access. |
| 3 / Phase 6C-4 | M01-021, 023 | Origin-specific EN/HI S09 Save/Back, selected-language failure and guarded direct entry; restricted-account copy distinguishes new-work limits, existing obligations and passenger access, with deletion link unavailable. |

The [correction ledger](M01_FUNCTIONAL_WIREFRAME_APPROVAL_REPORT.md#eight-issue-correction-ledger), [failure register](M01_FUNCTIONAL_FAILURE_REGISTER.md), and [ten-case route matrix](M01_PHASE6C4_FINAL_VALIDATION.md#m01-021-route-and-state-checks) contain node-level evidence. The local bridge read back changed nodes/reactions and rendered affected frames. Phase 6C-4 had no new playable click-through evidence.

## Reuse and data baseline

The existing [16-family component library](FIGMA_COMPONENT_CATALOG.md) remains the source for Button, Text input, Selection control, Status label, Loading indicator, App bar, Bottom navigation, Admin side navigation, Card, List item, Dialog, Bottom sheet, Empty state, Error state, Approval state and Permission state. M01 primarily uses the form, selection, status, error, approval, permission and navigation families. Component IDs and definitions were preserved; example component text is not an approved product rule.

The scenario envelope follows [the dataset contract](SCENARIO_DATASET_CONTRACT.md): `schemaContractVersion` **`Phase4-2026-11-13`**, `scenarioVersion` **1** for all 25 M01 fixtures, [canonical dataset](scenarios/M01/canonical-records.json) `canonicalDatasetVersion` **1** with 35 synthetic records across 11 entity families, and [English/Hindi copy](scenarios/M01/copy.en-hi.json) `copyVersion` **1**. Entity fields and enum meanings come from [Phase 4 schema definitions](DATA_SCHEMA_DEFINITIONS.md); Figma text is a reviewed snapshot, not a live JSON binding. The synthetic dataset is design evidence, not production data. Assamese and full localization approval remain later scope.

## Carry-forward limitations and owner of next evidence

| Item | Current boundary | Future phase / responsible review |
| --- | --- | --- |
| M01-018 | Android OS Settings grant/denial, return to D10 and fresh GPS/duty guard untested. | **Implementation + Android device testing** in M14/M04 integration. |
| M01-022 | Post-auth target/membership re-resolution, stale/unauthorized fallback and Back guard untested. | **Implementation + integration/security testing** for M14 protected links. |
| M01-024 | External staff reset email delivery and valid return untested. | **Implementation + end-to-end testing** with provisioned staff identity. |
| D43 hosted destinations | Approved privacy/help/deletion URLs and support contact absent; unavailable states are deliberate. | **Product/content and compliance decision**, then implementation/link testing. |
| Settings unresolved return | Safe static containment exists; final fallback if re-resolution never succeeds is undecided. | **Product design decision** before implementation completion; then navigation testing. |
| Figma cloud sync | Desktop-local bridge read-back and recoverable local backup do not establish cloud persistence. | **Design operations verification** before relying on remote file state. |
| Language persistence and Android Back | S09 route properties and Figma `BACK` configured; E01 write and platform Back semantics untested. | **Implementation + Android navigation testing**; usable prototype playback if available. |
| Prototype and visual approval | Six older Phase 6B transitions were sampled; no Phase 6C-4 route playback, full localization, or high-fidelity review. | **Later prototype/high-fidelity design review**, separate from this static sign-off. |

## Owner decision record

| Field | Record |
| --- | --- |
| Proposed decision | Approve M01 as **Approved — Static Functional Wireframe** with the listed carry-forward limitations. |
| Current decision | **Pending explicit owner approval.** |
| Approver and date | — |
| Approval reference or conditions | — |
| Registry / tracker update after approval | Update M01 rows and module status only after the explicit approval is recorded; keep M14 support ownership and all runtime gates separate. |
