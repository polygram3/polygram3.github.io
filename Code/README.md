# Code

The implemented SafarSaarthi app and supporting code belong here. Build configuration can stay at the repository root when required by the tooling.

## Current runtime boundary

- [M01 implementation record](M01_IMPLEMENTATION_STATUS.md): passenger onboarding, language/settings, staff sign-in and server-checked driver routing.
- [M02 implementation status](M02_IMPLEMENTATION_STATUS.md): driver application, targeted correction, rejection/reopen, document renewal and multiple-vehicle review paths are implemented and emulator-tested. Production and owner-review gates remain open.
- [M03 implementation status](M03_IMPLEMENTATION_STATUS.md): staff town configuration, service-specific town reads and e-rickshaw pickup boundary checks are implemented and emulator-tested. Initial pilot towns remain an operational input.
- [Free pass and duty status](M11_M04_IMPLEMENTATION_STATUS.md): server-issued Free passes, Android pass/duty screens, shared-vehicle duty lock, foreground GPS heartbeat and 60-second public-marker freshness are implemented and emulator-tested. Paid checkout remains later work.
- [M05 implementation status](M05_IMPLEMENTATION_STATUS.md): the selected-driver request server flow, 45-second deadline, participant actions and recovery reads are emulator-tested. Android P01–P05 and D11 screens are built; device and locked-screen alert verification remain open.
- [M07 implementation status](M07_IMPLEMENTATION_STATUS.md): Android passenger/driver ride fulfillment, participant-scoped transitions, PIN, tracking, completion, direct receipt, and booking-linked issue entry.
- [M01/M14 recovery foundation](M01_IMPLEMENTATION_STATUS.md#m01m14-recovery-foundation--23-november-2026): Android application-link resolution, permission readiness and server-checked return paths. Ride-specific recovery remains open.
- Local setup: [Android](android/README.md), [staff web portal](web/README.md), [Cloud Functions and evidence workflow](cloud-functions/README.md).

The [development phase plan](../Planning/DEVELOPMENT_PHASE_PLAN.md) gives the remaining dependency order. Runtime evidence in these status records does not imply client or production approval.
