# DroidPy 2.0 — Product Foundation

## Identity

- User-facing app name: **DroidPy**
- Initial version: **2.0.0**
- New application ID: `org.droidpy.next`
- Native platform: Android 10+ (API 29+)

## Non-negotiable direction

DroidPy 2.0 is a native Android application. The primary application shell and workspace must be implemented in Kotlin and Jetpack Compose. Do not rebuild the old WebView/AI Studio shell or mix two competing navigation systems.

## Product structure

The workspace is the product's center:
- Editor: primary code authoring surface.
- Terminal: interactive execution and stdin/output surface.
- Files: project browsing and file operations.
- Browser: a dedicated crawler-support tool, not the app shell.
- Settings: one coherent native settings surface.

## Adaptive layout

- Phones: focused single-column workspace with clear navigation between editor and terminal.
- Tablets in portrait: phone-like navigation with larger available content.
- Tablets in landscape: adaptive editor/terminal split with a draggable divider.
- Respect system bars, display cutouts, IME insets, and Android back behavior.

## Visual system

- Dark appearance is the initial default.
- A restrained translucent workspace may reveal the 3D atmospheric background without reducing text or icon contrast.
- Controls should be visually quiet; avoid decorative button frames and redundant borders.
- Establish tokens for color, typography, spacing, shape, elevation, and motion before expanding screens.

## Migration policy

The previous DroidPy repository remains untouched and is a read-only reference for product behavior. Port capabilities selectively only after the new native foundation is buildable and reviewed. Do not copy the previous app shell, old workflows, or obsolete UI layers wholesale.

## Runtime milestone

The Python runtime is a separate milestone. First establish the native shell and reliable workspace/terminal contracts; then integrate the ARM64 runtime, process I/O, storage permissions, and package management behind explicit interfaces.
