# M01 Phase 6C-4 final functional validation

**Date:** 15 November 2026 (Asia/Kolkata)  
**Design:** [SafarSaathi, 02 • Wireframe workbench](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=27-5)  
**Assessment:** Recommend functional wireframe approval for the **static Figma contract**, subject to the explicit limits below. Formal approval has not been given. No other module, visual polish or production implementation was started.

## Scope and integrity

Phase 6C-3 corrected M01-001, 007, 009, 016, 017, 020 and 023. Phase 6C-4 completed M01-021 and reviewed the three tooling-blocked cases. The local Figma bridge, after the updated token reconnected both peers, read back all 29 M01-021 origin, language, failure and retry reactions. Four intentionally absent reactions on the direct/interrupted-entry state were also read back. Fourteen affected frames or boundary stubs were rendered and inspected, including the final guarded state. This is local document evidence; it does not prove cloud persistence or actual prototype playback.

All **43 original fixture-referenced product frame IDs** still resolve from **50 references across 25 scenario files**. All **eight existing boundary stubs** resolve. Six new S09 scenario variants were added in section `64:556`: passenger EN/HI `64:557`/`64:571`, active-ride EN/HI `64:585`/`64:599`, English failure `64:613`, and direct/interrupted entry `67:660`. The driver EN/HI frames `37:218`/`37:234` and Hindi failure `39:458` were retained. Screen IDs, existing frames, scenarios, component definitions and module ownership were preserved. P01/D01/D13 remain boundary stubs, not completed destination screens.

## M01-021 route and state checks

“Observed” means a Figma bridge reaction/property read-back and visual render. No Phase 6C-4 route was played in the prototype. A static Pass does not establish that a language preference was written to E01.

| Case | Expected behavior | Configured/observed through bridge | Result |
| --- | --- | --- | --- |
| Passenger Save | Return from EN/HI S09 to P01 `38:411` | P01 entry `67:654→64:557`; Save `64:567`/`64:581→38:411` | Static Pass; playback untested |
| Passenger Back | Return to P01 without changing active state | `64:561`/`64:575→38:411` | Static Pass; playback untested |
| Driver Save | Return from EN/HI S09 to D01 `38:414` | D01 entry `67:655→37:218`; Save `37:284`/`37:282→38:414` | Static Pass; playback untested |
| Driver Back | Return to D01 | `37:222`/`37:238→38:414` | Static Pass; playback untested |
| Active-ride Save | Return to D13 `38:432` with ride underway | D13 entry `67:656→64:585`; Save `64:595`/`64:609→38:432`; copy preserves ride state | Static Pass; playback untested |
| Active-ride Back | Return to D13 | `64:589`/`64:603→38:432` | Static Pass; playback untested |
| English save failure | Stay in S09, retain English selection, say not saved | `67:640`/`67:642`/`67:644→64:613`; failure copy rendered | Static Pass; playback untested |
| Hindi save failure | Stay in S09, retain Hindi selection, say not saved | `67:641`/`67:643`/`67:645→39:458`; failure copy rendered | Static Pass; playback untested |
| Retry from failure | Return to immediately preceding origin/language S09 variant | EN `64:620` and HI `40:489` are configured as Figma `BACK` | Static configuration Pass; `BACK` playback untested |
| Missing/invalid return target | Stay in safe S09 while re-resolving; no arbitrary role/home fallback | `67:660` shows unavailable return, Save `67:670` disabled, language/failure branches hidden, four outgoing reactions absent | Static containment Pass; final impossible-resolution fallback is an open decision |

Language choice remains within each origin pair: passenger `64:566→64:571` and `64:580→64:557`; active ride `64:594→64:599` and `64:608→64:585`; driver `37:266→37:234` and `37:264→37:218`. Save changes only the intended language in the wireframe contract; duty, booking and ride state are not changed by these navigation branches. The user-facing privacy, help and deletion entries remain explicitly unavailable until D43 URLs/contact are approved.

## Tooling-blocked cases, separately retained

| Scenario | Static review and configured boundary | Missing verification |
| --- | --- | --- |
| M01-018 | Driver S04 `38:354`/`38:359` shows GPS duty denial. The device Settings actions `38:400`/`38:404` are OS handoff affordances, not simulated Figma grants. | Actual OS permission change, return to D10 and fresh duty eligibility check. **Blocked by tooling.** |
| M01-022 | S07 `38:364`/`38:369` now shows one resolved EN/HI sign-in-required, session-missing state. Continue `38:406→37:40` and `38:408→39:441` remains. | Post-Auth current-target and membership re-resolution, stale/unauthorized fallback and Back guard. **Blocked by tooling.** |
| M01-024 | A01 reset entry `38:331→37:288` reaches the reset-requested wireframe state. | External reset email delivery, valid link return and provisioned staff test account. **Blocked by tooling.** |

No Firebase Auth, E01 write, server authorization, OS grant, external email, hosted request or other live service was exercised. The prototype player supplied no new Phase 6C-4 click-through evidence.

## Final scenario disposition

**22 static Pass / 0 Fail / 3 Blocked by tooling** out of 25. The eight documented functional failures are corrected at the static wireframe level and were promoted only after bridge read-back. The full 25-row disposition is in [scenario coverage](M01_SCENARIO_COVERAGE_REPORT.md); node-level corrections are in the [failure register](M01_FUNCTIONAL_FAILURE_REGISTER.md). M01-018, M01-022 and M01-024 retain the blocked status above.

The earlier bridge edit failure on disabled Save label `I67:670;28:8` caused an immediate stop. After the user updated the token, the partial `67:660` frame was inspected before further editing. The label was completed, unsafe controls were hidden, absent reactions were rechecked, and the final frame was rendered. No unresolved local bridge edit failure remains in this validation.

## Approval dependencies and next checks

Functional wireframe approval can be considered on this **static** evidence, with the three tooling-blocked scenarios recorded as later runtime gates. D43 still needs approved privacy/help/deletion destinations and support contact. The product owner must decide the final fallback if a direct/interrupted Settings entry can never resolve a safe return target. Actual language write and Figma `BACK` behavior require runtime or usable player evidence. **Cloud sync is an independent outstanding verification item**; the user's recoverable local backup and local bridge read-back do not establish it. These items should not be silently converted into Passes or treated as completed external flows.
