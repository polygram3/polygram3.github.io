# M01 functional corrections — Phase 6C-3

**Status (15 November 2026):** All eight Phase 6C-3 failures now have verified static wireframe corrections. Phase 6C-4 replaced the earlier M01-021 manual-only contract with origin-specific passenger, driver and active-ride Save/Back routes, EN/HI failure states and a guarded direct-entry state. The Phase 6C-3 ledger below is historical; current evidence is in [Phase 6C-4 final validation](M01_PHASE6C4_FINAL_VALIDATION.md). The user confirmed a current recoverable local backup. Cloud sync remains an independent outstanding verification item.

## Safe-edit gate

Before each mutation, confirm the open file is `SafarSaathi`, current page `27:5`, and the addressed frames and components remain readable/editable. The user confirmed a current recoverable local backup and explicitly kept cloud sync as a separate outstanding item. Preserve the current desktop tab. If the bridge disconnects, an edit fails, or node read-back differs, stop and ask the user for assistance.

After **each small batch**, read modified nodes and reactions back through the bridge, render affected frames, confirm frame/instance counts and IDs are unchanged, confirm fixture `figmaRefs` and destination IDs still resolve, and record the changed node IDs/result below. No mutation should be counted corrected until it passes this verification.

## Batch 1 — critical Auth and access

| Scenario | Exact existing nodes | Correction to apply after safe-edit gate | Verification |
| --- | --- | --- | --- |
| M01-009 | S01 `37:78`: text `37:80`/`37:81`, retry instance `37:153`; pending S01 `37:74` | Make `37:78` the resolved “Could not check your account. Try again.” state and remove/hide its simultaneous checking line `37:80`. Change only `37:153` reaction from `37:83` to the existing pending/recheck frame `37:74`. Label the check outcome as a static branch; never imply live Auth. | Read `37:78` text and `37:153` destination; render `37:78`; confirm `37:74`, `37:83`, S02 `37:40` remain intact. |
| M01-007 | S02 `37:118`: plain text `37:122`, disabled instance `37:169` | Use a clearly enabled Edit number/Back action on the existing frame, routing safely to phone entry `37:40` or launch `37:47`; leave resend/request disabled while provider rate-limits. Keep the masked fixture value and do not invent a wait time. | Read enabled action and reaction; render; confirm no protected destination and unchanged fixture. |
| M01-016, M01-023 | S05 `37:206` CTA `37:276`, S05 `37:212` CTA `37:280` | Change each “Stay here” button label to a passenger-return label matching its already-configured P01 `38:411` destination. Do not alter suspension/restriction state or grant D01 access. | Read instance label and reaction for both; render both; verify no D01 route. |
| M01-020 | A01 `37:304` denied form and `38:323` action; A01 sign-in `37:293` | Replace misleading denied-state “Sign in” affordance with a clear Return to sign-in/Try again action routed to `37:293`, or provide a separate explicit Back action within the same frame. Do not route denied E36 to A02. | Read label and reaction; render; verify A02 `38:429` is absent from denied-state reactions. |

## Batch 2 — language, Settings and account restriction

| Scenario | Exact existing nodes | Correction to apply after safe-edit gate | Verification |
| --- | --- | --- | --- |
| M01-001 | S01 EN `37:47`: language instances `37:64`/`37:70`, privacy text `37:52`; S01 HI `37:87`: `37:137`/`37:151`, privacy `37:92`; S02 EN `37:40`: change-language text `37:43`; S02 HI `39:441`: `39:444` | Make pre-OTP language choice a real, labeled choice with a route between the existing English/Hindi entry frames, preserving current selected state and phone context. Give S02 language change a usable action. Give S01 privacy a proper target; until D43 URL is approved, clearly mark unavailable content without inventing a page. Preserve the existing Continue/Send code branches. | Read every changed action/reaction, render four frames, follow English/Hindi route table manually. Confirm S01 `37:72→37:40` and `37:159→39:441` remain. |
| M01-021 | S09 EN `37:218`: language `37:257`/`37:266`, Save `37:284`, links text `37:223`–`37:225`; S09 HI `37:234`: `37:259`/`37:264`, Save `37:282`, links `37:239`–`37:241`; failure `39:458`, retry `40:489` | Define Save and Back as returning to the exact entry origin, including active driver/passenger context; current Save nodes both point to D01. Use the existing frames and state captions. If the local prototype cannot encode origin-aware return safely, keep this as an explicit manual route contract and ask before using another tool/strategy. Keep save failure in S09 and chosen language. Turn hosted items into clear actions or unavailable states pending D43 approved URL/contact. | Read Save/Back configuration; manually review P01 and D01 entry cases; verify failure never lands in unrelated role or language. Render EN/HI/failure. |
| M01-023 | S05 restricted `37:212`: text `37:215`/`37:216`, status `37:255`; S09 restricted `37:227`: text `37:230`–`37:232`, deletion list item `37:261` | Clarify D52: verified restriction blocks **new work**; existing rides/bookings require review; passenger account access is distinct from new booking permission. Keep hosted deletion request visibly unavailable until approved D43 URL, then link the existing item to that `EXT` destination. Do not claim erasure, a fixed deadline, or automatic cancellation. | Read copy and link state; render; confirm restricted S05 has no D01 route and existing obligations remain explicit. |

## Batch 3 — supporting journeys and content clarity

| Scenario | Exact existing nodes | Correction to apply after safe-edit gate | Verification |
| --- | --- | --- | --- |
| M01-017 | S04 EN `38:344`: settings text `38:347`, manual action `38:398`; HI `38:349`: settings `38:352`, manual `38:394` | Show Open settings as an explicit action/OS handoff annotation; retain manual pickup routing to P02 `38:420`. Reduce repeated permission wording only where it obscures the choice. Do not claim Figma can grant permission. | Render EN/HI, read manual reactions, confirm Hindi text fits and P02 route remains. |
| M01-022 | S07 EN `38:364`: checking heading `38:365`, sign-in line `38:366`, loading instance `38:390`, Continue `38:406`; HI `38:369`: `38:370`/`38:371`/`38:392`/`38:408` | Make these existing frames unambiguously “sign in required” after a resolved missing session. Keep S02 English/Hindi routes. Document post-Auth target re-resolution, stale/unauthorized fallback and Back guard as runtime checks rather than simulated success. | Read text and reactions, render EN/HI, confirm no stale target or protected detail is exposed. |
| M01-018 | S04 driver EN `38:354`, HI `38:359`, Open settings `38:400`/`38:404` | Preserve GPS-denied/new-duty-block copy. Mark OS settings and D10 recheck as external validation. Do not fabricate OS-granted state or mark it pass from a Figma link. | Inspect action text/connection; runtime OS round trip remains blocked by tooling. |
| M01-024 | A01 sign-in `37:293` reset text `38:331`, requested `37:288` | Preserve reset entry and neutral requested copy; verify configured `38:331→37:288`. Mark actual email delivery and return for provisioned staff account as external test. | Read reaction and render; no claim of email delivery. |

## M01-021 manual origin-return contract — historical Phase 6C-3 state, superseded

The two Save instances `37:284` and `37:282` no longer point to D01; read-back confirms neither has a reaction. This prevents a false role change, but **does not implement Save** in the static prototype. The English/Hindi frames visibly say that Save and Back return to the exact entry screen while active work is retained. Implement and verify the following before calling M01-021 resolved:

| Entry context | Successful Save | Back or save failure |
| --- | --- | --- |
| Passenger P01 `38:411` | Persist selected language, return to guarded P01/current passenger route. | Back returns to the same passenger route without writing; failure remains S09 with the chosen language. |
| Driver D01 `38:414` | Persist selected language, return to guarded D01/current driver route without changing duty or ride state. | Back returns to the same driver route without writing; failure remains S09 with the chosen language. |
| Another active origin | Re-resolve the current authorized origin and active work before return. | Never jump to a different role or protected stale route. |

The existing failure frame `39:458` now represents Hindi selected and `40:489→37:234` retries in Hindi S09. A supported origin-aware prototype or runtime verification is still needed; do not treat the manual contract as click-through evidence.

## Deferred visual refinement

Repeated standalone labels in S01/S02/S03/S09, oversized mostly empty Error/Permission instances, decorative treatment, premium color, icons, shadows and pixel-perfect typography can wait for high-fidelity design unless a specific duplicate hides an action or creates a false state. The current 360×800 Hindi review found no obvious clipping after the historical S04 fix. Do not add frames or rebuild shared components solely for polish.

## Change log

| Batch | Modified Figma node IDs | Read-back and render result | Frame/reaction/fixture integrity | State |
| --- | --- | --- | --- | --- |
| 1 | `37:80`, `37:153`, `37:169`, `I37:169;28:4`, `37:70`, `37:151`, `37:43`, `39:444`, `37:52`, `37:92` | Bridge read-back confirmed text, visibility, enabled button component and all eight relevant routes; six affected frames rendered in `Planning/phase6c3-qa/` | S01 Continue routes unchanged; existing frames and selected language instances retained; D43 privacy URL still unapproved | Verified; M01-001, 007, 009 corrected at static wireframe level |
| 2 | `I37:276;28:4`, `37:276`, `38:347`, `38:352`, `I38:323;28:4`, `38:323` | Bridge read-back confirmed button labels, OS handoff copy and reactions; S05, S04 EN/HI and denied A01 rendered | `37:276→38:411`, both manual pickup routes `→38:420`, denied `38:323→37:293`; no denied A02 route | Verified; M01-016, 017, 020 corrected at static wireframe level |
| 3 | `37:215`, `37:216`, `37:230`–`37:232`, `I37:261;30:21`, `I37:280;28:4`, `37:280`, `37:223`–`37:225`, `37:239`–`37:241`, `39:459`, `39:461`–`39:463`, `I40:477;30:35`, `I40:477;30:36`, `I40:489;28:4`, `40:489`, `39:458`, `37:221`, `37:222`, `37:237`, `37:238`, `37:284`, `37:282` | After the bridge was restored, all partial writes were read back. All 24 changed text nodes and affected reactions were read back; S09 EN/HI/failure and restricted S05/S09 rendered in `Planning/phase6c3-qa/`. | All 43 fixture-referenced product frame IDs and eight stubs resolve. Restricted `37:280→38:411` remains; Hindi retry `40:489→37:234`; Save D01 hardwires removed. | M01-023 **verified static correction**; M01-021 **partially corrected, still unresolved** because exact-origin Save/Back has no safe runnable reaction. |
