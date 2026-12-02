# M01 Figma sync and integrity report — Phase 6C-1

**Review date:** 2026-11-14 (Asia/Kolkata)  
**File:** [SafarSaathi](https://www.figma.com/design/9p6Spi1u86fe978dd1f0Lm/SafarSaathi), page `02 • Wireframe workbench` (`27:5`)  
**Sync status: Unverified. Phase 6C-1 is incomplete. Do not begin Phase 6C-2 or make design edits.**

## Recovery and persistence

| Check | Result | Evidence and limit |
| --- | --- | --- |
| Desktop session | Preserved and open | The existing Figma desktop design tab remained open. No cache/local storage reset, file replacement, frame overwrite, or reload was performed. |
| Figma saving | **Unverified** | Desktop accessibility state continued to expose “Some changes won't be synced until Figma is able to reconnect.” It initially exposed “Connection issue affecting saving.” The latter was no longer visible after a later bridge connection, but Figma never supplied a successful cloud-sync confirmation. A local plugin connection is not Figma cloud synchronization. |
| Local bridge | **Unstable** | Initially `ownerConnected: true`, `pluginConnected: false`; the plugin reported a rejected pairing token. It later reconnected (`ownerConnected: true`, `pluginConnected: true`), allowing a read of the local document, then disconnected again. The last status had both false, and no process was listening on `127.0.0.1:18765`. No Figma session reset was attempted. |
| Local `.fig` backup | **Not obtained** | Figma's supported **Save Local Copy…** action remained on “Downloading images…”. “Save partial file” opened a macOS save sheet, but its **Save** control was disabled, including when the destination was `Planning/figma-backups`. No `.fig` file exists in that folder. No partial export is being treated as a backup. |
| Independent cloud view | **Unavailable** | A new, separate browser view of the file requested Figma login; it could not inspect the saved document. Computer-use approval did not allow access to the existing Google Chrome app and supplied no reason. The official Figma MCP read returned the Starter-plan tool-call limit. None of these routes yielded a cloud-loaded node inventory. |
| Cloud persistence | **Not proven** | The only successful current node read was through the local bridge connected to the open desktop document. It does not establish what Figma's servers saved. |

**Backup location attempted:** `Planning/figma-backups/` (empty; no verified backup file). The open desktop session is the only observed copy containing the Phase 6B nodes. Do not close it until a backup or verified cloud copy exists.

## Integrity evidence and limits

The Phase 6B build, scenario coverage, prototype validation, visual QA, and screen registry reports were compared with the current local bridge read. Counts below are **desktop-local**, not cloud-verified.

| Requirement | Current finding | Cloud-verified? |
| --- | --- | --- |
| 43 editable product frames | 43 distinct native `FRAME` nodes: 5 Android core in `31:44`, 5 A01 web in `31:47`, and 33 scenario/state frames in `31:50`. The three named demo frames were excluded. Dimensions remain 38 at 360×800 and 5 at 1440×900. | No |
| 8 destination stubs | 8 distinct `FRAME` nodes in `31:41`: P01, P02, D01, D02, D05, D10, D13, A02. | No |
| Required screen IDs | Local product frame names represent S01, S02, S03, S04, S05, S07, S09 and A01, preserving S04/S07 as M14 support states. | No |
| Components and text | All 43 local product frames have at least one `INSTANCE` and one `TEXT` child. The local read showed native nodes rather than flattened product images. The Phase 6B report previously read all 43 as vertical Auto Layout; that property was not re-audited in this interrupted pass. | No |
| Design variables and bindings | The local bridge listed 3 collections (`Wireframe / Gray`, `Wireframe / Spacing`, `Wireframe / Radius`) and 20 variable definitions. Whether every referenced node binding resolves remains unverified. | No |
| 25 scenarios / 50 references | The 25 fixture JSON files still contain 50 `figmaRefs` targeting 43 unique node IDs. Every referenced ID matched one of the 43 product frame IDs in the local document read. This is a local ID comparison, not a cloud link test. | No |
| 41 navigation reactions | The Phase 6B report lists 41 source→destination pairs. Every **documented destination ID** matches a local product frame or stub. Current reaction properties and source action IDs were not re-read after the bridge dropped, so the 41 reactions cannot be certified in this pass. Six player transitions were previously tested in Phase 6B; none were replayed here. | No |
| 62-screen registry | `Planning/FIGMA_SCREEN_REGISTRY.md` still has 62 unique inventory IDs. The 8 M01/support IDs retain their links, and the 8 stubs remain excluded from the inventory. No registry references were changed. | Not applicable to local Markdown; Figma links unverified in cloud |
| Duplicate/missing frames | No duplicate product or stub node IDs in the local inventory; local counts match the reports. A cloud comparison is unavailable, so sync-created duplicates or missing cloud nodes cannot be ruled out. | No |

## Version-history checkpoint

**Not created or identified.** The requested `M01 Phase 6B — Pre-QA Baseline` checkpoint must wait until Figma reports successful sync and the saved cloud version passes an independent read. No older version was restored. Checkpoint date and reference: **pending**.

## Outstanding recovery issues and safe next actions

1. Keep the current desktop design tab open. Use Figma's supported reconnect/saving workflow and wait for an explicit synced state. Do not discard pending changes or reset the application.
2. Retry **Save Local Copy…** when image downloading and the macOS Save control work. Verify the `.fig` file exists and inspect/import a copy only in a separate safe context before claiming it contains the unsynced edits. A partial file, if one becomes saveable, needs the same content check.
3. Restore stable local bridge connectivity without resetting Figma. The prior pairing-token rejection resolved temporarily, but the bridge owner later stopped listening on port 18765. Diagnose the bridge owner process and plugin pairing before using bridge reads as current evidence.
4. After Figma confirms sync, open a separately authenticated cloud-loaded view or use a supported remote read. Compare the 43 product and 8 stub IDs, all 50 scenario references, and all 41 actual reactions against the desktop baseline. If the cloud differs materially, preserve both states and stop for recovery planning; do not silently rewrite registry references.
5. Only after the cloud comparison passes, create or identify the named version-history checkpoint and record its timestamp and reference.

## Phase 6C-2 cleanup queue — prepared, not implemented

1. **P1 — repeated labels and content hierarchy:** Remove duplicate plain-text labels beside S01/S09 selection controls and repeated S03 error and S04 permission wording; confirm each state has one clear primary message/action.
2. **P1 — A01 loading state:** Remove “Checking staff access…” from default A01 sign-in (`37:293`); keep it only on the dedicated checking state (`39:465`).
3. **P1 — variable bindings:** Audit existing color, spacing, radius and relevant text bindings after cloud recovery; repair broken or missing bindings only with a confirmed baseline.
4. **P2 — visual hierarchy:** Review heading, status, helper, error and primary-action priority across English, Hindi and A01 web states. Use the visual QA samples as the starting set.
5. **P2 — Hindi overflow/wrapping:** Recheck all Hindi variants, especially S04 permission descriptions. The sampled S04 passenger overflow was corrected in Phase 6B, but unsampled variants and post-sync rendering remain open.
6. **P2 — prototype playback:** Replay the 35 configured routes not covered by the six Phase 6B player checks, including denied/recovery paths, boundary handoffs, admin and Back/return behavior.
7. **P1 if found during cloud verification — sync discrepancies:** Queue any missing/duplicate nodes, changed text/Auto Layout/component structure, unresolved scenario links, or invalid reaction destinations for explicit recovery review before visual cleanup.

No design corrections or registry-reference changes were made in this phase. The completion rule remains unmet until the expected work is verified in the cloud-saved Figma file.
