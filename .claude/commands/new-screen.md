---
description: Build or change a screen on both platforms, following the project rules
argument-hint: <screen and requirement IDs, e.g. "emergency card SAF-03">
---
Implement "$ARGUMENTS" following CLAUDE.md and "Add a screen" in docs/runbook.md.

1. Read the requirement IDs in docs/SRS.md and the design in docs/design/screens/ and docs/design-system.md. If no approved design exists, stop and propose one for Ghiath to approve; do not invent visuals.
2. Put logic in shared/domain with commonTest tests. Put iOS screen text in shared/sdk Presenters with a JVM test.
3. Android: screen + ViewModel, registered in ui/AppViewModels.kt and ui/BadiyaRoot.kt. iOS: SwiftUI view + Route case, with data through BadiyaSdk.watchX (no Kotlin enums, Flows or suspend functions in Swift).
4. Every string goes in tools/strings.py (Arabic and English); then run `python3 tools/strings.py`.
5. Add the screen to androidApp/src/test/.../ScreenshotTest.kt. Run the shared tests and `:androidApp:assembleDebug`, push, then check the `screenshots` branch and the CI iOS job.
6. Update docs/status.md (and docs/SRS.md if the requirement changed).
