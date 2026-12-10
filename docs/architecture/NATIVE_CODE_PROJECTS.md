# Native C++ / Rust Projects

## Product boundary

C++ and Rust are standalone native-code projects, not Python files and not Python package-install modes. They must not be inserted into the legacy-compatible Python workspace snapshot. Their source trees live in a separate project area so Cargo's \`src/\` layout, CMake files, and future multi-module projects remain intact.

## Initial project templates

- **C++ console**: C++20, \`src/main.cpp\`, \`CMakeLists.txt\`, CMake + Ninja.
- **Rust console**: Rust 2021, \`src/main.rs\`, \`Cargo.toml\`, Cargo.

Project names are restricted to portable ASCII identifiers. Project file paths are relative, traversal is rejected, and symbolic links are not followed by the project repository.

## On-demand Termux toolchain

Do not bundle compilers into the APK. Install them into the app's existing Termux prefix only when requested:

| Capability | Termux packages |
|---|---|
| C / C++ compiler | \`clang\` |
| CMake project generation/build | \`cmake\`, \`ninja\` |
| Rust compiler and package manager | \`rust\` (provides \`rustc\` and \`cargo\`) |
| Native dependency discovery | \`pkg-config\` |
| Optional Makefile projects | \`make\` |

C++ and Rust compilation must use the Termux Android ARM64 toolchain and Bionic environment. A Linux/glibc executable or shared library is not an Android-compatible artifact.

## Build and execution constraints

- Stream build output into the existing native terminal; do not add a second terminal UI.
- Keep build commands scoped to the selected project directory.
- Start with one build worker to avoid exhausting phone memory and thermal limits.
- Toolchain installation and build output are on-demand and may consume substantial storage.
- A successful compile does not prove that Android will permit executing the resulting file. The Beta flavor targets API 28 while Stable targets API 35; writable-directory execution behavior must be checked on physical Android 11 and Android 13 devices before claiming run support for both channels.
- Do not claim C++/Rust execution support until compiler availability, linker behavior, executable permissions, stdin/stdout, stop handling, and long-running process behavior pass device tests.

## Delivery sequence

1. Native project model, templates, safe project-directory repository, and unit tests.
2. Package catalog entries and on-demand toolchain installation.
3. Native project browser/create flow and multi-file editor integration.
4. CMake/Cargo build actions with streamed diagnostics.
5. Run/debug lifecycle, project import/export, and Android 11/13 device verification.
