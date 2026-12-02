# M01 handoff to the next Phase 6 packet

**Prepared:** 15 November 2026 (Asia/Kolkata)  
**M01 status:** Ready for Owner Approval — static functional wireframe. No formal approval recorded.  
**Next recommended module to plan:** **M02 — Driver application, vehicle review and renewal.**

## Position in the approved execution sequence

The [wireframe execution plan](WIREFRAME_EXECUTION_PLAN.md) places the **Eligibility and service area** packet immediately after the M01/M14 shared foundation. Its listed order is **M02, M03, M11 Free-pass branch, M04**. The [dependency map](FEATURE_DEPENDENCIES.md) makes M01 the prerequisite for M02 and M03; M02 supplies reviewed person/vehicle eligibility to M11 and M04, while M03 supplies town/service enablement to M04. M02 is therefore the first named module for the next **Phase 6A planning handoff**. The packet must be reconciled across M02/M03/M11/M04 before its final eligibility and duty states are approved. This handoff does not start any wireframe or dataset.

## M02 scope, screens and journeys

M02 covers one applicant/driver account, private person evidence, licence and Aadhaar review, vehicle RC and owner authorization, independent person/vehicle decisions, per-document correction, renewal/expiry and capacity approval. Passenger account access continues while application status changes. The next packet must show both applicant and admin views of the same review decision; no approval of a driver or vehicle is inferred from M01's boundary stubs.

| Screen | Owner / purpose | M01 entry or adjacent boundary |
| --- | --- | --- |
| D02 Apply to drive | M02 / begin or resume one driver profile | S05 no-profile path to D02 stub `38:417`. |
| D03 Driver identity evidence | M02 / profile, licence and masked Aadhaar evidence | D02/D05/D06; no completed M01 destination frame. |
| D04 Vehicle application | M02 / registration, RC, owner authorization and per-vehicle status | D02/D05/D06. |
| D05 Application and correction status | M02 / pending, approved, correction and renewal decision | S05 pending path to D05 stub `38:423`. |
| D06 Documents and renewals | M02 / warnings, replacement review and scope-specific expiry | D01/D05 and alerts. |
| A03 Driver evidence review | M02 / staff person-level decision with reason | A01 sign-in reaches only A02 stub `38:429`; A02 queue is later M13 shell. |
| A04 Vehicle/owner review and capacity | M02 / staff vehicle relation and capacity decision | A02/A03 queue handoff. |

The packet also coordinates **D01/D10** (M04), **D07/A12** (M11 Free-pass and admin mode), **A02** (M13 queue shell) and **A11** (M03 service-town settings) as dependency boundaries, not as M02-owned screens. M02 journey slices are **J03–J04** (apply, review, correct, approve/deny) and the eligibility input to **J05** (driver duty). M01's S01–S05/A01 identity, role and staff-access contracts are prerequisites. The [62-ID inventory](SCREEN_INVENTORY.md) and [module ownership map](FEATURE_MODULES.md) remain authoritative.

## Shared data and component reuse

Use the [Phase 4 schema contract](DATA_SCHEMA_DEFINITIONS.md) for E01 account and E02 passenger name context; **E03 driver**, **E04 driver application**, **E05 private evidence**, **E06 vehicle**, **E07 driver-to-vehicle approval**; and **E27 admin audit**, **E28 restriction** and **E36 staff identity** where review or eligibility demands them. M03's E08 town configuration, M11's E11–E13 pass policy/entitlement and M04's E09 duty shift are adjacent packet data, not M02 approval substitutes. Keep person and each vehicle relationship independent; owner mismatch requires authorization evidence; an approved vehicle is scoped to its driver relation. Do not put real Aadhaar digits or private evidence in design fixtures.

Reuse the existing [Figma component catalog](FIGMA_COMPONENT_CATALOG.md) rather than creating a new system: Button `28:9`, Text input `28:14`, Selection control `28:19`, Status label `28:26`, Loading indicator `28:27`, App bar `30:3`, Card `30:16`, List item `30:19`, Dialog `30:22`, Empty state `30:31`, Error state `30:34`, Approval state `30:37`, and Admin side navigation `30:10`. Permission/Bottom sheet components may be reused only where an M02 state needs them. Keep the existing component IDs and the M01 screen/frame IDs intact.

## Phase 6A dataset preparation requirements

Plan a **synthetic M02 record specification**, then scenario files under `Planning/scenarios/M02/` when the next phase is authorized. Follow the [scenario dataset contract](SCENARIO_DATASET_CONTRACT.md), carry `schemaContractVersion` **`Phase4-2026-11-13`** unless the schema is formally revised, and version each scenario explicitly. Reuse stable opaque account/driver/vehicle/evidence IDs across applicant and admin views. At minimum, specify: new/draft/submitted applicant; corrected licence evidence; approved person with car and e-rickshaw; mismatched owner with authorization; shared registration under two driver relationships; approved capacity; licence versus RC expiry and 30/7-day warnings; pending early renewal; scoped suspension; upload/review error. Pair the M02 examples with the packet's two town enablement combinations, Free-pass states and shift boundaries **only as dependency specifications**. No new records or fixtures are created in this handoff.

## Decisions and gates for M02

| Gate | Impact on the next packet |
| --- | --- |
| **UQ04 — Blocker** | Exact evidence fields and review criteria for D02–D05/A03–A04; owner authorization requirement is already part of the baseline. Draft labeled alternatives if necessary; do not finalize review criteria. |
| **UQ10 — Blocker** | Private evidence access, precise-location handling and retention. Required before final sensitive-evidence review approval. |
| **UQ16 — Design-dependent** | Initial records, staff identities and review runbook for A02–A04/D05–D06. |
| **UQ01–UQ03 — Blockers in adjacent packet** | Pass validity, Free/Paid transition and shift/pass-clock effects block final M11/M04 eligibility states, not M02 person/vehicle evidence drafting. |
| **UQ08 — Design-dependent in adjacent M03** | Actual town/stand content and service enablement affect M03/M04 examples. |
| **M01 carry-forward gates** | M01-018 OS return, M01-022 post-auth target resolution, M01-024 reset email, D43 hosted content, unresolved Settings fallback, cloud sync and runtime language/Back checks remain assigned in [M01 sign-off](M01_WIREFRAME_SIGNOFF.md). They are not reopened as M02 wireframe failures. |

**Readiness:** M02 Phase 6A **planning** is prepared as the next step once the owner acts on the M01 static sign-off and authorizes the next packet. Phase 6A should establish traces, states and the dataset specification; it creates no product frames. UQ04/UQ10 may be carried as labeled open branches during planning but block affected final M02 approval. Do not start Phase 6A, create datasets or draw M02 wireframes under this handoff.
