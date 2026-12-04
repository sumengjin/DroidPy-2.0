# DroidPy package compatibility matrix

## Target and acceptance rules

- Runtime target: Android ARM64, Python 3.14, Android 10+.
- Package catalog currently contains 74 entries.
- A package is not marked Android-verified merely because its Linux wheel imports successfully.
- Compatibility checks are separated into: PyPI resolver/import smoke, Termux/TUR package availability, and physical Android runtime verification.
- Native packages must use a compatible prebuilt Termux/TUR package or wheel. The Android baseline must not silently fall back to compiling Rust/C/C++ projects from source.

## Current automated coverage

**65 / 74 catalog entries (87.8%) have a passing CPython 3.14 Linux install/import smoke test.**

The `.github/workflows/package-compat.yml` workflow installs the PyPI side using binary wheels only, with the exception of `jieba`, which is a pure-Python source distribution. It then imports the package modules and exercises representative data, HTML, selector, and encoding APIs.

The test set includes the crawler stack (requests, httpx, aiohttp, BeautifulSoup, Parsel, w3lib, Scrapy dependencies), the Frostwork 0.3.1+android seed, data libraries (pandas, matplotlib, SciPy, scikit-learn, SymPy, OpenPyXL, Polars, NetworkX), and common utility, media, database, and web packages.

This is **Linux/Python API coverage**, not proof that every native wheel is ABI-compatible with Android's Bionic libc.

## Not yet included in the Linux smoke set

| Catalog entry | Why separate validation is required |
|---|---|
| `ffmpeg` | Termux system binary and codec/runtime validation |
| `clang` | Termux toolchain package and executable validation |
| `cmake` | Termux build-system package validation |
| `git` | Termux executable and TLS integration validation |
| `sqlite3-cli` | Termux system executable validation |
| `jq` | Termux system executable validation |
| `tflite-runtime` | Android ARM64 native runtime / delegate validation |
| `torch` | Large Android-native machine-learning runtime |
| `torchvision` | Must match the Android Torch build and ABI |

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
