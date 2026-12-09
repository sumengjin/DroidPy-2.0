# DroidPy

A native Android Python development environment.

- **App name:** DroidPy
- **Version:** 2.0.0-Beta (development preview)
- **Stable application ID:** `org.droidpy.next`\n- **Beta application ID:** `org.droidpy.next.beta`
- **Platform:** Android 10+ (API 29+)
- **UI:** Kotlin + Jetpack Compose + Material 3

## Project direction

DroidPy 2.0 is a clean, independent native Android project. It does not inherit the old app's WebView-based UI, build scripts, branches, or workflows. Mature capabilities from the previous DroidPy may be evaluated and ported deliberately after this foundation is stable.

## Build

Open the project in Android Studio (current stable version), sync Gradle, then run the `:app` configuration.

GitHub Actions builds the signed Beta variant on pushes to `main`. Stable and Beta are separate product flavors: Stable uses version `2.0.0`, application ID `org.droidpy.next`, and loopback bridge port `8765`; Beta uses version `2.0.0-Beta`, application ID `org.droidpy.next.beta`, and loopback bridge port `8767`. The Beta APK is named `DroidPy-arm64-2.0.0-Beta.apk`.

## Restoration status

The v1.2.42 native workspace persistence, crash-safe editor draft recovery, script backup, navigation state, gesture coordinator, and theme foundation have been ported into this clean native project. UI integration and runtime wiring remain active work; the native PTY terminal and Termux bootstrap are now being restored; the Run action still needs its run-stream wiring and first-run Python initialization.

## Product direction

1. Restore the editor/terminal workspace and adaptive phone/tablet behavior in native Compose.
2. Restore project files, settings, logs, browser, themes, and editor tools.
3. Keep the Termux shell/PTY during transition while adding the official Android CPython ARM64 embedded runtime; migrate Python execution only after full parity.

## Python runtime direction

DroidPy is moving toward the official Android CPython ARM64 distribution, with a staged migration away from Termux Python. Termux remains the shell/PTY and command-tool provider during the transition; it is not the long-term Python runtime contract. See [Android CPython migration](docs/ANDROID_CPYTHON_MIGRATION.md).

## Python package compatibility

The package compatibility matrix and its current Android-specific limitations are documented in [docs/PACKAGE_COMPATIBILITY.md](docs/PACKAGE_COMPATIBILITY.md). The automated CPython 3.14 Linux smoke suite currently covers 65 of the 74 catalog entries; this is an install/import/API signal, not a claim that all native wheels are Android-compatible.
