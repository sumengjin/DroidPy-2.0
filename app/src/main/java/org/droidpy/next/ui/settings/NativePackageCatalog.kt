package org.droidpy.next.ui.settings

internal val nativePackageCategories = listOf("all", "crawler", "data", "media", "web", "automation", "dev", "system")

data class NativeCatalogPackage(
    val id: String,
    val name: String,
    val category: String,
    val tier: String,
    val description: String,
    val runtimeHint: String,
    val aliases: List<String>,
    val mode: String,
    val target: String,
    val testCommand: String = ""
)


internal val nativePackageCatalog = listOf(
    NativeCatalogPackage("requests", "requests", "crawler", "popular", "最經典的 HTTP 網路請求與 Session Cookie 爬蟲核心", "純 Python / Termux & 沙盒皆可用", listOf("http", "req", "crawler", "session"), "pip", "requests", "python -c 'import requests; print(requests.__version__)'"),
    NativeCatalogPackage("beautifulsoup4", "beautifulsoup4", "crawler", "popular", "網頁 HTML / XML 結構解析與 CSS 選擇器擷取", "純 Python / Termux & 沙盒皆可用", listOf("bs4", "beautifulsoup", "soup", "html"), "pip", "beautifulsoup4", "python -c 'import bs4; print(bs4.__version__)'"),
    NativeCatalogPackage("httpx", "httpx", "crawler", "popular", "支援 HTTP/2 與 asyncio 非同步的高效能爬蟲客戶端", "純 Python / Termux & 沙盒皆可用", listOf("async http", "http2", "h2"), "pip", "httpx", "python -c 'import httpx; print(httpx.__version__)'"),
    NativeCatalogPackage("python-lxml", "python-lxml", "crawler", "popular", "超高速 C 語言 XPath / HTML 解析引擎（Termux 預編譯；Frostwork 可選用 lxml 模式）", "Termux pkg 預編譯 / Frostwork parser=\"lxml\" 可選後端", listOf("lxml", "xpath", "xml"), "pkg", "python-lxml", "python -c 'from lxml import etree; print(etree.LXML_VERSION)'"),
    NativeCatalogPackage("aiohttp", "aiohttp", "crawler", "popular", "非同步 HTTP Client / Server 框架，適合高併發爬蟲", "沙盒 WASM / Termux pip", listOf("async", "websocket"), "pip", "aiohttp", "python -c 'import aiohttp; print(aiohttp.__version__)'"),
    NativeCatalogPackage("w3lib", "w3lib", "crawler", "popular", "Scrapy 生態系的 URL、HTTP、編碼與 HTML 輔助工具", "DroidPy 內建 Frostwork 0.3.1+android 純 Python 相容層，支援 w3lib 2.6+，不需 Rust 編譯", listOf("scrapy", "url", "encoding", "html"), "pip", "w3lib", "python -c 'import w3lib; print(w3lib.__version__)'"),
    NativeCatalogPackage("pandas", "pandas", "data", "popular", "強大的 CSV / Excel 表格清洗、分組與時間序列分析", "沙盒 WASM 預編譯 / Termux TUR 預編譯 python-pandas（自動啟用 tur-repo），避免在手機上編譯 NumPy／pandas", listOf("pd", "dataframe", "csv", "excel"), "pkg", "python-pandas", "python -c 'import pandas; print(pandas.__version__)'"),
    NativeCatalogPackage("matplotlib", "matplotlib", "data", "popular", "折線圖、長條圖與感測器波形圖繪製工具", "沙盒 WASM 直接於終端內嵌顯示圖表 / Termux 使用預編譯 matplotlib，避免手機編譯 contourpy 等原生依賴", listOf("plt", "plot", "chart", "pyplot"), "pkg", "matplotlib", "python -c 'import matplotlib; print(matplotlib.__version__)'"),
    NativeCatalogPackage("scipy", "scipy", "data", "popular", "進階科學計算、最佳化、傅立葉轉換與統計檢定", "Termux TUR 預編譯原生套件 python-scipy（自動啟用 tur-repo），避免在手機上從原始碼編譯 NumPy／SciPy", listOf("stats", "fft", "optimize"), "pkg", "python-scipy", "python -c 'import scipy; print(scipy.__version__)'"),
    NativeCatalogPackage("sympy", "sympy", "data", "popular", "符號微積分、方程式求解與數學推導引擎", "純 Python / Termux & 沙盒皆可用", listOf("math", "calculus", "algebra"), "pip", "sympy", "python -c 'import sympy; print(sympy.__version__)'"),
    NativeCatalogPackage("openpyxl", "openpyxl", "data", "popular", "純 Python 讀寫 .xlsx Excel 試算表與樣式", "純 Python / Termux & 沙盒皆可用", listOf("xlsx", "excel", "spreadsheet"), "pip", "openpyxl", "python -c 'import openpyxl; print(openpyxl.__version__)'"),
    NativeCatalogPackage("yt-dlp", "yt-dlp", "media", "popular", "跨平台影音串流解析與下載神器（建議搭 ffmpeg）", "Termux 官方預編譯 python-yt-dlp，免去手機端 pip 安裝", listOf("youtube", "yt", "video", "dl"), "pkg", "python-yt-dlp", "yt-dlp --version"),
    NativeCatalogPackage("ffmpeg", "ffmpeg", "media", "popular", "原生 C/C++ 音訊與視訊轉碼剪輯命令列工具", "Termux 系統級 pkg 二進位工具", listOf("mp4", "mp3", "video", "audio", "transcode"), "pkg", "ffmpeg"),
    NativeCatalogPackage("qrcode", "qrcode", "media", "popular", "快速產生純文字或圖片版 QR Code 二維條碼", "純 Python / Termux & 沙盒皆可用", listOf("qr", "barcode", "scan"), "pip", "qrcode", "python -c 'import qrcode; print(qrcode.__version__ if hasattr(qrcode, \"__version__\") else \"qrcode ready\")'"),
    NativeCatalogPackage("pypdf", "pypdf", "media", "popular", "純 Python 合併、拆分、加密與擷取 PDF 文字", "純 Python / Termux & 沙盒皆可用", listOf("pdf", "pypdf2", "merge"), "pip", "pypdf", "python -c 'import pypdf; print(pypdf.__version__)'"),
    NativeCatalogPackage("jinja2", "jinja2", "web", "popular", "現代化 HTML / 設定檔 / 程式碼模板引擎", "純 Python / Termux & 沙盒皆可用", listOf("template", "html"), "pip", "jinja2", "python -c 'import jinja2; print(jinja2.__version__)'"),
    NativeCatalogPackage("pyyaml", "pyyaml", "system", "popular", "讀寫 YAML 設定檔與 CI/CD Workflow 描述檔", "沙盒 WASM / Termux 皆可用", listOf("yaml", "yml", "config"), "pip", "pyyaml", "python -c 'import yaml; print(yaml.__version__)'"),
    NativeCatalogPackage("python-dotenv", "python-dotenv", "system", "popular", "自動從 .env 檔案載入專案環境變數", "純 Python / Termux & 沙盒皆可用", listOf("env", "dotenv", "secret"), "pip", "python-dotenv", "python -c 'import dotenv; print(\"dotenv ready\")'"),
    NativeCatalogPackage("clang", "clang", "system", "popular", "Android 原生 C / C++ 編譯器（編譯原生擴充必備）", "Termux pkg 原生套件", listOf("gcc", "c++", "compiler", "cc"), "pkg", "clang", "clang --version"),
    NativeCatalogPackage("cmake", "cmake", "system", "popular", "跨平台 C/C++ 專案與高階科學庫建置系統", "Termux pkg 原生套件", listOf("make", "build", "ninja"), "pkg", "cmake", "cmake --version"),
    NativeCatalogPackage("git", "git", "system", "popular", "在手機工作區複製 GitHub 倉庫與管理程式碼版本", "Termux pkg 原生套件", listOf("github", "clone", "vcs"), "pkg", "git"),
    NativeCatalogPackage("psutil", "psutil", "system", "popular", "讀取 CPU、記憶體、磁碟、網路與程序狀態", "系統監控與資源統計", listOf("process", "cpu", "memory", "monitor"), "pkg", "python-psutil", "python -c 'import psutil; print(psutil.__version__)'"),
    NativeCatalogPackage("urllib3", "urllib3", "crawler", "popular", "成熟穩定的 HTTP 連線池、重試與 TLS 請求工具", "純 Python；適合測試連線池與重試", listOf("http", "connection pool", "retry"), "pip", "urllib3", "python -c 'import urllib3; print(urllib3.__version__); print(urllib3.PoolManager().request(\"GET\", \"https://example.com\").status)'"),
    NativeCatalogPackage("fake-useragent", "fake-useragent", "crawler", "popular", "產生常見瀏覽器 User-Agent，方便測試爬蟲請求標頭", "純 Python；不保證每個網站接受所有 UA", listOf("user agent", "ua", "browser"), "pip", "fake-useragent", "python -c 'from fake_useragent import UserAgent; print(UserAgent().random)'"),
    NativeCatalogPackage("tenacity", "tenacity", "crawler", "popular", "為網路請求加入重試、退避與錯誤恢復策略", "純 Python；適合測試失敗重試", listOf("retry", "backoff"), "pip", "tenacity", "python -c 'from tenacity import retry, stop_after_attempt; print(\"tenacity ready\")'"),
    NativeCatalogPackage("feedparser", "feedparser", "crawler", "popular", "解析 RSS／Atom 新聞訂閱來源", "純 Python；可測試 RSS XML 解析", listOf("rss", "atom", "feed"), "pip", "feedparser", "python -c 'import feedparser; print(feedparser.parse(\"\").bozo)'"),
    NativeCatalogPackage("parsel", "parsel", "crawler", "advanced", "提供 XPath 與 CSS 選擇器的網頁資料擷取介面", "依賴 lxml；建議先安裝 python-lxml", listOf("xpath", "css selector", "scrapy"), "pip", "parsel", "python -c 'from parsel import Selector; print(Selector(text=\"<h1>OK</h1>\").css(\"h1::text\").get())'"),
    NativeCatalogPackage("python-numpy", "numpy", "data", "popular", "多維陣列、矩陣運算與科學計算基礎", "Termux 預編譯原生套件；避免手機端從原始碼編譯", listOf("np", "array", "matrix"), "pkg", "python-numpy", "python -c 'import numpy as np; print(np.__version__); print(np.array([1,2,3]).mean())'"),
    NativeCatalogPackage("python-dateutil", "python-dateutil", "data", "popular", "彈性日期解析、時區與日期偏移計算", "Termux APT 預編譯套件", listOf("date", "datetime", "timezone"), "pkg", "python-dateutil", "python -c 'from dateutil.parser import parse; print(parse(\"2026-12-06T18:30:00Z\"))'"),
    NativeCatalogPackage("tabulate", "tabulate", "data", "popular", "將資料整理成漂亮的純文字表格，適合終端機報表", "純 Python；適合直接在終端機查看結果", listOf("table", "report", "pretty table"), "pip", "tabulate", "python -c 'from tabulate import tabulate; print(tabulate([[1,2],[3,4]], headers=[\"A\",\"B\"]))'"),
    NativeCatalogPackage("tqdm", "tqdm", "data", "popular", "為長時間工作顯示終端機進度條", "純 Python；可直接觀察終端機進度", listOf("progress", "progress bar"), "pip", "tqdm", "python -c 'from tqdm import trange; [None for _ in trange(3, desc=\"DroidPy test\")]; print(\"done\")'"),
    NativeCatalogPackage("rich", "rich", "data", "popular", "彩色終端輸出、表格、進度條與語法高亮", "純 Python；特別適合測試終端顯示", listOf("console", "terminal", "color", "table"), "pip", "rich", "python -c 'from rich import print; from rich.table import Table; t=Table(); t.add_column(\"套件\"); t.add_row(\"Rich\"); print(t)'"),
    NativeCatalogPackage("python-pillow", "pillow", "media", "popular", "圖片讀取、縮放、裁切、格式轉換與繪圖", "Termux 預編譯 python-pillow，避免本機編譯影像函式庫", listOf("pil", "image", "png", "jpeg"), "pkg", "python-pillow", "python -c 'from PIL import Image; im=Image.new(\"RGB\",(32,32),(255,0,0)); print(im.size, im.getpixel((0,0)))'"),
    NativeCatalogPackage("mutagen", "mutagen", "media", "advanced", "讀取與編輯 MP3、FLAC、MP4 等音訊中繼資料", "純 Python；可先用測試音訊檔驗證", listOf("mp3", "flac", "metadata", "audio tags"), "pip", "mutagen", "python -c 'import mutagen; print(mutagen.version_string)'"),
    NativeCatalogPackage("pydub", "pydub", "media", "advanced", "簡化音訊剪輯、片段拼接與格式轉換", "純 Python 包裝層；實際轉碼需要 ffmpeg", listOf("audio", "wav", "mp3", "sound"), "pip", "pydub", "python -c 'from pydub import AudioSegment; print(\"pydub ready\", AudioSegment.silent(duration=250).duration_seconds)'"),
    NativeCatalogPackage("flask", "flask", "web", "popular", "輕量 Python Web Server，適合建立本機 API 與測試頁面", "純 Python；可在 DroidPy 內啟動 localhost 服務", listOf("web server", "api", "micro framework"), "pip", "flask", "python -c 'import flask; print(flask.__version__ if hasattr(flask,\"__version__\") else \"Flask ready\")'"),
    NativeCatalogPackage("fastapi", "fastapi", "web", "popular", "型別提示式 API 框架，適合建立 JSON API", "純 Python；啟動服務另需 ASGI server", listOf("api", "rest", "web framework"), "pip", "fastapi", "python -c 'import fastapi; print(fastapi.__version__)'"),
    NativeCatalogPackage("uvicorn", "uvicorn", "web", "advanced", "ASGI 開發伺服器，搭配 FastAPI／Starlette 使用", "純 Python；可搭配本機 API 測試", listOf("asgi", "server", "fastapi"), "pip", "uvicorn", "python -c 'import uvicorn; print(uvicorn.__version__)'"),
    NativeCatalogPackage("websockets", "websockets", "web", "advanced", "WebSocket 雙向通訊，適合即時資料與推送測試", "純 Python；可在 localhost 測試雙向訊息", listOf("websocket", "ws", "realtime"), "pip", "websockets", "python -c 'import websockets; print(websockets.__version__)'"),
    NativeCatalogPackage("pydantic", "pydantic", "web", "popular", "資料模型、型別驗證與 JSON 結構檢查", "依賴平台相容 wheel；安裝前由 pip 檢查 ABI", listOf("validation", "schema", "json model"), "pip", "pydantic", "python -c 'from pydantic import BaseModel; class_code=type(\"M\",(BaseModel,),{\"x\":(int,...)}); print(class_code(x=3).model_dump())'"),
    NativeCatalogPackage("pytest", "pytest", "dev", "popular", "Python 自動化測試框架，執行 .py 測試案例", "純 Python；可測試 DroidPy 專案程式", listOf("test", "testing", "unit test"), "pip", "pytest", "python -c 'import pytest; print(pytest.__version__)'"),
    NativeCatalogPackage("ruff", "ruff", "dev", "popular", "快速 Python 程式碼檢查與格式規則診斷", "依平台 wheel 可用性安裝；不需在手機編譯大型套件", listOf("lint", "formatter", "flake8"), "pip", "ruff", "python -m ruff --version"),
    NativeCatalogPackage("black", "black", "dev", "advanced", "Python 自動排版工具，統一程式碼格式", "純 Python／平台 wheel；適合測試格式化", listOf("format", "formatter"), "pip", "black", "python -m black --version"),
    NativeCatalogPackage("ipython", "ipython", "dev", "popular", "互動式 Python Shell，提供補全與更好的互動體驗", "純 Python；可測試互動式命令列", listOf("interactive", "shell", "repl"), "pip", "ipython", "python -c 'import IPython; print(IPython.__version__)'"),
    NativeCatalogPackage("typer", "typer", "dev", "advanced", "用 Python 型別提示快速建立命令列工具", "純 Python；適合建立 CLI 小工具", listOf("cli", "command line"), "pip", "typer", "python -c 'import typer; print(typer.__version__)'"),
    NativeCatalogPackage("loguru", "loguru", "dev", "popular", "簡化日誌輸出、輪替與錯誤追蹤", "純 Python；可直接測試終端日誌", listOf("logging", "logger", "log"), "pip", "loguru", "python -c 'from loguru import logger; logger.info(\"DroidPy log test\")'"),
    NativeCatalogPackage("schedule", "schedule", "automation", "popular", "以簡單語法安排週期性 Python 任務", "純 Python；適合測試排程工作", listOf("scheduler", "cron", "timer", "job"), "pip", "schedule", "python -c 'import schedule; print(schedule.every(5).seconds)'"),
    NativeCatalogPackage("apscheduler", "apscheduler", "automation", "advanced", "功能完整的定時任務排程器，支援多種觸發方式", "純 Python；適合自動化腳本", listOf("scheduler", "cron", "job"), "pip", "apscheduler", "python -c 'import apscheduler; print(apscheduler.__version__)'"),
    NativeCatalogPackage("watchdog", "watchdog", "automation", "advanced", "監控資料夾檔案建立、修改與刪除事件", "平台原生監控支援依環境而異；可測試目錄事件", listOf("file watcher", "filesystem", "monitor"), "pip", "watchdog", "python -c 'import watchdog; print(watchdog.__version__ if hasattr(watchdog,\"__version__\") else \"watchdog ready\")'"),
    NativeCatalogPackage("jq", "jq", "system", "popular", "命令列 JSON 查詢與轉換工具", "Termux 系統級二進位工具", listOf("json", "query", "filter"), "pkg", "jq", "jq --version"),
    NativeCatalogPackage("ripgrep", "ripgrep", "system", "popular", "高速搜尋程式碼與文字檔內容", "Termux 系統級二進位工具", listOf("rg", "grep", "search text"), "pkg", "ripgrep", "rg --version"),
    NativeCatalogPackage("tree", "tree", "system", "popular", "以樹狀結構列出資料夾與檔案", "Termux 系統級二進位工具", listOf("directory", "folder", "files"), "pkg", "tree", "tree --version"),
    NativeCatalogPackage("sqlite", "sqlite", "system", "popular", "輕量關聯式資料庫命令列工具", "Termux 系統級二進位工具；Python sqlite3 亦可搭配使用", listOf("database", "sql", "db"), "pkg", "sqlite", "sqlite3 :memory: 'select sqlite_version();'"),
    NativeCatalogPackage("tmux", "tmux", "system", "advanced", "終端機工作階段管理與多窗格工具", "Termux 系統級終端工具", listOf("terminal multiplexer", "session", "pane"), "pkg", "tmux", "tmux -V"),
    NativeCatalogPackage("openssh", "openssh", "system", "advanced", "SSH 用戶端與安全遠端連線工具", "Termux 系統級工具；僅提供客戶端／伺服器命令", listOf("ssh", "scp", "sftp"), "pkg", "openssh", "ssh -V"),
    NativeCatalogPackage("wget", "wget", "system", "popular", "命令列 HTTP／HTTPS 檔案下載工具", "Termux 系統級二進位工具", listOf("download", "http", "https"), "pkg", "wget", "wget --version"),
    NativeCatalogPackage("unzip", "unzip", "system", "popular", "解壓縮 ZIP 檔案與檢視壓縮包內容", "Termux 系統級二進位工具", listOf("zip", "archive", "extract"), "pkg", "unzip", "unzip -v"),
)

private fun normalizePackageSearchText(value: String): String =
    value.lowercase().replace('_', '-').trim()

private fun packageSearchDistance(left: String, right: String, maxDistance: Int): Int {
    if (kotlin.math.abs(left.length - right.length) > maxDistance) return maxDistance + 1
    if (left == right) return 0
    var previous = IntArray(right.length + 1) { it }
    var current = IntArray(right.length + 1)
    for (i in left.indices) {
        current[0] = i + 1
        var rowMinimum = current[0]
        for (j in right.indices) {
            val cost = if (left[i] == right[j]) 0 else 1
            current[j + 1] = minOf(
                current[j] + 1,
                previous[j + 1] + 1,
                previous[j] + cost
            )
            rowMinimum = minOf(rowMinimum, current[j + 1])
        }
        if (rowMinimum > maxDistance) return maxDistance + 1
        val swap = previous
        previous = current
        current = swap
    }
    return previous[right.length]
}

private fun fuzzyPackageTokenScore(queryToken: String, candidate: String): Int {
    val token = normalizePackageSearchText(queryToken)
    val value = normalizePackageSearchText(candidate)
    if (token.length < 3 || value.length < 3) return 0
    val candidates = value.split(Regex("[^a-z0-9.+-]+")).filter { it.isNotBlank() }
    val maxDistance = if (token.length <= 5) 1 else 2
    val bestDistance = candidates
        .filter { kotlin.math.abs(it.length - token.length) <= maxDistance }
        .minOfOrNull { packageSearchDistance(token, it, maxDistance) }
        ?: return 0
    return when (bestDistance) {
        1 -> 360
        2 -> if (token.length >= 6) 300 else 0
        else -> 0
    }
}

internal fun searchNativePackageCatalog(query: String, category: String, limit: Int = 60): List<NativeCatalogPackage> {
    val q = normalizePackageSearchText(query)
    val queryTokens = q.split(Regex("\\s+")).filter { it.isNotBlank() }
    return nativePackageCatalog.asSequence()
        .filter { category == "all" || it.category == category }
        .map { item ->
            val name = normalizePackageSearchText(item.name)
            val aliases = item.aliases.map(::normalizePackageSearchText)
            val searchableText = normalizePackageSearchText(item.description + " " + item.runtimeHint)
            val score = when {
                q.isBlank() -> if (item.tier == "popular") 20 else 10
                name == q -> 1200
                aliases.any { it == q } -> 1120
                name.startsWith(q) -> 1000
                aliases.any { it.startsWith(q) } -> 920
                name.contains(q) -> 850
                aliases.any { it.contains(q) } -> 800
                searchableText.contains(q) -> 620
                else -> {
                    val tokenScores = queryTokens.map { token ->
                        val direct = when {
                            name == token -> 900
                            name.startsWith(token) -> 760
                            name.contains(token) -> 680
                            aliases.any { it == token } -> 840
                            aliases.any { it.startsWith(token) } -> 720
                            aliases.any { it.contains(token) } -> 640
                            searchableText.split(Regex("[^a-z0-9.+-]+")).any { it == token } -> 500
                            else -> 0
                        }
                        if (direct > 0) direct else {
                            (listOf(name) + aliases).maxOfOrNull { fuzzyPackageTokenScore(token, it) } ?: 0
                        }
                    }
                    if (tokenScores.isNotEmpty() && tokenScores.all { it > 0 }) {
                        tokenScores.sum() / tokenScores.size
                    } else 0
                }
            }
            item to score
        }
        .filter { it.second > 0 }
        .sortedWith(compareByDescending<Pair<NativeCatalogPackage, Int>> { it.second }.thenBy { it.first.name })
        .take(limit)
        .map { it.first }
        .toList()
}
