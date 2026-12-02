# M01 manual journey test plan — Phase 6C-3

> The per-scenario findings below are the pre-correction test baseline. For current statuses and changed node destinations after the three correction batches, use the [scenario coverage update](M01_SCENARIO_COVERAGE_REPORT.md) and [approval report](M01_FUNCTIONAL_WIREFRAME_APPROVAL_REPORT.md). M01-021 Save has no reaction pending an origin-aware strategy; do not interpret the old D01 destination in row 021 as current.

**Scope:** existing [SafarSaathi workbench](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=27-5), 25 fixture scenarios, 43 product frames, eight labeled boundary stubs. Use the current editable local document and the scenario JSON fixtures; preserve all IDs. **The player currently renders black**, so the first procedure is a manual **edit-mode inspection**, not a playback test. Do not repeatedly reopen the failed player without new diagnostic evidence.

## Review procedure and evidence ledger

1. In the current Figma desktop document, open page `02 • Wireframe workbench` (`27:5`). For each row below, select the existing frame by its node ID. Inspect visible copy, selection/input state, component instances, role/fixture caption, and any clipping that would hide an action. Compare with its [scenario fixture](scenarios/M01/) and [navigation contract](M01_NAVIGATION_AND_STATES.md).
2. Select each named action node, open Figma's Prototype panel, and record its trigger, destination and destination frame name. For unconnected actions, record **missing configuration**. For `EXT`, record the approved URL/contact if available, or **external decision pending**. Check both English and Hindi frames where listed. A boundary stub proves only the handoff, not the destination module.
3. For every scenario, record eight checks: **I** required information, **A** action, **N** navigation, **R** business rule, **E** error/recovery, **D** approved fixture data, **P** role permission, **L** language. Use `Pass`, `Fail`, `Blocked by tooling`, `Blocked by external decision`, or `Deferred visual refinement`, with a frame/action ID and one sentence of evidence for each non-pass. A static Pass is a wireframe assertion only.
4. When the player renders usable controls again, start each entry frame and click the action sequence below. Record actual start/destination node IDs, Back behavior, screenshot/time, tester and result separately from the configuration ledger. Until then record **playback not tested** for all Phase 6C-3 rows. Do not infer success from a changed URL while the canvas is black.
5. Test real Firebase Auth, E01/E02/E03/E36 guards, OS settings, external email, hosted pages, network loss and browser/Android Back only in an appropriately provisioned implementation or service simulation. Record those as separate runtime evidence; do not say Figma tested them.

**Current evidence split:** screen/fixture logic: 43/43 frame IDs and 50 fixture refs resolved locally, with the failures listed in [coverage](M01_SCENARIO_COVERAGE_REPORT.md); interaction configuration: 41/41 local reactions read back, though some are semantically wrong; playback in Phase 6C-3: **0/41**; historical Phase 6B: six selected transitions passed; player: black/tool-blocked. Cloud save: unverified.

## Scenario-by-scenario edit-mode and later click-through checklist

Use the [coverage report](M01_SCENARIO_COVERAGE_REPORT.md) for all frame links and the [prototype validation](M01_PROTOTYPE_VALIDATION.md) for the full 41-action source/destination table. A `→` below means **expected configuration** or a later click to attempt, not a Phase 6C-3 played result.

| Scenario | Start and action sequence to inspect / later play | Expected decision, data, role and language check | Current result / additional test |
| --- | --- | --- | --- |
| 001 | EN S01 `37:47`: language choices, privacy, Continue `37:72→37:40`; S02 Send `37:66→39:435`. | Device `en`, English selected; privacy before OTP, pre-OTP language choice, masked phone; no account access yet. | **Fail:** language/privacy actions missing. D43 URL pending. |
| 002 | HI S01 `37:87`: Continue `37:159→39:441`; Send `40:487→37:94`; Verify `37:163→37:54`; Save `37:68→38:411`; inspect required `37:129` and save-failed `39:453`. | New `u-new`, E02 absent until nonempty name save; Hindi copy/phone token and P01 handoff. | Static Pass; runtime Auth/save untested. Repeated labels deferred. |
| 003 | Restoring S01 `37:74`, Continue `37:157→38:411`. | Active `u-pass` E01/E02, passenger P01; failed Auth must go safe S02. | Static Pass; actual session recheck later. |
| 004 | Returning HI verify `37:100`, Verify `37:161→38:411`. | Named passenger; masked phone, Hindi, no S03. | Static Pass; Auth/E02 recheck later. |
| 005 | Invalid S02 `37:112`, retry `37:165→39:435`. | Error, editable code/retry, no protected access. | Static Pass; provider invalid result later. |
| 006 | Expired S02 `37:106`, new challenge `37:167→39:435`. | Resend only when allowed; no invented countdown/OTP length. | Static Pass; configured provider eligibility later. |
| 007 | Rate-limited S02 `37:118`; inspect `37:122` Edit number and disabled `37:169`. | No new code while limited; enabled Edit number/Back to S02/S01. | **Fail:** recovery action absent. |
| 008 | Offline S02 `37:124`, Retry `37:171→37:40`. | Connection error, no offline verification, safe phone entry. | Static Pass; reconnect behavior later. |
| 009 | S01 unresolved `37:78`, Retry `37:153→37:83`; compare pending `37:74`. | Reopened Auth unknown; retry must recheck before S03/P01/S02, with no private data. | **Fail:** mixed state and wrong destination. |
| 010 | S01 expired `37:83`, Sign in `37:155→37:40`. | Cached `u-pass` without valid Auth; Back must not reveal P01. | Static Pass; Android Back guard later. |
| 011 | Pending S05 `37:188`, status `37:278→38:423`. | `u-pending`; D05 status, passenger access, no D01 work. | Static Pass; server E03/E04 guard later. |
| 012 | No-profile S05 `37:194`, apply `37:270→38:417`. | Same E01 UID, no E03; D02 application, no second account. | Static Pass; account continuity later. |
| 013 | Approved S05 `37:175`, switch `37:274→38:414`; HI sample `38:338`, `38:396→38:414`. | `u-driver` approved E03/E07; D01 entry does not grant vehicle/pass/duty. | Static Pass; owning-module gates later. |
| 014 | Break S05 `37:182`, confirm `37:272→40:497`, passenger `40:502→38:411`; failed `39:447`, retry `40:485→37:182`. | `u-duty` idle; only confirmed break permits P01; failed write retains driver context. | Static Pass; server break confirmation later. |
| 015 | Underway S05 `37:200`, return ride `37:268→38:432`. | `u-underway` cannot switch to passenger or hide ride via Back. | Static Pass; active-work/Back runtime guard later. |
| 016 | Suspended S05 `37:206`, CTA `37:276→38:411`. | Driver access denied; passenger P01 available, D05 status if supplied. | **Fail:** CTA label “Stay here” contradicts P01. |
| 017 | Passenger denied S04 EN `38:344` and HI `38:349`; manual `38:398`/`38:394→38:420`; inspect Open settings text. | Manual pickup remains usable in both languages; OS grant never inferred. | **Fail:** settings action inert. Duplicate copy deferred. |
| 018 | Driver GPS denied S04 EN `38:354`, HI `38:359`; inspect Open settings `38:400`/`38:404`. | No new duty without GPS; OS grant returns to D10 for current recheck. | **Blocked by tooling:** OS round trip and D10 guard require runtime. |
| 019 | A01 `37:293`, Sign in `38:325→39:465`, checking→A02 `38:429`. | Individual staff email/password; E36 enabled before A02. English only. | Static Pass; actual staff Auth/E36 later. |
| 020 | Denied A01 `37:304`, inspect `38:323` and browser Back. | E36 disabled blocks A02; retry/back reaches A01 sign-in. | **Fail:** no configured recovery. |
| 021 | EN S09 `37:218`, HI `37:234`, language `37:266→37:234` and `37:264→37:218`; Save `37:284`/`37:282→38:414`; failure `39:458`, retry `40:489→37:218`. | Save preference, return exact P01/D01/active origin; failure stays S09/selected language; hosted items follow D43. | **Fail:** D01 hardwire, language recovery and inert links. D43 pending. |
| 022 | Protected S07 EN `38:364`, HI `38:369`; Continue `38:406→37:40` / `38:408→39:441`; sign in then re-resolve opaque target. | No stale payload; current owned target or safe P01/D01; Back safe. | **Blocked by tooling:** post-Auth server resolution. Mixed checking/sign-in copy needs correction. |
| 023 | Restricted S05 `37:212`, passenger `37:280→38:411`; S09 `37:227`, deletion item `37:261`, return `37:286→38:411`. | D52 blocks new work after verified restriction, preserves existing obligations for review; request accepted even with obligations via hosted path. | **Fail:** ambiguous copy, CTA mismatch, inert request. D43 URL pending. |
| 024 | A01 reset `38:331→37:288`, inspect requested-state copy and return. | No admin access before fresh Auth; email reset is external, English only. | **Blocked by tooling:** email delivery and link return need provisioned runtime. |
| 025 | Expired A01 `37:299`, sign in `38:329→37:293`, then checking/A02 branch. | Fresh Auth/E36 required; browser Back cannot expose protected page. | Static Pass; actual browser/session guard later. |

## Completion criteria for functional wireframe review

Resolve the eight failed scenario contracts in the existing frames and re-read/render each modified node batch. Obtain a usable backup/sync checkpoint. A manual reviewer should confirm every configured branch and Back/origin contract; where black playback prevents that, retain **Blocked by tooling** with the edit-mode evidence. Approved hosted URLs/contact may remain an explicit **Blocked by external decision** subgate without inventing content. Cosmetic refinement and high-fidelity styling are not required for wireframe approval. Runtime Auth/OS/email/server tests are separate implementation gates.
