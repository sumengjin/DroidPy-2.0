# DroidPy package compatibility matrix

## Target and acceptance rules

- Runtime target: Android ARM64, Python 3.14, Android 10+.
- The automated package smoke-test set covers 74 entries; the interactive catalog can contain additional packages.
- A package is not marked Android-verified merely because its Linux wheel imports successfully.
- Compatibility checks are separated into: PyPI resolver/import smoke, Termux/TUR package availability, and physical Android runtime verification.
- Native packages must use a compatible prebuilt Termux/TUR package or wheel. The Android baseline must not silently fall back to compiling Rust/C/C++ projects from source.

## Current automated coverage

**65 / 74 catalog entries (87.8%) have a passing CPython 3.14 Linux install/import smoke test.**

The `.github/workflows/package-compat.yml` workflow installs the PyPI side using binary wheels only, with the exception of `jieba`, which is a pure-Python source distribution. It then imports the package modules and exercises representative data, HTML, selector, and encoding APIs. A second job checks the current official Termux and TUR build-recipe paths for the Android-native catalog entries.

The test set includes the crawler stack (requests, httpx, aiohttp, BeautifulSoup, Parsel, w3lib, Scrapy dependencies), the Frostwork 0.3.1+android seed, data libraries (pandas, matplotlib, SciPy, scikit-learn, SymPy, OpenPyXL, Polars, NetworkX), and common utility, media, database, and web packages.

This is **Linux/Python API coverage**, not proof that every native wheel is ABI-compatible with Android's Bionic libc.

## Not yet included in the Linux smoke set

The following entries are intentionally handled through Termux-native packages or system binaries rather than PyPI wheel tests. Their upstream build recipes exist, but the published ARM64 package and actual runtime behavior still need to be checked on an Android device.

| Catalog entry | Prebuilt source recipe | Remaining validation |
|---|---|---|
| `ffmpeg` | [Termux ffmpeg](https://github.com/termux/termux-packages/tree/master/packages/ffmpeg) | Install from Termux and exercise codecs / subprocess |
| `clang` | [Termux libllvm clang subpackage](https://github.com/termux/termux-packages/tree/master/packages/libllvm) | Verify compiler, linker, and Python native-build toolchain |
| `cmake` | [Termux cmake](https://github.com/termux/termux-packages/tree/master/packages/cmake) | Verify configure/generate and native build integration |
| `git` | [Termux git](https://github.com/termux/termux-packages/tree/master/packages/git) | Verify executable, TLS, and repository operations |
| `sqlite3-cli` | [Termux libsqlite / sqlite subpackage](https://github.com/termux/termux-packages/tree/master/packages/libsqlite) | Verify CLI binary and Python SQLite linkage |
| `jq` | [Termux jq](https://github.com/termux/termux-packages/tree/master/packages/jq) | Verify executable and JSON processing |
| `tflite-runtime` | [Termux python-tflite-runtime](https://github.com/termux/termux-packages/tree/master/packages/python-tflite-runtime) | Verify ARM64 runtime, delegates, and model inference |
| `torch` | [Termux python-torch](https://github.com/termux/termux-packages/tree/master/packages/python-torch) | Verify ARM64 runtime, tensor operations, and memory behavior |
| `torchvision` | [Termux python-torchvision](https://github.com/termux/termux-packages/tree/master/packages/python-torchvision) | Verify exact Torch ABI/version pairing and image operators |

Polars has a [TUR prebuilt package recipe](https://github.com/termux-user-repository/tur/tree/master/tur/python-polars), also checked by CI; use the repository package and its matching Android Rust runtime, never a source build on-device.

**Known blocker:** no `scikit-learn` package recipe was found in the current official Termux or TUR package trees. Its Linux wheel smoke test passes, but Android ARM64/Python 3.14 remains unsupported until a compatible prebuilt is available. Keep source compilation disabled.

## Android-specific constraints

- Frostwork 0.3.1+android is bundled in DroidPy's runtime seed. The seed includes a pip-visible local `frostwork` distribution so w3lib 2.6+ does not pull the upstream Rust package.
- Parsel/Scrapy use Termux's prebuilt `python-lxml` path on Android. Linux CI tests Scrapy 2.20.0, Parsel, w3lib 2.6.0, and the optional Frostwork lxml backend.
- Frostwork's default browser parser remains pure Python. Its optional `parser="lxml"` mode is only available when the Termux lxml package is installed.
- The Linux scikit-learn smoke test does not remove the known Android limitation: there is still no verified Termux ARM64/Python 3.14 prebuilt package in this project. Do not trigger a source build on Android.
- Polars must use the approved prebuilt Android/TUR route and the matching Android Rust runtime; do not compile it on-device.
- curl-cffi, Selectolax, grpcio, APSW, and other native extensions remain subject to Termux package availability and physical ARM64 validation.

## Next validation stage

1. Check each native package against the current Termux/TUR ARM64 repository metadata.
2. Keep source-build fallbacks disabled for packages without a compatible prebuilt.
3. Run the supported package set inside the embedded Termux runtime on Android 11 and Android 13.
4. Record separate statuses for install, import, basic API behavior, and interactive/network behavior.
5. Expand the smoke set only when a package has a reproducible Android installation route.


## Package source priority and fallback policy

- PyPI is the default source for Python packages.
- Termux/TUR is an allowlisted compatibility fallback for Android ARM64 / Python ABI gaps, not a parallel default source.
- Native-extension packages first request compatible binary wheels; they must not silently compile C, C++, or Rust source code on the device.
- Only clear wheel/platform/native-build incompatibility errors may trigger an approved prebuilt Termux/TUR fallback. Network, DNS, TLS, timeout, authentication, and ordinary index errors must remain visible and must not trigger fallback.
- System command-line tools such as ffmpeg, clang, git, and cmake remain Termux packages.
