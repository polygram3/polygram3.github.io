# M07 e-rickshaw fulfillment implementation

Status: implemented locally in the Android app and Cloud Functions. Not deployed or released.

## Scope

- P07 active passenger ride, P08 reasoned cancellation, D13 driver assignment, D14 online pickup PIN, D15 completion and separate cash/UPI receipt, plus shared booking issue entry/status.
- The existing M06 fare acceptance creates the assigned booking. M07 uses participant-scoped callables and server transactions for arrival, five-minute no-show, PIN start, cancellation, completion, and receipt acknowledgement. Each action has a stable retry ID and an append-only booking event.
- The duty foreground service sends precise GPS only while its shift has an active booking; public discovery continues to use the existing approximate, eligibility-checked presence. The passenger sees the last location and a paused state after freshness expires. Terminal rides stop exposing precise location through the booking read.
- The passenger PIN is decrypted only by a passenger-scoped callable. The driver submits four digits for server verification; the PIN is never queued offline or directly readable from Firestore.
- Completion and receipt intents are stored separately on the Android device and retried with their original IDs when connected. A completed ride can remain payment-outstanding, and the driver dashboard can reopen an outstanding receipt after restart. An authoritative conflict remains visible for review.
- Booking-linked issue reports use the five D48 categories with an optional note. The reporter can see the latest issue status and resolution note; staff triage and resolution are M13 scope.

## Design and architecture

The five M07 Figma frames were read for screen structure, controls, and navigation. Android M01–M05 and shared M06 controls supply the visual language. M07 reuses the existing map, hero, card, notice, button, palette, typography, and application state/navigation patterns. Strings are supplied in English, Hindi, and Assamese.

## Validation

- Cloud Functions TypeScript build: passed.
- Android compile, unit tests, lint, and debug APK assembly: passed.
- M07 Firebase emulator smoke: passed for participant isolation, PIN privacy and verification, private location, arrival, wait/no-show, cancellation cutoff, completion, outstanding/received payment, and issue reporting/status.
- M06 and M05 Firebase emulator regression smoke: passed.

## Remaining gates

- Two-phone visual and runtime verification of all M07 states, real GPS pause/recovery, external maps, offline queue reconnection, and lock-screen behavior remains to be done on devices. The emulator smoke uses synthetic bookings and does not establish these device-level behaviors.
- Issue administration and full trip history belong to M12/M13. D38/UQ10 precise-location and issue-note retention policy is a pre-launch approval gate; no retention period is hardcoded.
- New Cloud Functions and the ride booking index must be deployed before non-emulator clients can use M07. No deployment, push, merge, or publish was performed.
