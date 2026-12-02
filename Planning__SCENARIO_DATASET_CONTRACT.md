# Phase 5 — scenario dataset contract

Store future synthetic fixtures at `Planning/scenarios/M##/<scenario-id>.json`. Use one scenario per coherent role and business-rule state, with only the fields needed to explain the linked frames. The authoritative field names and enum meanings come from [DATA_SCHEMA_DEFINITIONS.md](DATA_SCHEMA_DEFINITIONS.md), and screen/entity ownership comes from [SCREEN_DATA_MAPPING.md](SCREEN_DATA_MAPPING.md). Fixtures are design inputs, never production seed data or live users.

## Required envelope

```json
{
  "scenarioId": "M01-001",
  "featureModuleId": "M01",
  "screenIds": ["S01", "S09"],
  "entityIds": ["E01", "E02"],
  "userRole": "passenger",
  "businessRuleState": {"decisionIds": ["D02", "D43"], "description": "..."},
  "syntheticRecords": {"E01": [], "E02": []},
  "expectedUiState": {"S01": "...", "S09": "..."},
  "figmaRefs": [{"screenId": "S01", "nodeId": "...", "variant": "...", "url": "..."}]
}
```

Also record `schemaContractVersion`, `scenarioVersion`, `assumptions`, and `sourceRefs` (`R`, `D`, `Q`, `UQ`) in every file. Use stable opaque synthetic IDs; distinguish server time from device time; use integer INR minor units and the Phase 4 enum values. Do not include real phone numbers, Aadhaar digits, PINs, precise live coordinates, or credentials. Where a protected value is material to UI review, use an explicitly synthetic display fixture that never travels to export/public surfaces.

Each frame caption and the [Figma screen registry](FIGMA_SCREEN_REGISTRY.md) should carry the scenario ID, JSON path, scenario version and exact Figma node ID. Figma text is a reviewed snapshot of JSON data, not a live binding. When a field or state changes, search the repository for the entity/field and scenario ID, identify linked frame IDs from `figmaRefs` and the registry, update affected instances/overrides, and record the changed version and review date. There is no assumed automatic JSON-to-Figma synchronization.

Two intentionally small fixtures validate the convention: [Android example](scenarios/M01/DEMO-M01-001.json) and [admin example](scenarios/M01/DEMO-M01-002.json). They are labeled `DEMO` in Figma and do not complete S01, S09 or A01. Phase 6 creates scenario files alongside each feature's wireframes; it does not need a 62-screen dataset up front.
