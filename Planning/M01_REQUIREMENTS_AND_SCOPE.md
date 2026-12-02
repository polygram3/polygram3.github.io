# M01 requirements and scope — Phase 6A

**Status:** design planning, 13 November 2026. The accepted internal baseline is not signed client validation. This packet preserves the 62 inventory IDs and the Phase 4 schemas. [Scenario matrix](M01_SCENARIO_MATRIX.md), [data mapping](M01_SCREEN_DATA_MAPPING.md), [navigation](M01_NAVIGATION_AND_STATES.md), and [Figma plan](M01_FIGMA_EXECUTION_PLAN.md) form one review set.

## Owned screens and boundaries

| ID | Purpose and form | Required M01 coverage | Trace |
| --- | --- | --- | --- |
| S01 | Android launch page | First launch, device/saved language, session resolution, privacy link | R01,R22; D01–D03,D43 |
| S02 | Android phone/OTP page | Number entry, request, code entry, verification, resend, failure and pre-OTP language | R01,R22; D02–D03 |
| S03 | Android name page | Verified account without E02, nonempty name, save failure | R01; D03 |
| S05 | Android role-switch task surface | New applicant, pending/correction, approved, idle duty break, underway block, lost eligibility | R01,R10; D03–D04,D13,D44,D52 |
| S09 | Android language/settings page | Saved language, change without losing context, privacy/help/deletion links | R22; D02,D43,D52 |
| A01 | Web staff sign-in page | Individual email/password, reset email, session expiry, E36 authorization | R20,R26; D23,D42,D53 |

**Supporting M14 states:** S04 is the point-of-need permission task for passenger location/manual pickup and driver GPS readiness (R09,R18; D12); S07 is the current-state resolver when a protected notification/deep link arrives without a current session (R18,R23; D26). They are M14-owned and do not become M01 screens. S08's booking/action reconciliation is outside this packet; OTP verification is an Auth challenge, not an E29 action receipt. P01, D01, D02, D05, D13 and A02 are named destinations only. M02 owns application/review, M04 owns duty, M05 owns booking, M11 owns passes, M13 owns queues. No destination workflow is designed here.

## Confirmed behavior

1. Android uses Firebase phone OTP and a nonempty passenger name. The same E01 UID can retain passenger access while applying to drive. No second driver account is created. R01; D03.
2. Android supports Assamese, English and Hindi. Device language selects a supported default, otherwise English; S02 exposes language choice before OTP. S09 changes the signed-in preference without losing active work. This packet provides English/Hindi copy and reserves Assamese translation for the full language review. R22; D02.
3. Driver mode is a guarded view of the same account. An absent E03 goes to D02; pending/correction goes to D05; an approved person may enter D01, where M02/M04/M11 gates still govern work. Passenger mode persists for applicants, rejected and suspended drivers. Idle on-duty switching to Passenger requires a confirmed break; an underway driver ride remains open. R01,R10; D03,D13,D44.
4. A client-selected role or cached claim never grants driver work. Current E01, E03, relevant E07 and restrictions are checked by the server at privileged actions. An invalid session returns to authentication; Android Back cannot expose protected data. [Authorization](AUTHORIZATION_AND_SECURITY.md); D24,D26,D52.
5. Admin is a separate web account type. Individual staff use email/password, E36 must be enabled, reset is an A01 action through external email, and protected A02–A12 routes recheck authorization. D23,D42,D53.
6. Privacy is reachable before OTP from S01. S09 links privacy, help/support and an external hosted account-deletion request. Final hosted content/contact remains pending client approval. D38,D43,D52.
7. Passenger location denial allows manual pickup via P02; driver GPS is required at D10 to go on duty. These are point-of-need S04 states, not a universal launch permission gate. R09,R18; D12.

## Screen versus state classification

| Variation | Classification |
| --- | --- |
| First launch, restoring session, startup error | S01 component/page states |
| Phone entry, code sent, sending, verifying, invalid/expired, resend, rate limit, offline | S02 states; resend is an action, not a screen |
| Name empty/invalid/saving/offline | S03 states |
| Pending applicant, no driver profile, approved, eligibility lost, break confirmation, underway block | S05 states; break confirmation uses the existing Dialog family |
| English/Hindi selection and save failure | S09 states; language choice on S01/S02 is local selection control |
| Location/notification/GPS denied or allowed | S04 states or OS `EXT` permission prompt |
| Protected link with missing/expired session | S07 resolver state → S02 or A01 as platform permits; no stale action |
| Staff reset, disabled staff, expired session | A01 states; reset email is `EXT` |

## Unresolved or illustrative inputs

- OTP length, expiry duration, resend cooldown, rate-limit thresholds, Android phone-number formatting and Firebase interruption behavior are **not fixed product rules** in the source. Prototype copy may say “try again” and show a disabled resend control, but no invented countdown or retry count. UQ12 covers provisioning/test limits; implementation must follow configured Firebase behavior.
- The exact remembered role after cold start, persistence of an unfinished phone/code form, and offline access to a cached signed-in Home are not fully specified. This packet uses a clearly labeled safe simulation: recheck session; if uncertain, show S01 recovery and block protected actions until Auth resolves. Do not treat cached mode as authority.
- E01 has no `profileComplete` or `sessionStatus` field. Name completion is derived from existence of a valid E02; Auth challenge/session state and OS permission/connectivity are presentation fixtures, never added to Firestore records here.
- D43 hosted URLs and contact are unapproved. Fixtures use inert example URLs/labels. No account-deletion status screen or in-app deletion workflow is inferred.
- Approved person alone does not prove an approved vehicle, pass, licence, duty or GPS. Those checks are displayed as a handoff to D01/D10 and not performed by S05 navigation alone.

## Coverage acceptance

S01/S02/S03/S05/S09/A01 each has at least one scenario and mapped fields. The matrix covers first/returning account, English/Hindi, OTP success and failures, session restoration/expiry, role gates, permission denial, protected link recovery and staff access. Any claim of release-ready localization requires Assamese copy and client-approved hosted content in a later phase.

**Phase 6A validation:** 25 scenario files cover all six M01 IDs and the two selected M14 support IDs; 35 canonical E records span 11 Phase 4 entity families. Every canonical record has the required `schemaVersion`/`updatedAt` and required entity fields; scenario references resolve to one canonical key. The copy fixture contains 62 populated English/Hindi keys and an English admin set. No product Figma node or new component was created. This is structural design validation, not a Firebase Auth, client localization or access-control test.
