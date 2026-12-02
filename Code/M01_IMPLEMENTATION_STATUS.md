# M01 implementation record

**21 November 2026 — first runnable slice.** This records runtime work against the [M01 scope](../Planning/M01_REQUIREMENTS_AND_SCOPE.md); it does not change the historical design sign-off reports.

**22 November UI update:** Android S01 now follows the [high fidelity launch frame](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=92-563): full circular logo, teal hero, launch title/explanation, language selection, action placement and privacy availability. A third Assamese option remains visible to satisfy the product language contract; the referenced frame shows English and Hindi only. The layout was visually checked at 360 × 800 dp and on the larger Pixel emulator.

The Pixel comparison exposed a fixed-dp proportion error: the hero stayed 430 dp tall while the 427 × 952 dp viewport stretched the space above Continue. S01 now scales its dimensions from the 360 × 800 dp reference width and uses the frame's Inter Regular/SemiBold typography. The updated Pixel capture is [here](../Planning/m01-s01-android-implementation-qa.png); the emulator's actual clock/status indicators remain platform-rendered.

**22 November S02 UI pass:** Android phone entry now follows the [current S02 high fidelity frame](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=85-487), including the compact logo, route motif, hero text, external phone label, bordered field, action arrow, language row and privacy block. The code entry state uses the companion [code sent frame](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi?node-id=92-650). The [Pixel entry capture](../Planning/m01-s02-android-entry-qa.png) was compared against a fresh [Figma export](../Planning/m01-s02-figma-current.png). Assamese remains a third language choice as requested; the phone field starts empty and editable, with placeholder dots representing ten digits. The existing edit-number action remains available after code sending.

**22 November phone-entry update:** The S02 field now keeps `+91` visible and outside the editable text. Entry is limited to ten ASCII digits, and the view model constructs the `+91` E.164 value when requesting a code. A short number is rejected before Firebase is called. The [updated Pixel capture](../Planning/m01-s02-android-fixed-prefix-qa.png), phone entry UI test, and full OTP-to-passenger emulator test passed with a synthetic Indian number.

## Current runtime boundary — 23 November 2026

The Android path is S01 launch/language → S02 phone OTP → S03 passenger name → P01 demo home, with S09 language/settings and sign-out. S05 rechecks server-side driver eligibility and routes a new or draft applicant to D02, a submitted applicant to D05, and an approved driver to the D01 demo dashboard. The first M02 path now supports D02–D04 draft/evidence/vehicle submission, D05 status, and A02–A04 staff intake and independent person/vehicle approval. See the [M02 implementation status](M02_IMPLEMENTATION_STATUS.md) for its tests and limits.

P01 has no live pickup or ride actions; D01 has no pass or duty actions, only a GPS readiness check. The first M14 application-link and permission-readiness foundation is implemented; ride-specific links, push delivery and offline action reconciliation remain open. Full S05 active-work/break handling, M02 correction/rejection/renewal/multiple vehicles, and later service modules remain open. The privacy screen contains demo copy; approved public privacy/help/deletion destinations and native-speaker review of Assamese copy remain open.

## Initial 21 November slice (historical)

| Surface | Working slice | Boundary |
| --- | --- | --- |
| Android | S01 language/launch, S02 phone OTP and resend, S03 first passenger name, S09 saved language and sign-out; session restore from current server state; English, Hindi and draft Assamese M01 strings | S05 displays current driver person status and returns to passenger. It does not grant driver work or enter D01. Passenger home is a guarded destination placeholder. |
| Web | A01 staff email/password, password reset request, current E01/E36 authorization check, denial and sign-out | A02 is a guarded destination placeholder. No review queues are implemented. |
| Server | Callable account bootstrap/load, first passenger-name creation, language save and staff access; transactional action receipts for saves; deny-all direct Firestore rules | Role, ride, eligibility and active-work operations are not present. |
| Reuse | Android theme plus shared action, notice and page heading; Vue button, field and notice components | Extend shared components when M02 and later modules expose real states. |

## Verification of the initial slice

- Android debug/release Kotlin compilation and debug assembly passed.
- Android emulator UI test passed from phone entry through OTP, name save and passenger boundary using synthetic Auth/Functions/Firestore data. Launch navigation tests also passed.
- After the S02 UI pass, Android debug assembly, test compilation, launch-to-phone navigation, and the full OTP-to-passenger emulator test passed again.
- Functions emulator smoke test passed for account bootstrap, name retry idempotency, language save, staff denial and staff grant. Production dependency audit reported zero moderate-or-higher findings.
- Web production build passed. Desktop A01 layout and an unprovisioned staff denial were checked in the browser against the demo emulators.

## Discrepancies and remaining gates

| ID | Finding and resolution or next gate |
| --- | --- |
| M01-DV-01 | A dummy Android Firebase API key was too short for the Functions SDK to initiate a callable request. The isolated demo app now uses a valid-format emulator-only key; the Android OTP integration test passes. |
| M01-DV-02 | A malformed account response could previously default to active. Android now rejects unknown access status or language and leaves protected navigation closed. |
| M01-DV-03 | Web sign-in could clear its loading state before the staff authorization response. A single shared access-check promise now keeps the sign-in action pending through the server gate. |
| M01-DV-04 | S05 now rechecks server-side person/application/vehicle/licence eligibility and routes to D02, D05 or a D01 demo. Active-work projection, break confirmation and driver duty still need M04 contracts before S05 is complete. |
| M01-DV-05 | Draft Assamese strings cover the Android M01 screens and visible errors; native-speaker review remains required. The privacy screen has demo copy, while D43 public privacy/help/deletion URLs and support contact remain absent. |
| M01-DV-06 | The first Android S07 application-link resolver and S04 permission-readiness task are implemented. Ride/trip record resolvers, notification delivery, manual pickup and duty use remain M14/M04/M05 integration work; physical-device and process-death checks remain open. |
| M01-DV-07 | Normal builds need final Firebase project configuration, staff provisioning, App Check and abuse controls, and physical-device OTP verification before live use. Emulator results only support the isolated development slice. |

Next: build M03 town configuration, then the M11 Free branch and M04 duty/presence path; connect the M14 resolver and permissions to ride/duty workflows as those modules arrive. Complete S05 active-work/break handling and validate Hindi/Assamese copy, public destinations and two-account access with approved project inputs. The [M02 record](M02_IMPLEMENTATION_STATUS.md) tracks its 25 November lifecycle implementation and remaining release gates.

## Passenger and driver demo journeys — 22 November 2026

- S01 → S02 → S03 now lands on a P01 demo home shaped around the Figma map and bottom sheet. It shows no fabricated nearby drivers; pickup, carpool and ride actions remain unavailable until their modules are implemented. Settings and Switch to Driver work.
- `getDriverAccess` reads the current account, passenger, person, application, licence and driver–vehicle relation. D01 opens only when the person and a vehicle are approved, the application is approved, and the licence is current. S05 rechecks that server result on entry, rather than relying on cached status. Draft and pending applicants return to D02 and D05.
- D01 is a demo dashboard shaped around the off-duty Figma frame. It shows the approved vehicle, keeps pass/GPS/duty actions unavailable, and returns to Passenger or Settings. This does not grant new work.
- `getM01State` now reports approved driver access only after the full person-and-vehicle guard passes. The M02 emulator smoke checks draft, pending, and approved destinations, including a fresh account load.

**Local Android OTP setup:** Debug builds now use the demo Firebase Auth and Functions emulators by default. This prevents Android Studio's normal debug Run from sending OTP requests to the configured live Firebase project. Start the Auth and Functions emulators on ports 9099 and 5001 before running the app; Firestore must be on 8080 for server calls. Use `-PuseFirebaseEmulators=false` only when intentionally testing a configured live Firebase development project. Release builds do not use emulators.

## M01/M14 recovery foundation — 23 November 2026

- Android handles `safarsaathi://app/driver-application/{ownerUid}` through a transient current-state resolver. The bounded target ID survives sign-in, activity recreation and process restart in private local state until it is resolved or dismissed. The app compares it with the signed-in account, then rechecks the current server-side driver application/access before opening D02 or D05. Unknown, missing and other-account links return to P01 with an explanation. This is an application-link contract only; ride/trip links and push delivery await their owning modules.
- Cold start, language save, passenger return and permission return recheck E01/E02 and, for retained driver context, current driver access. A remembered driver mode is scoped to the signed-in UID and never grants work. Private screens stay closed while the server check is pending or unavailable; Recovery offers retry or sign-out. Stale asynchronous callbacks cannot reopen a previous state after a new restore begins.
- S04 now checks passenger coarse location, driver precise location/GPS, and Android 13+ notification permission when a feature requests it. The user can retry or open system settings. The current P01/D01 demo surfaces expose location/GPS readiness without enabling pickup or duty. Manual pickup, live alerts and duty integration remain M05/M04 work; notification permission is not requested before alerts exist.
- Verification: Android Kotlin compilation, unit routing tests and six connected UI tests passed on the Pixel emulator with synthetic Firebase. The signed-in journey covers return from S04, an owned draft link and a wrong-account link; a separate test carries a protected link through OTP and account setup. Physical-device permission/settings return and process-death recovery remain unverified.
