package org.droidpy.next.ui.settings

internal val nativePackageCategories = listOf("all", "crawler", "data", "media", "web", "system")

data class NativeCatalogPackage(
    val id: String,
    val name: String,
    val category: String,
    val tier: String,
    val description: String,
    val runtimeHint: String,
    val aliases: List<String>,
    val mode: String,
    val target: String
)


internal val nativePackageCatalog = listOf(
    NativeCatalogPackage("requests", "requests", "crawler", "popular", "最經典的 HTTP 網路請求與 Session Cookie 爬蟲核心", "純 Python / Termux & 沙盒皆可用", listOf("http", "req", "crawler", "session"), "pip", "requests"),
    NativeCatalogPackage("beautifulsoup4", "beautifulsoup4", "crawler", "popular", "網頁 HTML / XML 結構解析與 CSS 選擇器擷取", "純 Python / Termux & 沙盒皆可用", listOf("bs4", "beautifulsoup", "soup", "html"), "pip", "beautifulsoup4"),
    NativeCatalogPackage("httpx", "httpx", "crawler", "popular", "支援 HTTP/2 與 asyncio 非同步的高效能爬蟲客戶端", "純 Python / Termux & 沙盒皆可用", listOf("async http", "http2", "h2"), "pip", "httpx"),
    NativeCatalogPackage("python-lxml", "python-lxml", "crawler", "popular", "超高速 C 語言 XPath / HTML 解析引擎（Termux 預編譯；Frostwork 可選用 lxml 模式）", "Termux pkg 預編譯 / Frostwork parser=\"lxml\" 可選後端", listOf("lxml", "xpath", "xml"), "pkg", "python-lxml"),
    NativeCatalogPackage("aiohttp", "aiohttp", "crawler", "popular", "非同步 HTTP Client / Server 框架，適合高併發爬蟲", "沙盒 WASM / Termux pip", listOf("async", "websocket"), "pip", "aiohttp"),
    NativeCatalogPackage("w3lib", "w3lib", "crawler", "popular", "Scrapy 生態系的 URL、HTTP、編碼與 HTML 輔助工具", "DroidPy 內建 Frostwork 0.3.1+android 純 Python 相容層，支援 w3lib 2.6+，不需 Rust 編譯", listOf("scrapy", "url", "encoding", "html"), "pip", "w3lib"),
    NativeCatalogPackage("pandas", "pandas", "data", "popular", "強大的 CSV / Excel 表格清洗、分組與時間序列分析", "沙盒 WASM 預編譯 / Termux TUR 預編譯 python-pandas（自動啟用 tur-repo），避免在手機上編譯 NumPy／pandas", listOf("pd", "dataframe", "csv", "excel"), "pkg", "python-pandas"),
    NativeCatalogPackage("matplotlib", "matplotlib", "data", "popular", "折線圖、長條圖與感測器波形圖繪製工具", "沙盒 WASM 直接於終端內嵌顯示圖表 / Termux 使用預編譯 matplotlib，避免手機編譯 contourpy 等原生依賴", listOf("plt", "plot", "chart", "pyplot"), "pkg", "matplotlib"),
    NativeCatalogPackage("scipy", "scipy", "data", "popular", "進階科學計算、最佳化、傅立葉轉換與統計檢定", "Termux TUR 預編譯原生套件 python-scipy（自動啟用 tur-repo），避免在手機上從原始碼編譯 NumPy／SciPy", listOf("stats", "fft", "optimize"), "pkg", "python-scipy"),
    NativeCatalogPackage("sympy", "sympy", "data", "popular", "符號微積分、方程式求解與數學推導引擎", "純 Python / Termux & 沙盒皆可用", listOf("math", "calculus", "algebra"), "pip", "sympy"),
    NativeCatalogPackage("openpyxl", "openpyxl", "data", "popular", "純 Python 讀寫 .xlsx Excel 試算表與樣式", "純 Python / Termux & 沙盒皆可用", listOf("xlsx", "excel", "spreadsheet"), "pip", "openpyxl"),
    NativeCatalogPackage("yt-dlp", "yt-dlp", "media", "popular", "跨平台影音串流解析與下載神器（建議搭 ffmpeg）", "Termux 官方預編譯 python-yt-dlp，免去手機端 pip 安裝", listOf("youtube", "yt", "video", "dl"), "pkg", "python-yt-dlp"),
    NativeCatalogPackage("ffmpeg", "ffmpeg", "media", "popular", "原生 C/C++ 音訊與視訊轉碼剪輯命令列工具", "Termux 系統級 pkg 二進位工具", listOf("mp4", "mp3", "video", "audio", "transcode"), "pkg", "ffmpeg"),
    NativeCatalogPackage("qrcode", "qrcode", "media", "popular", "快速產生純文字或圖片版 QR Code 二維條碼", "純 Python / Termux & 沙盒皆可用", listOf("qr", "barcode", "scan"), "pip", "qrcode"),
    NativeCatalogPackage("pypdf", "pypdf", "media", "popular", "純 Python 合併、拆分、加密與擷取 PDF 文字", "純 Python / Termux & 沙盒皆可用", listOf("pdf", "pypdf2", "merge"), "pip", "pypdf"),
    NativeCatalogPackage("jinja2", "jinja2", "web", "popular", "現代化 HTML / 設定檔 / 程式碼模板引擎", "純 Python / Termux & 沙盒皆可用", listOf("template", "html"), "pip", "jinja2"),
    NativeCatalogPackage("pyyaml", "pyyaml", "system", "popular", "讀寫 YAML 設定檔與 CI/CD Workflow 描述檔", "沙盒 WASM / Termux 皆可用", listOf("yaml", "yml", "config"), "pip", "pyyaml"),
    NativeCatalogPackage("python-dotenv", "python-dotenv", "system", "popular", "自動從 .env 檔案載入專案環境變數", "純 Python / Termux & 沙盒皆可用", listOf("env", "dotenv", "secret"), "pip", "python-dotenv"),
    NativeCatalogPackage("clang", "clang", "system", "popular", "Android 原生 C / C++ 編譯器（編譯原生擴充必備）", "Termux pkg 原生套件", listOf("gcc", "c++", "compiler", "cc"), "pkg", "clang"),
    NativeCatalogPackage("cmake", "cmake", "system", "popular", "跨平台 C/C++ 專案建置系統，可搭配 Ninja 管理多檔案專案", "Termux pkg 原生套件", listOf("build", "c++", "cpp"), "pkg", "cmake"),
    NativeCatalogPackage("rust", "rust", "system", "popular", "Rust 編譯器與 Cargo 套件管理器，用於建立原生 ARM64 專案", "Termux 官方 ARM64 套件；首次 Cargo 建置可能下載相依套件並耗用較多儲存空間", listOf("rustc", "cargo", "crates"), "pkg", "rust"),
    NativeCatalogPackage("ninja", "ninja", "system", "popular", "快速且輕量的原生建置工具，搭配 CMake 建置 C/C++ 專案", "Termux pkg 原生套件", listOf("build system", "cmake"), "pkg", "ninja"),
    NativeCatalogPackage("make", "make", "system", "popular", "GNU Make 建置工具，支援傳統 Makefile 專案", "Termux pkg 原生套件", listOf("gmake", "makefile"), "pkg", "make"),
    NativeCatalogPackage("pkg-config", "pkg-config", "system", "popular", "查詢 C/C++ 原生函式庫的標頭與連結參數", "Termux pkg 原生套件", listOf("pkgconfig", "native dependencies"), "pkg", "pkg-config"),
    NativeCatalogPackage("lld", "lld", "system", "popular", "LLVM Linker，提供 C/C++ 與 Rust 原生程式連結工具", "Termux pkg 原生套件", listOf("linker", "ld.lld", "llvm"), "pkg", "lld"),
    NativeCatalogPackage("git", "git", "system", "popular", "在手機工作區複製 GitHub 倉庫與管理程式碼版本", "Termux pkg 原生套件", listOf("github", "clone", "vcs"), "pkg", "git"),
    NativeCatalogPackage("psutil", "psutil", "system", "popular", "讀取 CPU、記憶體、磁碟、網路與程序狀態", "系統監控與資源統計", listOf("process", "cpu", "memory", "monitor"), "pkg", "python-psutil"),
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
