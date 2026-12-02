# M01 navigation, guards and recovery

This is a Phase 6A overlay on [screen transitions](SCREEN_TRANSITIONS.md), [navigation architecture](NAVIGATION_ARCHITECTURE.md) and [M01 scenarios](M01_SCENARIO_MATRIX.md). It preserves their IDs. A Figma connection illustrates a branch; Firebase Auth and current server records decide the real branch.

## Transition contract

| From / action | Guard and authoritative input | Success | Failure, Back and interruption |
| --- | --- | --- | --- |
| ROOT→S01 | Resolve device/saved language and Auth session; E01 access checked | Signed out→S02; verified unnamed→S03; named passenger→P01; permitted retained driver mode→D01 | Startup/offline uncertainty stays S01; do not expose private detail. Back exits app. Remembered mode is a preference, never authority. |
| S01 Continue/Privacy | Language selected; privacy URL from approved E32 when available | S02 or guarded resume; Privacy→EXT hosted page→S01 | Missing hosted content shows unavailable state; no invented page. |
| S02 request/verify | Firebase Auth challenge result, network and provider limits; current E01/E02 after success | New/unnamed→S03; named→P01 or permitted intended D01 | Invalid, expired, rate-limited, offline and provider errors remain S02. Resend begins a new challenge only when provider allows. Back→S01 and drops untrusted protected intent. |
| S02 interrupted by app closure | Requery Firebase Auth on reopen | Verified session follows E02 branch | Unknown/failed→S02. Code reuse and challenge persistence are unspecified; do not claim automatic completion. |
| S03 Save | Auth UID and trimmed nonempty name; server save confirms E02 | P01, or guarded intended destination if allowed | Empty/offline/save error remains S03; Back→safe S01/S02; booking remains gated. |
| P01→S05 Switch to Driver | Active E01, E03 and current restrictions | No E03→D02; pending/correction/rejected→D05; approved→D01 | Restricted/invalid session→S02; S05 shows reason and returns P01. D01 rechecks all work eligibility. |
| D01→S05 Switch to Passenger | Current E09 and authoritative active work | Idle off-duty/break→P01; on-duty idle→confirm break, then P01 | Break write failure stays D01/S05. Underway ride→D13. Back dismisses S05 and retains driver context. |
| P01/D01→S09 Save | Valid Auth, supported language, successful E01 preference write | Return exact origin/current active context | Save failure stays S09; Back returns without changing work. Hosted links→EXT then return. |
| P01/P02/D10→S04 | OS location/notification/GPS state at point of need | Passenger manual pin→P02; driver after grant→D10 recheck | Denial returns origin with gated action. S04 never grants driver duty. |
| Protected PUSH→S07 | Authenticate then fetch current server target and membership | Current owned target→its existing inventory screen | Missing Auth→S02; stale/unauthorized target→safe P01/D01. Back never opens stale payload. |
| Web ROOT/protected URL→A01 | Firebase password Auth, current E01 active, E36 enabled/admin | A02 or intended authorized admin route | Invalid/expired/disabled/offline→A01; reset→EXT email then A01. Browser Back to a protected URL rechecks guard. |

## State invariants

1. **Authentication precedes data.** Cached E01/E02 or a prior UI frame does not constitute a valid session. No protected Android/admin frame displays private content on failed session check. R01,R23; D03,D23,D26.
2. **Role is capability, not navigation.** S05 may route to D01 but cannot issue work permission. The current approved person/vehicle, documents, restriction, pass and duty/GPS gates are enforced at their owning module actions. An applicant or suspended driver retains passenger access. R01–R04,R10,R21,R24; D03–D04,D13,D24,D27.
3. **Active work survives mode and language changes.** Idle on-duty switch to passenger commits a break first. Underway driver ride remains accessible and cannot be hidden by Back or a role toggle. Language save retains the current active route. R01,R10,R22; D02–D03,D13.
4. **Auth interruption has bounded recovery.** S02 displays an in-progress state while open. On restart S01 rechecks Auth; a verified result follows E02 presence, otherwise S02 resumes safe entry. An OTP attempt is never modeled as an E29 booking/action receipt. R01,R23; D03,D26.
5. **Permissions are requested where needed.** Passenger location denial leaves manual pickup usable. Driver GPS denial blocks duty at D10. Notification denial may affect alert delivery but does not create an M01 access right. R09,R18; D12.
6. **Restricted/deletion account:** D52 stops new work after ownership verification and restriction, while existing obligations require individual review. This packet only shows an access reason/link; it does not implement erasure or alter active booking state.

## Explicit open decisions

- **S09 missing or invalid return destination:** Phase 6C-4 does not select an arbitrary P01 or D01 fallback. Keep the user on a safe Settings state while the current session, role and active route are re-resolved; only a currently authorized destination may be opened. The final fallback when resolution remains impossible requires a product/implementation decision. This is a runtime guard contract, not a simulated successful Save.

- Cold-start mode preference and interrupted OTP form retention are presentation assumptions pending product/implementation review; neither grants access.
- Firebase OTP duration/limit/format and exact error text require configured test-project evidence. No fixed values are asserted here.
- The language fallback for an unavailable Assamese translation and exact handling of language save while offline need localization review. This packet supplies English/Hindi content and marks Assamese as a later coverage gate.
- Approved privacy/help/deletion URLs and support contact are required for final link review (D43; UQ11). The reset email flow is external and client provisioning remains D53.
