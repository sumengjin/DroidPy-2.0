# DroidPy

A native Android Python development environment built with Kotlin, Jetpack Compose, and an embedded Termux-compatible shell/PTY.

## Project identity

- **Application:** DroidPy 2.0
- **Repository:** `sumengjin/DroidPy-2.0`
- **Default branch:** `main`
- **Current verified baseline:** Beta build **1351**, based on main commit `38b3b76726345627b482a8b0c1d297425e10fdcc`
- **Status:** active development; Beta only, no Stable release published
- **Android:** minimum API 29 (Android 10+); ARM64 (`arm64-v8a`) package
- **UI:** Kotlin + Jetpack Compose + Material 3
- **Stable application ID:** `org.droidpy.next`
- **Beta application ID:** `org.droidpy.next.beta`

Build 1351 has been confirmed tested on a physical device by the project owner. That confirmation applies to the tested Beta build; it does not mean every planned feature in this document is complete or device-verified.

## Build channels

DroidPy has two product flavors:

| Channel | Application ID | Version name | Bridge port | Status |
|---|---|---|---:|---|
| Stable | `org.droidpy.next` | `2.0.0` | `8765` | Not released |
| Beta | `org.droidpy.next.beta` | `2.0.0-Beta` | `8767` | Active testing |

GitHub Actions builds the signed Beta APK from pushes to `main`. The APK is ARM64-only. Release builds enable R8 minification and resource shrinking. Signing is configured through the repository's CI signing environment; signing secrets must never be committed.

## Current project status

### Implemented in the current mainline

- Native Android application shell and Compose-based UI foundation.
- Embedded Termux-compatible prefix, shell/PTY bridge, and package-management integration.
- Python 3.14.10 in the current Termux environment, with health probing and runtime/package routing.
- Stable and Beta product flavors with separate application IDs and loopback bridge ports.
- CPython Android migration groundwork and an isolated runtime-slot registry; the official embedded CPython provider is not yet the production execution path.
- Python package catalog and compatibility policy, documented in [Package compatibility](docs/PACKAGE_COMPATIBILITY.md).
- Separate native-code project storage and starter templates for C++20/CMake and Rust/Cargo, including path-safety checks and repository tests.
- On-demand Termux toolchain catalog entries for native development (compiler/build tools are not bundled into the APK).

### In progress / not yet complete

- Finish wiring and validating the native editor/terminal workspace and adaptive phone/tablet behavior.
- Complete official Android CPython embedding through JNI and prove parity before changing the default Python execution provider.
- Add the C++/Rust project browser, create/import flow, multi-file editor integration, build actions, and run lifecycle.
- Validate native compilation and execution on physical Android devices, including Android 11 and Android 13.
- Continue package installation, upgrade, rollback, and compatibility testing in the embedded environment.

### Explicit limitations

- C++/Rust support currently means project model/storage, templates, tests, and package-catalog groundwork. **A complete native project UI and build/run workflow are not yet implemented.**
- A Linux CPython smoke test is not proof of Android/Bionic wheel compatibility. See the compatibility matrix for per-package limitations.
- The official Android CPython distribution is a migration target, not a replacement already active in the production run path.
- Beta 1351 is the current owner-tested baseline; later source changes require a new successful build and device test before being described as verified.
- Stable is not released. Do not treat a successful Beta build as a Stable release.

## Architecture and technical notes

- [Android CPython migration plan](docs/ANDROID_CPYTHON_MIGRATION.md)
- [Python package compatibility matrix](docs/PACKAGE_COMPATIBILITY.md)
- [Native C++ / Rust project foundation](docs/architecture/NATIVE_CODE_PROJECTS.md)

The native C++/Rust project tree is intentionally separate from the Python workspace. Project paths are relative, traversal is rejected, and symbolic links are not followed. Build commands must be scoped to the selected project and should initially use one worker to limit device memory and thermal pressure.

## Development and contribution workflow

- Treat `main` as the only integration and build baseline.
- Make one focused change per commit; verify the changed GitHub file and commit SHA before proceeding.
- Start only one CI workflow at a time, and only after the relevant commit is complete. Wait for its result before starting another workflow.
- If CI fails, fix and commit the failure before starting the next run.
- Do not merge an old branch wholesale. Compare it against current `main` and selectively port only changes that are still needed and do not regress newer mainline behavior.
- Keep temporary integration branches short-lived. Preserve the current mainline and a deliberate recovery baseline; remove stale work branches after confirming their changes are merged, superseded, or safely abandoned.
- At delivery, verify the exact commit, workflow result, APK artifact, APK signature, and device test status separately.

## Legacy project

The original `sumengjin/DroidPy` repository is reference material only. DroidPy 2.0 is the active native rewrite; do not copy its old WebView UI, build scripts, or workflows into this repository without deliberate review.
