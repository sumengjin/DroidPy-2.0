# DroidPy

A native Android Python development environment.

- **App name:** DroidPy
- **Version:** 2.0.0-Beta (development preview)
- **Application ID:** `org.droidpy.next`
- **Platform:** Android 10+ (API 29+)
- **UI:** Kotlin + Jetpack Compose + Material 3

## Project direction

DroidPy 2.0 is a clean, independent native Android project. It does not inherit the old app's WebView-based UI, build scripts, branches, or workflows. Mature capabilities from the previous DroidPy may be evaluated and ported deliberately after this foundation is stable.

## Build

Open the project in Android Studio (current stable version), sync Gradle, then run the `:app` configuration.

A GitHub Actions workflow builds the debug APK on pushes and pull requests to `main`.

## Initial scope

1. Establish a consistent native design system.
2. Build an adaptive phone/tablet workspace.
3. Add editor and terminal surfaces.
4. Integrate and validate the Python runtime as a separate milestone.
