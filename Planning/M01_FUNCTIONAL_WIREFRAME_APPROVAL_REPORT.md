# M01 functional wireframe approval report — Phase 6C-4

**Prepared:** 15 November 2026 (Asia/Kolkata)  
**Decision:** **Recommend M01 for functional wireframe approval at the static contract level; formal approval remains with the user.** All eight documented failures now have bridge-confirmed corrections. The three tooling-blocked scenarios retain separate runtime gates. No next module or visual refinement was started.

**Current result:** **22 static Pass / 0 Fail / 3 Blocked by tooling** across 25 M01 scenarios. M01-021 now has configured passenger, driver and active-ride Save/Back routes in both languages, separate failure branches, and a guarded direct-entry state. The local bridge read back 29 origin/failure reactions plus four intentionally absent direct-entry reactions, and 14 affected frames/stubs were rendered. The 43 original fixture-referenced frames, 50 references and eight boundary stubs still resolve; six S09 scenario variants were added without changing screen IDs or component definitions. See the [final validation report](M01_PHASE6C4_FINAL_VALIDATION.md) for the ten-case route matrix and evidence.

**Approval limits:** This recommendation covers visible information and configured Figma interactions. Actual click-through playback, E01 language persistence, Firebase Auth, server authorization, OS permission changes, email delivery, hosted-link operation and cloud sync were not verified. D43 privacy/help/deletion destinations and contact still need approval. The direct-entry state stays in S09 when its return target is unknown; a final fallback if re-resolution fails remains an open product decision. M01-018, M01-022 and M01-024 remain tooling-blocked. These limits must travel with any approval.

## Detailed correction ledger

**Scope and baseline.** This is a functional review of the existing M01 wireframes on page `27:5` of `SafarSaathi`. The Phase 6C-2 baseline was **14 Pass / 8 Fail / 3 Blocked by tooling** across 25 scenario fixtures. The user confirmed that a current, recoverable local Figma backup exists. The local bridge was used for edits and read-back; the backup itself and cloud persistence were not independently verified in this report. Static status does not imply successful prototype playback or live service behavior.

## Confirmed functional result

| Batch | Scenarios | Local bridge evidence | Outcome |
| --- | --- | --- | --- |
| 1 | M01-001, 007, 009 | Changed text, visibility, component state and reactions read back; six affected frames rendered. | Three static corrections verified. D43 privacy URL remains pending. |
| 2 | M01-016, 017, 020 | Button labels, OS handoff copy and destinations read back; four affected frames rendered. | Three static corrections verified. OS/runtime behavior remains untested. |
| 3 | M01-021, 023 | Phase 6C-3 read-back verified M01-023 and the early M01-021 subissues. Phase 6C-4 then read back 29 M01-021 origin/failure reactions and four absent direct-entry reactions; 14 affected frames/stubs rendered. | Both scenarios now have static corrections verified. Actual playback and D43 hosted destinations remain outstanding. |

The fixture set still has **25 scenario files, 50 Figma references and 43 distinct product frame IDs**; the local bridge resolved every referenced ID as a frame. All **eight** documented boundary stubs also resolve as frames. Existing screen IDs, scenario fixtures and component definitions were preserved. The rendered Batch 3 frames are in [phase6c3-qa](phase6c3-qa/).

## Eight-issue correction ledger

| Scenario | Original failure | Correction and local verification | Current assessment |
| --- | --- | --- | --- |
| M01-001 | S01/S02 language choice had no usable route; privacy was inert text. | English S01 Hindi choice `37:70→37:87`, Hindi S01 English choice `37:151→37:47`; S02 language actions `37:43→39:441` and `39:444→37:40` read back. Selected instances stayed selected and Continue routes `37:72→37:40` and `37:159→39:441` remained. Privacy `37:52`/`37:92` visibly states unavailable pending approval. EN/HI S01 and S02 rendered. | **Static Pass, conditional on D43.** Approved privacy URL and runtime retention of a typed phone value are still outstanding. |
| M01-007 | Rate-limited S02 had no enabled recovery. | Existing `37:169` became an enabled Edit number button, with child label `I37:169;28:4`, routing to phone entry `37:40`. Bridge read-back and frame render confirm the action. The masked phone and provider-limit message remain; no wait time was invented. | **Static Pass.** Provider eligibility remains a runtime test. |
| M01-009 | Auth-unresolved S01 combined pending/error text and sent Retry to expired session. | `37:80` checking line was hidden in resolved error frame `37:78`; failure message `37:81` remains. Retry `37:153→37:74` reaches the existing pending/recheck frame. Error frame rendered; pending `37:74`, expired `37:83` and S02 `37:40` still resolve. | **Static Pass.** The post-check Auth branches are not live-tested. |
| M01-016 | Suspended S05 CTA said “Stay here” while pointing to passenger P01. | Existing `37:276` now reads Passenger mode and still routes to `38:411`. Suspended status and lack of D01 route were reviewed; frame rendered. | **Static Pass.** Eligibility enforcement remains a runtime authority check. |
| M01-017 | Passenger S04 described Open settings without a usable control or explicit handoff. | `38:347`/`38:352` now explicitly identify device settings as an OS handoff with a new permission check on return. Manual-pickup actions `38:398`/`38:394→38:420` were read back. EN/HI frames rendered; Hindi text fits. | **Static Pass.** Figma did not grant OS permission or exercise the round trip. Repeated generic permission copy is deferred. |
| M01-020 | Denied staff A01 had no recovery reaction. | `38:323` now reads Return to sign-in and routes to `37:293`. Denial copy remains, no A02 destination was added, and the denied frame rendered. | **Static Pass.** Real E36 authorization was not tested. |
| M01-021 | S09 Save hardwired D01 irrespective of origin; hosted items were inert; failure retry returned to English. | P01, D01 and D13 now enter origin-specific EN/HI S09 variants. Save/Back from each pair routes to its matching origin; language choices stay in the same pair. EN/HI failures retain selected language, Retry uses Figma `BACK`, and direct/interrupted entry disables unsafe Save/Back. All reactions and affected renders were checked after reconnection. | **Static Pass.** Playback, preference write and D43 destinations remain unverified. |
| M01-023 | Restricted-account wording blurred new work, existing obligations and passenger access; deletion item was inert; CTA label disagreed with P01 route. | S05 `37:215`/`37:216` and S09 `37:230`–`37:232` now distinguish verified new-work restriction, existing rides/bookings for review and passenger account access from new-booking permission. Deletion item `37:261` visibly says the approved hosted link is pending and has no submission reaction. `37:280` reads Passenger mode and still routes `→38:411`; no D01 route. Both frames rendered and nodes/reactions read back. | **Static Pass, conditional on D43.** No request, erasure, deadline or automatic cancellation was claimed. |

The [failure register](M01_FUNCTIONAL_FAILURE_REGISTER.md) records each root cause and the [scenario coverage report](M01_SCENARIO_COVERAGE_REPORT.md) preserves the Phase 6C-2 baseline alongside per-batch status changes. Screenshot evidence is in [phase6c3-qa](phase6c3-qa/): six final Batch 1 frames, four final Batch 2 frames and five final Batch 3 frames, plus selected before images for comparison.

## Bridge interruption and recovery

During Batch 3, the bridge acknowledged five restricted-state text writes, then returned “Unable to establish connection to Figma after 10 seconds” for deletion-item node `I37:261;30:21`. Editing stopped at that point. After the user restored the connection, bridge status again showed `SafarSaathi` on page `27:5`; all five partial writes were read back before any further mutation. The remaining edits, reaction checks and renders then completed. The failed edit itself was retried successfully and read back.

## Phase 6C-4 resolution of M01-021

English/Hindi S09 frames `37:218`/`37:234` now represent driver origin and their Save actions route to D01 `38:414`. Passenger `64:557`/`64:571` Save/Back routes to P01 `38:411`; active ride `64:585`/`64:599` Save/Back routes to D13 `38:432`. English failure `64:613` and Hindi failure `39:458` retain the selected language; Retry is configured as Figma `BACK`. Direct/interrupted entry `67:660` disables Save and has no unsafe return reaction. D43 privacy, help and deletion items visibly say their approved destinations/contact are pending.

The configured routes are a **static wireframe correction**. Actual Save persistence, player click-through and `BACK` behavior require separate evidence. The [final validation matrix](M01_PHASE6C4_FINAL_VALIDATION.md) records all ten cases and the open final fallback for an unresolved direct entry.

## Separate outstanding verification

| Item | Current state |
| --- | --- |
| M01-018 | **Blocked by tooling:** S04 driver frames `38:354`/`38:359` show GPS denial. Actual device Settings handoff, grant/denial return and fresh D10 duty check require OS/runtime evidence. No Figma reaction can prove permission was granted. |
| M01-022 | **Blocked by tooling:** S07 frames `38:364`/`38:369` now show a resolved sign-in-required/session-missing state and S02 handoff. Post-Auth current target/membership resolution, stale/unauthorized fallback and Back guard still require server/runtime evidence. |
| M01-024 | **Blocked by tooling:** A01 reset-requested frame `37:288` and reset entry `38:331→37:288` represent the request. Email delivery, link return and a provisioned staff account require an external test. |
| D43 hosted destinations | Privacy/help/deletion URLs and support contact are unapproved. Wireframes show unavailable states; no external destination or deletion submission was invented. |
| Cloud sync | **Independent outstanding item.** Bridge read-back establishes the desktop-local document state, not cloud persistence. |
| Prototype playback | The player remains unusable for new click-through evidence. Route-property read-back is not playback. |

**Current scenario tally:** **22 static Pass / 0 Fail / 3 Blocked by tooling** out of 25. These statuses concern wireframe information and configured interactions only. Firebase Auth, server authorization, OS permission grants, network recovery, external email delivery and hosted deletion were **not tested**. Static functional wireframe approval is recommended with the listed external and runtime gates retained.

## Criteria to close this report

1. In a usable player or runtime, exercise M01-021 Save and Back from passenger, driver and active-ride entry; verify actual language persistence, selected-language failure recovery and Figma `BACK` behavior. Keep the static Pass separate from this runtime gate.
2. Obtain the D43 approved privacy, help/contact and deletion destinations before treating those external actions as operational. Replace unavailable states only with the approved destinations, and verify the return path; do not infer deletion completion from opening a request page.
3. Verify cloud persistence independently of the desktop-local bridge. The user's recoverable local backup and local read-back do not establish cloud sync.
4. Keep M01-018, 022 and 024 marked tooling-blocked until their specific OS, post-Auth and email paths can be exercised. Record these runtime results separately from static wireframe approval.
