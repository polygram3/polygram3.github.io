# SafarSaathi design-system sources

`tokens.json` is the source for the Light and Dark palettes and shared dimensions. The single Figma variable mode contains the Light semantic values. Figma Starter does not provide automatic theme switching in this file.

`localization.en.json` and `localization.hi.json` are split from the approved M01 copy contract at `Planning/scenarios/M01/copy.en-hi.json`. Assamese remains pending. `figma-text-map.json` records exact-match translation keys for surviving high-fidelity text layers. `m01-figma-frames.json` records the current high-fidelity frame IDs and scenario names on the Designs page. Five pre-existing Hindi-only frames are preserved by ID in the `M01 • Legacy Hindi references · noncanonical` section; `referenceOnly` identifies them in the inventory. No language-only product frame was added.

## Controlled preview rule

Before a Dark or Hindi preview, record every target node ID and its original fill, stroke, or text value. Apply only the requested token or translation values to the same canonical frame through the local bridge. Capture a screenshot, restore the recorded values, and read the nodes back. A preview is complete only after restoration is verified. Neither preview changes the canonical Light and English design or adds a product screen.

The verified preview target is S03 `92:698`. Its approved Hindi substitutions are `nameTitle` on `92:702`, `nameHint` on `92:714`, and `saveName` on `I92:717;28:4`. The Dark preview temporarily changed the 12 semantic roles used by that screen: background primary; brand surface and accent; on-brand and muted on-brand text; focus border; primary and secondary text; default surface; default border; primary action; and on-action text. The combined preview restored all 12 variables and all three text nodes successfully.

The local bridge can bind color variables to existing solid fills and strokes and apply paint styles through Figma's async setters. The Light semantic variables are bound to all 33 surviving M01 frame backgrounds, the shared component masters, and the surfaces and borders of all 86 component instances in the primary M01 section. The S03 English canonical screen is bound through its nested layers and instances. Controlled Dark, Hindi, and combined Dark + Hindi previews were rendered on that same frame. Every changed Light variable and English text value was restored and read back after each preview.

The text-layer map covers exact matches to approved translation keys. Unmapped high-fidelity copy needs approved translations before a full-screen Hindi preview can be claimed.

The remaining M01 frames retain some screen-local hardcoded fills and text colors. Their backgrounds and shared instances use the semantic Light system, while S03 is the fully bound reference screen. Extend the bindings and approved copy mapping before treating all M01 states as fully theme- and locale-ready.
