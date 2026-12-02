# M02 implementation status — first slice

Implemented on 22 November 2026:

- Android D02 entry from the M01 driver role screen, with new and saved draft states. The screen follows the D02 Figma header, checklist, and passenger return structure. English, Hindi, and Assamese copy is present.
- `startDriverApplication` creates one E03 driver profile and one E04 draft application per phone account in a Firestore transaction. It requires an active account and an existing passenger profile, uses an action ID, and does not submit the draft for review.
- `getDriverApplication` reads the owner's status and revision. `listDriverApplications` returns a bounded staff intake list after checking individual staff access and writing an admin access audit record.
- A02 web portal shows the application intake list and live draft/pending counts inside a guarded operations shell. Unbuilt vehicle and issue queues are labelled as unavailable.

Verification: Android `:app:assembleDebug`, web `npm run build`, Functions `npm run build`, and Firebase emulator smoke tests passed. The smoke tests cover missing passenger profile, idempotent draft creation, phone-user staff denial, unprovisioned staff denial, provisioned staff list access, and staff denial for phone-only commands.

Added in the next slice on 22 November 2026:

- Android D03 identity evidence and D04 first vehicle draft screens, following the Figma step headers and field order. The system document picker accepts JPEG/PNG/PDF; the profile photo accepts images only. The date picker saves licence expiry. English, Hindi, and Assamese copy is present.
- `getM02Draft`, `saveDriverIdentity`, and `saveVehicleDraft` load and persist draft progress with revision checks. The vehicle draft is an optional E04 field until a reviewed E06/E07 record is created.
- `uploadDriverEvidence` accepts at most 4 MB through an authenticated callable, validates file signatures and type, then writes E05 metadata and a private Cloud Storage object. Storage rules deny all direct client reads and writes. The callable will not collect evidence or owner details unless `config/retentionPolicy` is approved and effective.
- An isolated Auth/Functions/Firestore/Storage emulator test passed for the policy gate, revisioned draft saves, invalid files, cross-account denial, direct Storage denial, upload retry, and absence of a download token on the saved object. Android connected tests passed for the passenger-to-driver-draft route and the collection gate.

Added in the submission and first review slice on 22 November 2026:

- Android D04 can submit a complete draft, then shows D05 application status with separate person and vehicle outcomes. A fresh sign-in sees the same status from the account and application records. Full driver work remains pending.
- `submitDriverApplication` validates evidence and licence expiry, requires owner authorization on a name mismatch, and creates deterministic protected E06 vehicle identity plus a pending E07 driver relation. It checks revisions and action IDs.
- A03/A04 staff panels show person and vehicle evidence through a private audited preview callable. Staff can approve each side independently with revision checks; the account becomes approved when both pass. Correction and rejection remain unavailable until applicants can act on them.
- The isolated emulator test passed owner-mismatch, incomplete/stale submission, private preview, staff denial, invalid capacity, independent approvals, account status sync, and audit checks.

Remaining at that slice: multiple vehicles, per-document correction and resubmission, rejection and reopen, and renewal (D06). Driver duty belongs to M04. The vehicle registration HMAC secret must be provisioned before production submission.

## Developer testing change — 24 November 2026

At the user's request, the retention-policy check was removed from applicant evidence upload, identity and vehicle draft saves, submission, and staff review. Android now enables document actions for a loaded draft without a policy record. The prior paragraphs describe the original implementation and test history; the current emulator test runs without a policy record and confirms upload and review still work. Use synthetic documents only. Before production collection, complete [the release checklist](PRODUCTION_RELEASE_CHECKLIST.md), including approved policy content, retention configuration, and a restored server-side gate.

## Vehicle choices and dark-mode readability — 24 November 2026

Add Vehicle now offers bike, car and e-rickshaw in English, Hindi and Assamese. Android and Functions accept `bike` in draft save and submission; the emulator smoke path covers bike submission and review. Registration and owner fields use explicit dark text and label colors on their white field surface so system dark mode cannot make entered text disappear. Bike registration/review does not by itself enable an on-demand or carpool ride; those services retain their existing vehicle eligibility rules.

## Local submission failure fix — 24 November 2026

The running Android-port Functions emulator lacked `VEHICLE_REGISTRATION_HMAC_KEY`, so submission failed before checking the draft. The app previously showed all failed preconditions as a changed draft. The function now uses a stable synthetic key only in the local emulator, while production still requires the configured secret. Submission errors carry reason codes that Android maps to specific localized messages. The Android emulator startup command now includes Auth, Functions, Firestore and Storage on matching ports. Android compilation and unit tests, the Functions build, and an isolated M02 emulator smoke test without a key passed.

## M02 lifecycle completion — 25 November 2026

The remaining M02 development paths are implemented in the isolated runtime:

- A03/A04 staff review can request a correction of one current document with a required reason. D05 shows the flagged document and reason; D03/D04 replace that document. Other evidence is retained. The original record and audited decision remain in history through `supersedesId` and `adminAudit`.
- Staff can finally reject person or vehicle review with a reason. Passenger access remains. Staff can reopen the same rejected application with an audited reason; resubmission requires new evidence and does not create another driver profile. A separately approved vehicle is retained when a person review is reopened.
- D06 shows licence and per-vehicle RC expiry, 30-day and 7-day countdowns, pending renewal, and renewal actions. Licence and RC replacements are reviewed before their new expiry takes effect. The current approval remains during early renewal; expiry blocks new work at driver or vehicle scope. Profile-photo replacement can be reviewed without removing current access.
- An approved driver can draft and submit another bike, car or e-rickshaw. Each driver–vehicle relation has independent evidence scope, RC expiry, status and capacity. A pending or rejected additional vehicle does not remove access through another approved, current vehicle. A rejected relation can be resubmitted in the same application history.
- The staff review screen selects a vehicle, previews scoped evidence, and offers correction, rejection, reopen and renewal decisions. Android D01/D05 link to D06. The original D02–D04 first-application path remains available.

Verification: Functions and web production builds, Android debug assembly and unit tests passed. The expanded isolated Firebase emulator test passed private evidence access, targeted correction and replacement, stale revisions, both rejection/reopen orders, photo/licence/RC renewal, a second approved vehicle, a rejected third vehicle, and vehicle-scoped expiry. All six connected Android UI tests passed on the Pixel emulator, including OTP-to-driver-draft loading. These are development checks; new D05/D06 variants still need owner visual/UAT review, physical-device document-picker checks, native-speaker review of Assamese copy, and the production policy/secret gates in [the release checklist](PRODUCTION_RELEASE_CHECKLIST.md). D01/D06 provide in-app expiry warnings; push delivery remains M14 integration. M03 town configuration is the next implementation module; duty and live work remain M04.
