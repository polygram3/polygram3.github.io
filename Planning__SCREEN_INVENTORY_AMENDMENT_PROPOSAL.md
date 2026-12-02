# Screen inventory amendment reconciliation

**Reconciled 21 November 2026:** The D33–D53 planning decisions below are incorporated into the existing 62 rows of [SCREEN_INVENTORY.md](SCREEN_INVENTORY.md), with no new screen ID. D54 resolves the former D18 unbooked-edit ambiguity. This ledger preserves what changed; the inventory is now the current screen contract. Formal client confirmation remains unsigned, and external content, privacy and checkout gates retain their stated status.

| Existing ID(s) | Proposal | Classification | Trace |
| --- | --- | --- | --- |
| A12, D07–D09 | Authorized admin edits the single paid package's price/duration; show current terms, grant-time start, preserved issued terms and Paid activation gate. | A12 action plus form state/confirmation dialog; driver display states. No new screen. | D34,D37,D39–D41 |
| S01, S09 | Privacy before OTP; privacy, help/support and hosted deletion-request links from settings. | Navigation actions to external hosted pages. No new Android screen. | D43,D52 |
| A01 | Individual email/password, reset-link action and email-return/error states. | Existing screen states and external email flow. | D42,D53 |
| D05, A03–A04 | Show final rejection reason and passenger access; authorized admin reopens the same application with an attributable reason/history. | Existing status state plus admin action/confirmation. No duplicate profile or screen. | D44 |
| D03, A03–A04 | Masked Aadhaar evidence; no separate live selfie. | Evidence component/checklist states within existing screens. | D36,D38 |
| D01,D07,D10,D16–D18,D21,P10–P11,P13,A12 | Separate pass/shift clocks; publication-time pass snapshot keeps eligible published carpool bookable after pass expiry; already-issued terms survive mode switch. | Existing eligibility/status states and explanatory labels. | D33–D35 |
| P07–P08,D13–D15 | Fare due at drop-off and receipt separate; no self-service cancellation after PIN. | Action visibility and state changes; pre-pickup reason dialog remains. | D45,D46,D50 |
| P14,D18,D21–D22 | Passenger T−15 online cutoff remains; driver carpool cancellation only before departure; after departure use booking-linked issue. | Action gate, confirmation dialog, issue navigation. | D47,D50 |
| S10–S11,A05–A08 | Shared five issue categories; Open/In review/Resolved with note-only resolution; keep original events immutable. | Selection component and existing issue states. | D48,D49 |
| A10 | Audited staff-only phone view and external call; individual obligation review for verified deletion requests. | Existing screen action and restricted detail/dialog; no deletion queue assumed. | D51,D52 |
| D18 | Published trip details cannot be edited even before the first booking. No ETA update or other driver edit remains; changed trip details require cancellation before departure and a new publication. | User-confirmed D54; reflected in the D18 inventory row and current Figma copy. | D54 |

The externally hosted privacy/help/deletion pages are outside the 62 Android/admin IDs. A dedicated in-app deletion status, admin deletion queue, standalone account page or other route would be a **new screen proposal requiring separate approval and ID assignment**. The current source inventory, transitions, navigation, journeys and lifecycles carry these decisions; the [Figma registry](FIGMA_SCREEN_REGISTRY.md) links the current frames. Approval and runtime verification remain separate records.
