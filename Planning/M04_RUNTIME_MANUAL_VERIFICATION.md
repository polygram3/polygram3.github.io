# M04 driver duty manual verification

**Review date:** 28 November 2026  
**Reviewer and device:** _fill in_  
**Result:** Not run

Use an approved driver account to review the M11 Free pass prerequisite and M04 duty flow before treating the current implementation as manually accepted. The local `demo-safarsaathi` emulator currently has one eligible approved e-rickshaw relation and a saved Kamptee service town with e-rickshaw enabled. This is a local test state, not pilot sign-off. Compare D01, D07, D10 and A12 with their links in the [screen registry](FIGMA_SCREEN_REGISTRY.md).

## Setup

1. Keep the current Firebase Emulator Suite running. Use the same approved phone account from the M02 review. On the staff portal, **Pass mode** (A12) should show Free. If the driver has no active pass, D07 can issue one.
2. M04 duty start requires precise device GPS **inside an enabled e-rickshaw town**. For the saved Kamptee polygon, `21.2120765, 79.1903633` is an interior test point. On an Android emulator, set this in **Extended controls → Location** before starting duty. On a physical phone, use its real GPS; if it is outside Kamptee, record the duty-start test as blocked by location and use an emulator for the inside-boundary case. Do not change the town boundary merely to bypass the gate.
3. Use the [Firebase Emulator UI](http://localhost:4000/) to inspect `publicDriverPresence` and `vehicleDutyLocks` after duty changes. These are server records; the passenger discovery UI belongs to M05 and is unavailable here. If the backend must be restarted for any reason, follow the project `AGENTS.md` instruction and have the user restart it in their Terminal, waiting for the clean data export and ready message.

## M11 Free pass prerequisite

- [ ] **PASS-1 — A12 and D07:** Confirm A12 reports Free mode and D07 offers a Free pass only to the approved driver. Issue the pass; D07 shows its expiry about 12 hours after issue. Reopen the app; the same active pass and expiry remain. Obtaining or retrying while active must not extend the clock.
- [ ] **PASS-2 — Eligibility:** An account without completed person and vehicle approval cannot obtain a usable pass or start duty. A car-only or bike-only driver cannot select a duty e-rickshaw. Record the account state used for this check.

## M04 duty and presence

- [ ] **M04-1 — Off-duty dashboard (D01/D10):** D01 shows the approved vehicle and off-duty state. D10 lists only approved e-rickshaws, requires one selection and a current pass, and explains GPS readiness. Check that loading, disabled and error states are understandable.
- [ ] **M04-2 — GPS gates:** With precise location denied or GPS off, starting duty remains blocked with a recovery route. With an outside-town position, the server rejects duty and no shift or public marker appears. With the Kamptee interior position, duty can start after permission and server checks.
- [ ] **M04-3 — On duty:** D10 shows **On duty** and a shift end time about 12 hours after start, independent of pass expiry. The local `publicDriverPresence/{driverUid}` record contains an approximate location and a recent timestamp; `vehicleDutyLocks/{vehicleId}` identifies the active shift. The screen must not imply that a passenger request exists.
- [ ] **M04-4 — Break and resume:** Take a break. D10 shows **On break**, the public presence and vehicle lock disappear, and the original shift end time stays fixed. Resume with current GPS inside Kamptee; the same shift end remains and presence returns.
- [ ] **M04-5 — Exit and end:** While on duty, switch to Passenger or sign out. The server confirms a break before leaving driver work; presence disappears. Return to Driver and resume if the pass and shift are still current. End the shift from D10; presence and lock remain absent.
- [ ] **M04-6 — Freshness and protection:** Stop GPS updates or move outside the enabled boundary. A public marker must cease to be eligible after 60 seconds without a valid heartbeat. An expired licence, RC, pass or shift, or a vehicle held by another driver, must not grant new duty. Record any case that cannot be set up manually as **Blocked**, not Pass.

## UI review

- [ ] **UI-1 — Android:** Review D01, D07 and D10 at normal and large text sizes, in English and Hindi, then draft Assamese. Check light/dark mode, text wrapping, contrast, touch targets, Back behavior, permission return, loading and failure feedback, and whether pass and shift times are clear.
- [ ] **UI-2 — Staff:** Review A12 at desktop and narrow browser widths. It should show current policy/package state without offering a working Paid activation control in this build.

The current M04 slice does not include live passenger discovery, ride requests, carpool T−30 duty pause, or ride-aware break/end handling. Those checks belong to M05 and M08–M10 integration.

## Findings and decision

| Check ID | Pass / Fail / Blocked | Steps and expected versus actual | Screenshot or record | Resolution |
| --- | --- | --- | --- | --- |
| _add row_ |  |  |  |  |

**M11 Free prerequisite:** Not run  
**M04 manual flow:** Not run  
**M04 UI review:** Not run  
**Decision:** Pending reviewer assessment
