# M01 prototype validation — Phase 6B

**Current status:** The Phase 6B route table below is historical. Its S09 Save and retry rows were superseded by the Phase 6C-4 origin-specific configuration described in [final validation](M01_PHASE6C4_FINAL_VALIDATION.md). Phase 6C-4 used local bridge reaction read-back and renders; its new routes were **not** played in the prototype.

**Figma:** [SafarSaathi wireframe workbench](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=27-5). Validation date: 2026-11-14. The prototype uses explicit scenario frames for Auth/server/OS results; it is a static review prototype.

## Configuration read-back

41 `ON_CLICK → NAVIGATE` reactions were installed on editable action nodes and independently read back with their expected destination IDs. The routes below are grouped by source screen; each source node ID denotes the clicked action within a frame.

| Screen | Configured reactions | Routes verified by Figma reaction read-back |
| --- | ---: | --- |
| S01 | 5 | S01 English continue: 37:72 → 37:40<br>S01 Hindi continue: 37:159 → 39:441<br>S01 restored passenger: 37:157 → 38:411<br>S01 unresolved retry example: 37:153 → 37:83<br>S01 expired session sign-in: 37:155 → 37:40 |
| S02 | 8 | S02 English send code: 37:66 → 39:435<br>S02 Hindi send code: 40:487 → 37:94<br>S02 new verified user: 37:163 → 37:54<br>S02 returning verified passenger: 37:161 → 38:411<br>S02 English invalid branch: 40:491 → 37:112<br>S02 invalid retry: 37:165 → 39:435<br>S02 expired new challenge: 37:167 → 39:435<br>S02 offline retry after network: 37:171 → 37:40 |
| S03 | 4 | S03 Hindi save success: 37:68 → 38:411<br>S03 name required correction: 37:173 → 37:54<br>S03 English save success: 38:402 → 38:411<br>S03 save failure retry: 40:493 → 37:54 |
| S05 | 10 | S05 approved driver: 37:274 → 38:414<br>S05 pending application: 37:278 → 38:423<br>S05 apply to drive: 37:270 → 38:417<br>S05 break confirmed branch: 37:272 → 40:497<br>S05 confirmed break passenger: 40:502 → 38:411<br>S05 failed break retry: 40:485 → 37:182<br>S05 underway ride: 37:268 → 38:432<br>S05 suspended passenger: 37:276 → 38:411<br>S05 restricted passenger: 37:280 → 38:411<br>S05 Hindi approved driver: 38:396 → 38:414 |
| S09 | 6 | S09 save English return origin: 37:284 → 38:414<br>S09 save Hindi return origin: 37:282 → 38:414<br>S09 restricted return Home: 37:286 → 38:411<br>S09 save failure retry: 40:489 → 37:218<br>S09 select Hindi: 37:266 → 37:234<br>S09 select English: 37:264 → 37:218 |
| S04 | 2 | S04 manual pickup: 38:398 → 38:420<br>S04 Hindi manual pickup: 38:394 → 38:420 |
| S07 | 2 | S07 sign-in English: 38:406 → 37:40<br>S07 sign-in Hindi: 38:408 → 39:441 |
| A01 | 4 | A01 authorized submit to checking: 38:325 → 39:465<br>A01 authorized simulated check result: 39:465 → 38:429<br>A01 reset request status: 38:331 → 37:288<br>A01 expired sign-in again: 38:329 → 37:293 |

The routes terminate either at another M01/M14 state or at one of the eight boundary stubs in section `31:41`. The stubs mark module handoffs and do not imply completed destination screens. Access outcomes are represented as separate scenario branches: for example, an invalid code remains in S02, a name save failure stays in S03, and a failed break stays in S05. No live Auth or Firebase logic runs in the prototype.

## Actual player checks

Figma desktop's prototype player was opened and the following transitions were observed through changes to the displayed `node-id`:

| Path | Observed player nodes | Result |
| --- | --- | --- |
| English launch → phone | [37:47](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-47) → [37:40](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-40) | Passed |
| English Send code | [37:40](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-40) → [39:435](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=39-435) | Passed |
| English invalid-code branch | [39:435](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=39-435) → [37:112](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-112) | Passed |
| Hindi phone → code sent | [39:441](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=39-441) → [37:94](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-94) | Passed |
| Hindi Verify → name setup | [37:94](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-94) → [37:54](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-54) | Passed |
| Hindi Save name → P01 boundary | [37:54](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-54) → [38:411](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=38-411) | Passed |

These six playback checks validate selected paths only. The remaining configured reactions have exact-destination read-back but were not individually played. Figma showed 11 generated flows including pre-existing demonstrations; the tested entry paths were selected explicitly.

## Manual Phase 6C pass

1. Start each scenario entry frame from the [coverage report](M01_SCENARIO_COVERAGE_REPORT.md), follow every configured branch, and confirm the visible destination and Back/return behavior.
2. Check denial and recovery paths: invalid/expired/rate-limited/offline OTP, empty name, name save failure, pending/blocked driver, failed break, language save failure, S04 permission denial, S07 expired link, A01 denied/reset/expired.
3. Verify boundary handoffs against the eventual P01/P02/D01/D02/D05/D10/D13/A02 product screens. Recheck authorization and active-work guards in the intended application flow.
4. Reopen the design file after Figma reconnects, verify the 43 frames and 41 reactions persist in the cloud, then replay representative English, Hindi and admin paths.

The official Figma MCP Starter-plan quota prevented official-tool read-back. Local bridge read-back succeeded before its later disconnection. Desktop Figma subsequently showed an unsynced-changes reconnect warning, so cloud persistence and unplayed route behavior are outstanding technical checks.

## Phase 6C-4 current route validation — 15 November 2026

All rows below were checked through local bridge node/reaction read-back. “Static Pass” means the configured destination or safe disabled state matched the intended wireframe contract. The prototype player did not provide click-through evidence, so none is recorded as a played transition.

| Case | Expected | Configured and read back | Playback | Status |
| --- | --- | --- | --- | --- |
| Passenger Save | S09 EN/HI returns P01 `38:411` | `64:567` and `64:581→38:411` | Not tested | Static Pass |
| Passenger Back | S09 EN/HI returns P01 | `64:561` and `64:575→38:411` | Not tested | Static Pass |
| Driver Save | S09 EN/HI returns D01 `38:414` | `37:284` and `37:282→38:414` | Not tested | Static Pass |
| Driver Back | S09 EN/HI returns D01 | `37:222` and `37:238→38:414` | Not tested | Static Pass |
| Active-ride Save | S09 EN/HI returns D13 `38:432`, preserving active work | `64:595` and `64:609→38:432` | Not tested | Static Pass |
| Active-ride Back | S09 EN/HI returns D13 | `64:589` and `64:603→38:432` | Not tested | Static Pass |
| English failure | Stay in S09, retain English selection; preference not saved | `67:640`, `67:642`, `67:644→64:613`; failure copy checked | Not tested | Static Pass |
| Hindi failure | Stay in S09, retain Hindi selection; preference not saved | `67:641`, `67:643`, `67:645→39:458`; failure copy checked | Not tested | Static Pass |
| Failure Retry | Return to immediately preceding origin/language S09 variant | `64:620` and `40:489` use Figma `BACK` | Not tested; `BACK` runtime semantics unconfirmed | Static configuration Pass |
| Missing/invalid return target | Remain in safe S09, disable Save/Back until re-resolution | `67:660` copy, disabled Save `67:670`, hidden language/failure controls, four absent reactions read back | Not tested | Static containment Pass; final fallback decision open |

Entry links were also read back: P01 `67:654→64:557`, D01 `67:655→37:218`, and D13 `67:656→64:585`. Language changes remain inside each origin pair. These are scenario branches, not new screen IDs. Cloud sync remains independently unverified.

## Phase 6C-2 reaction and player audit

**15 November 2026.** The local bridge read all 41 source reactions while connected. Each was `ON_CLICK → NAVIGATE` and matched the destination documented in the Phase 6B table. This is configuration read-back only. The existing desktop prototype player was opened; after an initial Loading state it showed a black canvas with no actionable controls. A URL changed to node `37:87`, but no visible transition could be observed, so **0 new reactions were playback tested**. The six Phase 6B passes remain historical evidence only. The bridge subsequently disconnected; Figma still displayed an unsynced-changes warning.

| Screen | Reaction source → destination | Configuration | Phase 6C-2 playback | Earlier playback | Contract note |
| --- | --- | --- | --- | --- | --- |
| S01 | [37:72](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-72) → [37:40](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-40) | Verified | Not testable: player black | Passed in Phase 6B | — |
| S01 | [37:159](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-159) → [39:441](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=39-441) | Verified | Not testable: player black | Not played | — |
| S01 | [37:157](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-157) → [38:411](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=38-411) | Verified | Not testable: player black | Not played | — |
| S01 | [37:153](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-153) → [37:83](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-83) | Verified | Not testable: player black | Not played | Wrong recovery destination: retry goes to expired-session state. |
| S01 | [37:155](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-155) → [37:40](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-40) | Verified | Not testable: player black | Not played | — |
| S02 | [37:66](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-66) → [39:435](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=39-435) | Verified | Not testable: player black | Passed in Phase 6B | — |
| S02 | [40:487](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=40-487) → [37:94](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-94) | Verified | Not testable: player black | Passed in Phase 6B | — |
| S02 | [37:163](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-163) → [37:54](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-54) | Verified | Not testable: player black | Passed in Phase 6B | — |
| S02 | [37:161](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-161) → [38:411](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=38-411) | Verified | Not testable: player black | Not played | — |
| S02 | [40:491](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=40-491) → [37:112](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-112) | Verified | Not testable: player black | Passed in Phase 6B | — |
| S02 | [37:165](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-165) → [39:435](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=39-435) | Verified | Not testable: player black | Not played | — |
| S02 | [37:167](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-167) → [39:435](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=39-435) | Verified | Not testable: player black | Not played | — |
| S02 | [37:171](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-171) → [37:40](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-40) | Verified | Not testable: player black | Not played | — |
| S03 | [37:68](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-68) → [38:411](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=38-411) | Verified | Not testable: player black | Passed in Phase 6B | — |
| S03 | [37:173](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-173) → [37:54](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-54) | Verified | Not testable: player black | Not played | — |
| S03 | [38:402](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=38-402) → [38:411](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=38-411) | Verified | Not testable: player black | Not played | — |
| S03 | [40:493](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=40-493) → [37:54](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-54) | Verified | Not testable: player black | Not played | — |
| S05 | [37:274](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-274) → [38:414](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=38-414) | Verified | Not testable: player black | Not played | — |
| S05 | [37:278](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-278) → [38:423](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=38-423) | Verified | Not testable: player black | Not played | — |
| S05 | [37:270](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-270) → [38:417](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=38-417) | Verified | Not testable: player black | Not played | — |
| S05 | [37:272](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-272) → [40:497](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=40-497) | Verified | Not testable: player black | Not played | — |
| S05 | [40:502](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=40-502) → [38:411](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=38-411) | Verified | Not testable: player black | Not played | — |
| S05 | [40:485](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=40-485) → [37:182](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-182) | Verified | Not testable: player black | Not played | — |
| S05 | [37:268](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-268) → [38:432](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=38-432) | Verified | Not testable: player black | Not played | — |
| S05 | [37:276](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-276) → [38:411](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=38-411) | Verified | Not testable: player black | Not played | Visible “Stay here” label conflicts with P01 navigation. |
| S05 | [37:280](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-280) → [38:411](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=38-411) | Verified | Not testable: player black | Not played | Restricted passenger route needs clearer new-work guard copy. |
| S05 | [38:396](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=38-396) → [38:414](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=38-414) | Verified | Not testable: player black | Not played | — |
| S09 | [37:284](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-284) → [38:414](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=38-414) | Verified | Not testable: player black | Not played | Hardwired D01 does not preserve every origin. |
| S09 | [37:282](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-282) → [38:414](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=38-414) | Verified | Not testable: player black | Not played | Hardwired D01 does not preserve every origin. |
| S09 | [37:286](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-286) → [38:411](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=38-411) | Verified | Not testable: player black | Not played | — |
| S09 | [40:489](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=40-489) → [37:218](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-218) | Verified | Not testable: player black | Not played | — |
| S09 | [37:266](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-266) → [37:234](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-234) | Verified | Not testable: player black | Not played | — |
| S09 | [37:264](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-264) → [37:218](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-218) | Verified | Not testable: player black | Not played | — |
| S04 | [38:398](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=38-398) → [38:420](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=38-420) | Verified | Not testable: player black | Not played | — |
| S04 | [38:394](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=38-394) → [38:420](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=38-420) | Verified | Not testable: player black | Not played | — |
| S07 | [38:406](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=38-406) → [37:40](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-40) | Verified | Not testable: player black | Not played | — |
| S07 | [38:408](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=38-408) → [39:441](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=39-441) | Verified | Not testable: player black | Not played | — |
| A01 | [38:325](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=38-325) → [39:465](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=39-465) | Verified | Not testable: player black | Not played | — |
| A01 | [39:465](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=39-465) → [38:429](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=38-429) | Verified | Not testable: player black | Not played | — |
| A01 | [38:331](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=38-331) → [37:288](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-288) | Verified | Not testable: player black | Not played | — |
| A01 | [38:329](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=38-329) → [37:293](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=37-293) | Verified | Not testable: player black | Not played | — |

**Counts:** configuration verified 41/41; playback tested successfully in this pass 0/41; playback failed 0/41 (no individual click could be attempted); not testable in this pass 41/41. Six distinct transitions passed in Phase 6B. The four semantic contract issues flagged above do not invalidate the reaction-property read-back.

**Additional unconfigured journey actions:** S01 privacy; S02 pre-OTP change language, rate-limit Edit number and Back; S04 OS Settings return; S09 hosted links and exact-origin Back/Save; A01 denied retry/back. Actual application guards and OS/email/hosted transitions are outside the static Figma player and must be tested with appropriate tooling.
