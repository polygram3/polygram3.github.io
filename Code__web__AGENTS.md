# Web app agent instructions

These instructions apply to changes in `Code/web`.

## Project structure
- Use Vue 3, TypeScript, and the existing Vite setup.
- Organize code by feature when a feature has multiple related files.
- Keep shared UI components, composables, types, and integrations in clearly named locations.
- Keep components focused on rendering and user interaction. Put reusable stateful behavior in composables and Firebase access in dedicated service modules.
- Avoid large components, circular dependencies, and abstractions used only once.

## Code changes
- Follow existing naming and formatting conventions.
- Use explicit types at public boundaries. Avoid `any` unless there is a documented reason.
- Handle loading, empty, and error states for asynchronous UI.
- Do not add a dependency when the existing stack can solve the problem simply.
- Do not make unrelated changes or remove working behavior without a reason.

## Firebase
- Use the modular Firebase SDK imports.
- Initialize Firebase in one shared module; do not initialize it inside components.
- Keep Firebase queries and writes outside presentation components.
- Never commit credentials or private keys. Treat `VITE_` environment variables as public because they are exposed to the browser.
- Document any required environment variables in the README or an example environment file.

## Documentation and verification
- Update the README when setup steps, configuration, or app structure change.
- Add short comments for non-obvious decisions; avoid comments that repeat the code.
- Add meaningful tests for behavior with real failure risk. Do not add tests that only mirror implementation details.
- Run `npm run build` after code changes and report any failure that remains.
- Summarize what changed, how it was verified, and any known limitations.
