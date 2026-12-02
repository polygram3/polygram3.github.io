# Driver documents: production release hold

**Recorded 24 November 2026.** The policy approval gate was removed from the M02 driver application flow to allow developer testing without provisioning `config/retentionPolicy`. This affects evidence upload, identity and vehicle draft saves, application submission, and staff evidence review. The Android privacy page still contains sample text. Current code can accept sensitive documents without an approved retention policy; do not deploy this flow for real applicants in this state. Use synthetic documents in development.

Before production collection:

1. Obtain client-approved retention and deletion periods, privacy-policy text, support contact, and legal/privacy review of identity-document collection (D38, UQ10–UQ11).
2. Provision the approved, effective `config/retentionPolicy` record with its version, purpose rules, and approval metadata. Replace the sample Android privacy text in every supported language.
3. Restore a server-side policy check on `uploadDriverEvidence`, `saveDriverIdentity`, `saveVehicleDraft`, `submitDriverApplication`, `getDriverReview`, `getEvidencePreview`, `approveDriverPerson`, and `approveDriverVehicle`. The UI should reflect the same state, but must not be the sole enforcement point.
4. Add an emulator test proving draft, missing, and future-effective policies block sensitive collection and review, and that an approved effective policy permits the flow. Run the Android connected test and Functions smoke test after restoring the gate.
5. Confirm the private Storage bucket, access rules, staff audit, and `VEHICLE_REGISTRATION_HMAC_KEY` are configured in the production project before enabling the driver application for real users.

This is a release requirement, not a claim that the current code enforces it.
