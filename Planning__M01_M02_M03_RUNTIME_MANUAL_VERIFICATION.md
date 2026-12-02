# M01–M03 runtime manual verification

**Review date:** 28 November 2026  
**Reviewer:** _fill in_  
**Build / device / browser:** _fill in_  
**Overall result:** Not run

Use this checklist to approve or flag the current Android and staff-web flows before starting M05. Check a box only after the action and expected result have been observed. For a failure or blocked check, leave it unchecked and add the screen, steps, screenshot, and expected versus actual behavior in the findings table. These are manual runtime and visual checks; the [M01 wireframe sign-off](M01_WIREFRAME_SIGNOFF.md) is a separate decision.

## Test setup

1. Use the Android **debug** app with the `demo-safarsaathi` Firebase emulators. From `Code/cloud-functions`, `npm run emulators:android` starts Auth, Functions, Firestore, and Storage on the app's expected ports. Use `Code/web` → `npm run dev` for the [staff portal](http://localhost:5173/). The [Firebase Emulator UI](http://localhost:4000/) shows local Auth and data. Do not use real identity documents; the server-side retention-policy gate is currently removed for developer testing.
2. Use a fresh synthetic Indian phone number for the applicant journey so S03 appears. The Auth emulator logs the OTP; it is also available from the local [verification-code endpoint](http://127.0.0.1:9099/emulator/v1/projects/demo-safarsaathi/verificationCodes). Use an individually provisioned synthetic staff account for approval and a signed-in but unprovisioned staff account for denial. Staff accounts require both `accounts/{uid}` and `staffAccounts/{uid}` records; see the [web setup](../Code/web/README.md).
3. Put synthetic PNG/JPEG/PDF files in the Android emulator's Downloads folder for D03/D04. Use distinct files when checking replacement. Record the phone UID or display name so the matching A02 queue row is easy to find. Keep test towns and boundaries clearly named as synthetic.
4. Compare Android screens with the linked high-fidelity frames in the [screen registry](FIGMA_SCREEN_REGISTRY.md). Review at normal and large text sizes, English and Hindi, then the draft Assamese copy. Check light and dark mode, keyboard coverage, Back, loading/error feedback, text wrapping, contrast, and tap targets. Check the staff portal at desktop and narrow browser widths. Record design differences; design sign-off is still pending.

## M01 identity, language, and staff access

- [ ] **M01-1 — Launch and phone entry (S01/S02):** Choose a language before sign-in, open privacy, continue, and enter a phone number. The selected language carries forward; `+91` stays outside the editable field; fewer than ten digits cannot send a code; the ten-digit entry remains editable.
- [ ] **M01-2 — OTP and first name (S02/S03):** Send a code, try an incorrect code, then use the emulator code. An error does not open the app; a valid code reaches name setup for a new account. Empty name cannot save; a valid name reaches the P01 passenger demo home.
- [ ] **M01-3 — Restore, settings, and sign-out (S09):** Reopen the app and confirm the named account returns without S03. Change language in Settings and reopen; the choice persists. Back returns to the correct screen. Sign out and confirm Android Back cannot reopen private screens.
- [ ] **M01-4 — Driver role guard (S05):** From P01, switch to Driver. A new passenger reaches D02. After a draft is started, re-entry returns to the draft; after submission, it reaches D05; only separately approved person and vehicle records permit D01. Passenger mode remains available.
- [ ] **M01-5 — Staff access (A01):** In the web portal, an unprovisioned email/password account is denied after Auth sign-in. The provisioned staff account opens the operations shell. Sign out, refresh, and use browser Back; protected queues remain closed until authorization succeeds again. Check the password-reset request feedback, without treating external email delivery as verified.

## M02 application, review, and renewal

- [ ] **M02-1 — New draft (D02):** Start one driver application from the passenger account. D02 shows the checklist and passenger return. Re-enter Driver mode; the same draft resumes without creating a second profile. A02 lists the draft but does not open it for review.
- [ ] **M02-2 — Identity evidence (D03):** Upload synthetic profile photo, licence front/back, and masked Aadhaar; set a future licence expiry; save. Each upload shows its own saved state. Leave and return; the evidence and date persist. The picker accepts only images for profile photo and image/PDF types for other evidence.
- [ ] **M02-3 — Vehicle and submit (D04/D05):** Select bike, car, or e-rickshaw; enter registration and owner, set a future RC expiry, and upload an RC image. If owner differs from the passenger name, owner authorization becomes required. Incomplete submission stays in D04 with useful feedback. A complete submission reaches D05 and survives app restart.
- [ ] **M02-4 — Independent staff decisions (A02–A04):** Refresh A02. Open the pending applicant, preview person and vehicle evidence, and enter vehicle passenger capacity. Approve person first: vehicle remains pending and D01 remains closed. Approve vehicle: D05 reflects both decisions and Driver mode can open D01. The preview must show the uploaded synthetic file, and direct client access must not be offered.
- [ ] **M02-5 — Targeted correction:** On a separate pending review, request a correction for one selected document with a reason of at least eight characters. D05 shows the document and reason. Replace that document in D03/D04; unrelated uploads remain present. Resubmit and verify the staff view shows the replacement for review.
- [ ] **M02-6 — Rejection and reopen:** On a separate application, reject person or vehicle with a reason. D05 shows the rejection while passenger access remains. Reopen it in staff review, replace the required evidence, and resubmit. The application continues under the same driver profile.
- [ ] **M02-7 — Documents and more vehicles (D06):** For an approved driver, inspect licence/RC expiry and renewal actions. Submit a replacement and verify the current approval remains during early renewal; staff approval applies the new expiry. Add a second vehicle and verify it has an independent review/status without removing access through the first approved, current vehicle.

## M03 service towns

- [ ] **M03-1 — A11 list and map:** In the staff portal open **Service towns**. Check loading, empty or configured list, Add town, Cancel, and Edit. With a configured Google Maps development key, search for **Kamptee** and select the result in Maharashtra, India. The map centers on the result; no service boundary is created automatically.
- [ ] **M03-2 — Draw and refine:** Select **Draw boundary**, click at least three points around a small synthetic area, and finish. Check the shaded polygon, point count, Undo, Add points, drag handles, and Clear. The town name is filled from the selected place and remains editable. Save, refresh, reopen Edit, and confirm the same boundary is displayed.
- [ ] **M03-3 — Independent service switches:** Enable e-rickshaw only, save, then edit to change the carpool switch. The list shows the correct status for each service independently. Check that an existing polygon stays in place when only a service switch changes.
- [ ] **M03-4 — Validation and fallback:** Try a duplicate town name and a crossing or duplicate-point boundary. Each save is rejected with a useful message. With the Google key absent or the map unavailable, **Edit coordinates manually** remains usable. An unprovisioned staff account cannot reach A11 or read its towns.

M03 does not yet provide an Android town picker or a live booking/request gate. Those checks belong to M05 and M08/M09 integration; record them as **Not applicable to this review**, not as M03 UI failures.

## Findings and decision

| Check ID | Result: Fail / Blocked | Screen and reproduction | Screenshot or note | Owner / resolution |
| --- | --- | --- | --- | --- |
| _add row_ |  |  |  |  |

**M01 manual result:** Not run  
**M02 manual result:** Not run  
**M03 manual result:** Not run  
**Decision to proceed to M05:** Pending reviewer decision

Mark a module Pass only when its checks pass or every exception is documented and explicitly accepted for the next development step. Keep the [production document-collection hold](../Code/PRODUCTION_RELEASE_CHECKLIST.md) separate from this local manual review.
