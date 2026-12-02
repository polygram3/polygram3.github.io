# Project agent instructions

## Emulator restarts

- When a Firebase or Android emulator restart is required, do not stop, signal, restart, or launch the emulator yourself. This applies to shell commands, background sessions, and UI automation.
- Prompt the user to perform the restart in an already open Terminal window. Give the exact steps for the emulator and configuration currently in use. For the Firebase Emulator Suite serving a physical phone, use the `emulators:phone` command so Auth and Functions remain available on the Mac's Wi-Fi address.
- For Firebase, tell the user to press Control-C in the Terminal running the suite and wait for the data export to finish. If the process was started outside their Terminal, identify its current PID with a read-only check and give them the `kill -INT <PID>` step, followed by waiting for port 9099 to close. Then give the active checkout's `Code/cloud-functions` path and `npm run emulators:phone` (or `npm run emulators:android` when the Android Virtual Device configuration is intended). Never reuse a PID from an earlier chat.
- Ask the user to confirm that **they** restarted the emulator and saw the ready message. Wait for an affirmative reply before any dependent work. A port check or elapsed time does not replace their confirmation. After they confirm, use read-only checks to verify the expected listeners and continue.
