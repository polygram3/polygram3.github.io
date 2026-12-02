# M03 implementation status — 25 November 2026

## Implemented

- A11 staff web screen: list, empty, loading, add, edit, saving and error states; separate e-rickshaw and carpool switches; coordinate boundary editor with a schematic preview. It follows the A11 Figma screen family. The list stays empty until staff enter approved pilot data.
- `serviceTowns/{townId}` server contract: normalized unique town name, bounded polygon vertices, independent service flags, optimistic version, audit and idempotent save receipt. Direct Firestore client access remains denied.
- Staff callables `listStaffServiceTowns` and `saveServiceTown`; phone-account callables `listEnabledServiceTowns` and `checkPickupServiceArea`; internal `requireEnabledTown` helper for later authoritative work. The e-rickshaw pickup check uses point-in-polygon on currently enabled towns.

## Verification

Cloud Functions TypeScript build and staff web production build passed. The isolated Firebase emulator smoke passed staff/phone access gates, duplicate-name rejection, action retry, stale-version rejection, invalid polygon rejection, independent service filtering, inside/outside pickup checks, audit creation and direct Firestore read denial. Test data is synthetic.

## Next integration and inputs

M05 must apply the service-area gate when creating an e-rickshaw request; M08/M09 must validate enabled origin and destination town IDs on publish/search/reservation. The current Android passenger and driver homes are demos, so searchable town selection belongs in those later live flows. UQ08 still needs approved initial towns, boundaries, stand references and service switches; UQ16 needs the staff setup runbook. M11 Free entitlement and M04 duty/presence are next in the dependency plan.

## Admin map editor update — 28 November 2026

Following manual-review feedback, A11 now offers India-limited Google place search and map-based boundary drawing. Staff can add points by clicking the map, finish and drag polygon handles, undo/clear, and reopen a saved polygon. The selected place fills the editable town name; it only centers the map and does not automatically define the service area. The coordinate editor remains available as an advanced/fallback path when Google Maps is unavailable. No town schema or server validation contract changed.

The web build and TypeScript check pass. A live Google map and Places interaction still need review with a billing-enabled, referrer-restricted development key. M03 UI acceptance remains pending that manual review; the server-side M03 emulator evidence above is unchanged. See the [map-editor change plan](../Planning/M03_MAP_EDITOR_CHANGE_PLAN.md), [staff portal setup](web/README.md), and [runtime manual verification checklist](../Planning/M01_M02_M03_RUNTIME_MANUAL_VERIFICATION.md).
