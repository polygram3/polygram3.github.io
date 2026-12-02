# M11 Free branch and M04 duty status — 25 November 2026

## Implemented

- Server-issued 12-hour Free driver pass with approval and document gates, one active pass per driver, idempotent action receipts, immutable expiry and Free-mode enforcement. Admin A12 now reads the real policy and package state; Paid activation remains disabled in this build.
- Driver D01/D07/D10 Android screens for pass status, approved e-rickshaw selection, GPS readiness, duty start, break, resume and end. Returning to Passenger mode or signing out always confirms an off-duty state with the server; an on-duty shift is placed on break before the transition.
- A separate 12-hour shift, transactional vehicle lock shared by all approved drivers of one registration, current service-town GPS gate, server-validated heartbeat, approximate public marker and 60-second stale hiding. A foreground location service continues heartbeat while duty is active. Firestore is the server-owned pilot projection for presence; the original RTDB proposal is deferred until pilot load figures are known.

## Verification

Cloud Functions and staff web production builds passed. Android debug assembly and unit tests passed. All six existing connected Android UI tests passed on the Pixel emulator. The isolated Firebase emulator test passed Free issuance/retry, policy gate, staff access, enabled-town location, shared vehicle lock, break/resume with unchanged shift expiry, end, marker removal and 60-second staleness. Tests use synthetic approvals, towns and coordinates; the connected suite does not yet drive a real GPS duty session.

## Remaining integration and gates

- M05 must consume `listPublicDrivers` and recheck pass, shift, location and active-request state when a passenger creates a real request. M08/M10 must add scheduled carpool T−30 duty pause and ride-aware break/end protection. Those transaction records do not exist yet.
- The D08/D09 paid checkout path, package editing and audited Free/Paid policy switch remain gated development work under D40/D41. No production Paid activation is possible in this build.
- Physical-device GPS, background service behavior, notification permission handling and localized copy need owner/UAT review. UQ08 pilot towns and UQ09 target-device/load inputs remain open. The location source is device GPS; this implementation does not assert protection against location spoofing.
