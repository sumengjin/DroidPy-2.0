# DroidPy 2.0 Native Restoration Plan

## Baseline

- Legacy feature baseline: DroidPy v1.2.42.
- New application: Kotlin, Jetpack Compose, Material 3.
- Application ID: `org.droidpy.next`.
- Minimum Android version: Android 10 (API 29).
- Beta version: `2.0.0-Beta` (versionCode `20001`).
- Main workspace must remain native Compose. The browser may use a separate WebView; the old React/WebView main UI is not to be restored.

## Ported foundation

- Workspace snapshot data contract and validation.
- Atomic workspace snapshot persistence and snapshot reader/writer.
- Editor draft journal, save contract, and crash-recovery decision logic.
- Script backup repository and legacy workspace snapshot reader.
- Workspace navigation state/reducer.
- Gesture ownership coordinator.
- Shared native theme palette, typography, dimensions, and surface-color helpers.

These modules have been copied from the v1.2.42 native Android source and package-renamed for `org.droidpy.next`. They are foundation code; they are not yet all connected to the visible workspace.

## Remaining restoration sequence

1. Integrate the persistence/recovery layer into the native editor and project-file repository.
2. Restore the editor and interactive terminal surfaces, including adaptive phone/tablet layout and split-pane behavior.
3. Restore project files, examples, settings, logs, and editor tools.
4. Restore the separate browser WebView and crawler hand-off/session behavior.
5. Integrate the ARM64 Python/Termux runtime, PTY/stdin, package management, and long-task lifecycle.
6. Add migration, unit, and device tests; verify Android 10+ phone and Android 13 tablet behavior.

## Current known limitation

The visible Run action is still a placeholder. No release note or status should describe Python execution as restored until the runtime is integrated and exercised on-device.
