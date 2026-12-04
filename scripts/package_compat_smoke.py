#!/usr/bin/env python3
"""Linux/Python 3.14 smoke test for the PyPI side of DroidPy's package catalog.

This validates installability/import/API surfaces, not Android native ABI support.
Android native packages remain separately sourced from Termux/TUR repositories.
"""
from __future__ import annotations

import importlib
from importlib.metadata import distributions

MODULES = {
    "requests": "requests",
    "beautifulsoup4": "bs4",
    "httpx": "httpx",
    "aiohttp": "aiohttp",
    "parsel": "parsel",
    "python-lxml": "lxml",
    "w3lib": "w3lib",
    "html5lib": "html5lib",
    "cssselect2": "cssselect2",
    "elementpath": "elementpath",
    "charset-normalizer": "charset_normalizer",
    "cssselect": "cssselect",
    "selectolax": "selectolax.lexbor",
    "trafilatura": "trafilatura",
    "cloudscraper": "cloudscraper",
    "fake-useragent": "fake_useragent",
    "feedparser": "feedparser",
    "curl-cffi": "curl_cffi",
    "pandas": "pandas",
    "matplotlib": "matplotlib",
    "scipy": "scipy",
    "scikit-learn": "sklearn",
    "sympy": "sympy",
    "openpyxl": "openpyxl",
    "polars": "polars",
    "networkx": "networkx",
    "tabulate": "tabulate",
    "mpmath": "mpmath",
    "jmespath": "jmespath",
    "yt-dlp": "yt_dlp",
    "qrcode": "qrcode",
    "pypdf": "pypdf",
    "mutagen": "mutagen",
    "python-barcode": "barcode",
    "ascii-magic": "ascii_magic",
    "markdown": "markdown",
    "jinja2": "jinja2",
    "bottle": "bottle",
    "websockets": "websockets",
    "starlette": "starlette",
    "pyjwt": "jwt",
    "tqdm": "tqdm",
    "faker": "faker",
    "thefuzz": "thefuzz",
    "pyfiglet": "pyfiglet",
    "colorama": "colorama",
    "arrow": "arrow",
    "pendulum": "pendulum",
    "humanize": "humanize",
    "schedule": "schedule",
    "loguru": "loguru",
    "icecream": "icecream",
    "symspellpy": "symspellpy",
    "pinyin": "pypinyin",
    "jieba": "jieba",
    "art": "art",
    "pyyaml": "yaml",
    "python-dotenv": "dotenv",
    "psutil": "psutil",
    "msgpack": "msgpack",
    "grpcio": "grpc",
    "brotli": "brotli",
    "bcrypt": "bcrypt",
    "pycryptodomex": "Cryptodome",
    "apsw": "apsw",
}

import frostwork

assert frostwork.__version__ == "0.3.1+android", frostwork.__version__
frostwork_metadata = [
    dist.version
    for dist in distributions()
    if (dist.metadata.get("Name") or "").lower() == "frostwork"
]
print("Frostwork runtime source:", frostwork.__file__)
print("Frostwork distribution metadata:", frostwork_metadata)
for distribution, module_name in MODULES.items():
    importlib.import_module(module_name)
    print(f"OK {distribution:20} -> {module_name}")

# Functional smoke tests for representative pure-Python and native-wheel packages.
import pandas as pd
import polars as pl
import sympy
import yaml
from bs4 import BeautifulSoup
from parsel import Selector
from w3lib.html import get_base_url

assert pd.DataFrame({"x": [1, 2]}).x.sum() == 3
assert pl.DataFrame({"x": [1, 2]}).select(pl.col("x").sum()).item() == 3
assert str(sympy.factorint(12)) == "{2: 2, 3: 1}"
assert yaml.safe_load("ready: true") == {"ready": True}
assert BeautifulSoup("<h1>ready</h1>", "html.parser").h1.text == "ready"
assert Selector(text="<h1>ready</h1>").css("h1::text").get() == "ready"
assert get_base_url('<base href="/shop/">', "https://example.com/") == "https://example.com/shop/"

print(f"PASS {len(MODULES)} catalog package imports plus functional smoke tests")
