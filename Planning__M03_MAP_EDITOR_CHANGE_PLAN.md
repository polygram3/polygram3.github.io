# M03 service-town map editor change plan

**Status:** Web implementation started 28 November 2026; live Google Maps review and owner UI acceptance pending.

## Problem and decision

Entering every latitude and longitude in A11 is difficult and makes the service boundary hard to judge. The primary path is now an India-limited town search followed by drawing points directly on a Google map. The existing coordinate editor remains available for precise edits and when the map cannot load. The Google place result centers the map; staff define the actual service polygon. No automatic municipal boundary is inferred from a place result.

## Admin flow and acceptance

1. **Find:** Open Add town, search for a city such as Kamptee, and select the result with the correct state/country. The map fits the result's viewport. The selected place fills an editable town name.
2. **Draw:** Click Draw boundary, add three or more points, then Finish boundary. Show a shaded polygon and allow moving handles, adding points, undoing the last point, and clearing the shape. Existing towns reopen with their saved boundary fitted on the map.
3. **Review and save:** Choose e-rickshaw pickups and carpool routes independently. Keep both disabled for new towns until staff explicitly choose them. Save only a valid name and boundary; show server errors for duplicate names, invalid/crossing polygons, or stale edits. Reopening the town must preserve its points and switches.
4. **Fallback:** If the Maps key is missing, billing/API access fails, or the script cannot load, explain the problem and expose manual coordinate editing. The same `saveServiceTown` callable and server validation apply.

Manual acceptance should cover the search result for Kamptee, point placement, finishing and editing, undo/clear, save/reload, the two service switches, malformed polygons, narrow layouts, keyboard focus, and the no-map fallback. Record outcomes in the [M01–M03 runtime checklist](M01_M02_M03_RUNTIME_MANUAL_VERIFICATION.md).

## Technical scope

- `ServiceTownMap.vue` loads Google Maps only when the editor opens. Places Autocomplete (New) restricts results to India; a selected result supplies map location/viewport.
- The map uses click events to collect latitude/longitude vertices and an editable polygon for later adjustment. It does not use Google's removed DrawingManager.
- A11 continues to save the existing `boundary.vertices` array of 3–60 points, name, independent service flags, optimistic version, and action ID. The M03 Cloud Functions and Firestore schema do not change.
- Configure a billing-enabled Google Cloud project with Maps JavaScript API and Places API (New), and a referrer/API-restricted browser key in `VITE_GOOGLE_MAPS_API_KEY`. Keep separate development and production keys and monitor usage; no key is committed.

## Verification and remaining gate

The web production build and TypeScript check cover compilation. A live map interaction cannot be claimed until a development key is configured and an admin performs the manual review. M03 server-side emulator tests remain valid for the unchanged polygon contract. M05 and M08/M09 still need to consume the saved service-area rules in their own live workflows.
