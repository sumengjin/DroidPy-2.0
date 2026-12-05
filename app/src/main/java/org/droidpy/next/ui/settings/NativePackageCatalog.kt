package org.droidpy.next.ui.settings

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

internal val nativePackageCategories = listOf("all", "crawler", "data", "media", "web", "niche", "system")

internal val nativePackageCatalog = listOf(
    NativeCatalogPackage("requests", "requests", "crawler", "popular", "最經典的 HTTP 網路請求與 Session Cookie 爬蟲核心", "純 Python / Termux & 沙盒皆可用", listOf("http", "req", "crawler", "session"), "pip", "requests"),
    NativeCatalogPackage("beautifulsoup4", "beautifulsoup4", "crawler", "popular", "網頁 HTML / XML 結構解析與 CSS 選擇器擷取", "純 Python / Termux & 沙盒皆可用", listOf("bs4", "beautifulsoup", "soup", "html"), "pip", "beautifulsoup4"),
    NativeCatalogPackage("httpx", "httpx", "crawler", "popular", "支援 HTTP/2 與 asyncio 非同步的高效能爬蟲客戶端", "純 Python / Termux & 沙盒皆可用", listOf("async http", "http2", "h2"), "pip", "httpx"),
    NativeCatalogPackage("python-lxml", "python-lxml", "crawler", "popular", "超高速 C 語言 XPath / HTML 解析引擎（Termux 預編譯；Frostwork 可選用 lxml 模式）", "Termux pkg 預編譯 / Frostwork parser=\"lxml\" 可選後端", listOf("lxml", "xpath", "xml"), "pkg", "python-lxml"),
    NativeCatalogPackage("aiohttp", "aiohttp", "crawler", "popular", "非同步 HTTP Client / Server 框架，適合高併發爬蟲", "沙盒 WASM / Termux pip", listOf("async", "websocket"), "pip", "aiohttp"),
    NativeCatalogPackage("parsel", "parsel", "crawler", "niche", "Scrapy 底層的 CSS / XPath / 正則擷取器", "APK 內建 Frostwork 0.3.1+android 提供 w3lib 2.6+ 純 Python 相容層；Termux python-lxml 提供 Parsel 原生解析，無須手機端 Rust 編譯", listOf("scrapy", "cssselect", "xpath"), "pip", "parsel"),
    NativeCatalogPackage("w3lib", "w3lib", "crawler", "popular", "Scrapy 生態系的 URL、HTTP、編碼與 HTML 輔助工具", "DroidPy 內建 Frostwork 0.3.1+android 純 Python 相容層，支援 w3lib 2.6+，不需 Rust 編譯", listOf("scrapy", "url", "encoding", "html"), "pip", "w3lib"),
    NativeCatalogPackage("html5lib", "html5lib", "crawler", "niche", "以純 Python 建立符合 HTML5 規則的文件樹", "純 Python / Frostwork browser parser 依賴", listOf("html5", "parser", "browser"), "pip", "html5lib"),
    NativeCatalogPackage("cssselect2", "cssselect2", "crawler", "niche", "純 Python CSS 選擇器解析與文件節點匹配引擎", "純 Python / Frostwork browser parser 依賴", listOf("css", "selector", "query"), "pip", "cssselect2"),
    NativeCatalogPackage("elementpath", "elementpath", "crawler", "niche", "純 Python XPath 1.0 / 2.0 表達式解析與執行引擎", "純 Python / Frostwork browser parser 依賴", listOf("xpath", "xml", "query"), "pip", "elementpath"),
    NativeCatalogPackage("charset-normalizer", "charset-normalizer", "crawler", "niche", "純 Python 網頁文字編碼偵測與相容性回退", "純 Python / Frostwork encoding fallback", listOf("encoding", "charset", "utf8"), "pip", "charset-normalizer"),
    NativeCatalogPackage("cssselect", "cssselect", "crawler", "niche", "將 CSS 選擇器轉換成 lxml XPath 查詢", "純 Python / Parsel 與 Termux lxml CSS 選擇器支援", listOf("css", "lxml", "selector"), "pip", "cssselect"),
    NativeCatalogPackage("selectolax", "selectolax", "crawler", "niche", "比 BeautifulSoup 快 10 倍的極速 HTML5 解析器", "Termux 建議已安裝 clang 後安裝", listOf("modest", "lexbor", "html5"), "pip", "selectolax"),
    NativeCatalogPackage("trafilatura", "trafilatura", "crawler", "niche", "自動抽取新聞網頁正文、標題與中繼資料（排除廣告選單）", "Termux pip（先裝 python-lxml 更穩）", listOf("article", "extractor", "readability", "news"), "pip", "trafilatura"),
    NativeCatalogPackage("cloudscraper", "cloudscraper", "crawler", "niche", "繞過常見前端 JS 驗證頁的 requests 相容封裝庫", "純 Python / Termux pip", listOf("cf", "cloudflare", "bypass"), "pip", "cloudscraper"),
    NativeCatalogPackage("fake-useragent", "fake-useragent", "crawler", "niche", "動態產生真實瀏覽器 User-Agent 標頭降低反爬封鎖", "純 Python / Termux & 沙盒皆可用", listOf("ua", "useragent", "headers"), "pip", "fake-useragent"),
    NativeCatalogPackage("feedparser", "feedparser", "crawler", "niche", "解析 RSS / Atom 新聞訂閱與 Podcast Feed", "純 Python / Termux & 沙盒皆可用", listOf("rss", "atom", "podcast"), "pip", "feedparser"),
    NativeCatalogPackage("curl-cffi", "curl-cffi", "crawler", "niche", "模擬瀏覽器 TLS 指紋的進階爬蟲 HTTP 庫", "Termux pip（部分裝置需 clang / cmake）", listOf("tls", "ja3", "curl"), "pip", "curl-cffi"),
    NativeCatalogPackage("pandas", "pandas", "data", "popular", "強大的 CSV / Excel 表格清洗、分組與時間序列分析", "沙盒 WASM 預編譯 / Termux TUR 預編譯 python-pandas（自動啟用 tur-repo），避免在手機上編譯 NumPy／pandas", listOf("pd", "dataframe", "csv", "excel"), "pkg", "python-pandas"),
    NativeCatalogPackage("matplotlib", "matplotlib", "data", "popular", "折線圖、長條圖與感測器波形圖繪製工具", "沙盒 WASM 直接於終端內嵌顯示圖表 / Termux 使用預編譯 matplotlib，避免手機編譯 contourpy 等原生依賴", listOf("plt", "plot", "chart", "pyplot"), "pkg", "matplotlib"),
    NativeCatalogPackage("scipy", "scipy", "data", "popular", "進階科學計算、最佳化、傅立葉轉換與統計檢定", "Termux TUR 預編譯原生套件 python-scipy（自動啟用 tur-repo），避免在手機上從原始碼編譯 NumPy／SciPy", listOf("stats", "fft", "optimize"), "pkg", "python-scipy"),
    NativeCatalogPackage("scikit-learn", "scikit-learn", "data", "popular", "機器學習分類、迴歸、聚類與特徵工程框架", "目前沒有已驗證的官方 Termux ARM64／Python 3.14 預編譯版本；DroidPy 已停用手機端原始碼編譯，避免安裝失敗與長時間耗電", listOf("sklearn", "ml", "ai"), "pip", "scikit-learn"),
    NativeCatalogPackage("sympy", "sympy", "data", "popular", "符號微積分、方程式求解與數學推導引擎", "純 Python / Termux & 沙盒皆可用", listOf("math", "calculus", "algebra"), "pip", "sympy"),
    NativeCatalogPackage("openpyxl", "openpyxl", "data", "popular", "純 Python 讀寫 .xlsx Excel 試算表與樣式", "純 Python / Termux & 沙盒皆可用", listOf("xlsx", "excel", "spreadsheet"), "pip", "openpyxl"),
    NativeCatalogPackage("polars", "polars", "data", "niche", "Rust 編寫的超高速多執行緒 DataFrame 分析引擎", "Termux 使用 TUR 預編譯 python-polars 與 Android Rust runtime，不再呼叫 pip/maturin/rustup；首次安裝會加入 TUR 第三方套件來源", listOf("df", "rust", "parquet"), "pip", "polars"),
    NativeCatalogPackage("networkx", "networkx", "data", "niche", "圖論演算法、社群網路關係拓撲與最短路徑分析", "純 Python / Termux & 沙盒皆可用", listOf("graph", "network", "dijkstra"), "pip", "networkx"),
    NativeCatalogPackage("tabulate", "tabulate", "data", "niche", "將二維資料轉成漂亮的終端機 ASCII / Markdown 表格", "純 Python / Termux & 沙盒皆可用", listOf("table", "markdown", "pretty"), "pip", "tabulate"),
    NativeCatalogPackage("mpmath", "mpmath", "data", "niche", "任意精度浮點數學運算（可計算圓周率小數點後萬位）", "純 Python / Termux & 沙盒皆可用", listOf("pi", "precision", "decimal"), "pip", "mpmath"),
    NativeCatalogPackage("jmespath", "jmespath", "data", "niche", "以簡潔查詢語法萃取深層巢狀 JSON API 資料", "純 Python / Termux & 沙盒皆可用", listOf("json", "query", "jq"), "pip", "jmespath"),
    NativeCatalogPackage("yt-dlp", "yt-dlp", "media", "popular", "跨平台影音串流解析與下載神器（建議搭 ffmpeg）", "Termux 官方預編譯 python-yt-dlp，免去手機端 pip 安裝", listOf("youtube", "yt", "video", "dl"), "pkg", "python-yt-dlp"),
    NativeCatalogPackage("ffmpeg", "ffmpeg", "media", "popular", "原生 C/C++ 音訊與視訊轉碼剪輯命令列工具", "Termux 系統級 pkg 二進位工具", listOf("mp4", "mp3", "video", "audio", "transcode"), "pkg", "ffmpeg"),
    NativeCatalogPackage("qrcode", "qrcode", "media", "popular", "快速產生純文字或圖片版 QR Code 二維條碼", "純 Python / Termux & 沙盒皆可用", listOf("qr", "barcode", "scan"), "pip", "qrcode"),
    NativeCatalogPackage("pypdf", "pypdf", "media", "popular", "純 Python 合併、拆分、加密與擷取 PDF 文字", "純 Python / Termux & 沙盒皆可用", listOf("pdf", "pypdf2", "merge"), "pip", "pypdf"),
    NativeCatalogPackage("mutagen", "mutagen", "media", "niche", "讀取與編輯 MP3 / FLAC / M4A 音樂 ID3 標籤與專輯封面", "純 Python / Termux & 沙盒皆可用", listOf("mp3", "id3", "flac", "audio"), "pip", "mutagen"),
    NativeCatalogPackage("python-barcode", "python-barcode", "media", "niche", "產生 Code128、EAN-13 等 SVG / PNG 商品條碼", "純 Python / Termux & 沙盒皆可用", listOf("ean13", "code128", "svg"), "pip", "python-barcode"),
    NativeCatalogPackage("ascii-magic", "ascii-magic", "media", "niche", "將照片或字元轉為彩色的終端機 ANSI ASCII Art", "需先安裝 Pillow（Termux 請先裝 python-pillow）", listOf("ascii", "art", "ansi"), "pip", "ascii-magic"),
    NativeCatalogPackage("markdown", "markdown", "media", "niche", "把 Markdown 文件快速渲染轉換為乾淨 HTML", "純 Python / Termux & 沙盒皆可用", listOf("md", "html", "docs"), "pip", "markdown"),
    NativeCatalogPackage("jinja2", "jinja2", "web", "popular", "現代化 HTML / 設定檔 / 程式碼模板引擎", "純 Python / Termux & 沙盒皆可用", listOf("template", "html"), "pip", "jinja2"),
    NativeCatalogPackage("bottle", "bottle", "web", "niche", "零外部相依、單檔微架構 Python WSGI Web 框架", "純 Python / 手機秒裝啟動", listOf("micro", "wsgi", "server"), "pip", "bottle"),
    NativeCatalogPackage("websockets", "websockets", "web", "niche", "標準 asyncio 即時雙向 WebSocket 通訊庫", "純 Python（部分加速擴充會自動跳過）", listOf("ws", "realtime", "socket"), "pip", "websockets"),
    NativeCatalogPackage("starlette", "starlette", "web", "niche", "FastAPI 底層的高效能純 Python ASGI 非同步框架", "純 Python（無須 Rust 編譯即可於手機執行）", listOf("asgi", "async", "fastapi"), "pip", "starlette"),
    NativeCatalogPackage("pyjwt", "pyjwt", "web", "niche", "簽發與驗證 JSON Web Token (JWT) API 授權憑證", "純 Python / Termux & 沙盒皆可用", listOf("jwt", "auth", "token"), "pip", "pyjwt"),
    NativeCatalogPackage("tqdm", "tqdm", "niche", "popular", "一行程式碼為任何迴圈或下載加上即時進度條", "純 Python / Termux & 沙盒皆可用", listOf("progress", "bar"), "pip", "tqdm"),
    NativeCatalogPackage("faker", "faker", "niche", "niche", "自動產生測試用姓名、地址、電話與假資料集（支援繁中）", "純 Python / Termux & 沙盒皆可用", listOf("mock", "dummy", "testdata"), "pip", "faker"),
    NativeCatalogPackage("thefuzz", "thefuzz", "niche", "niche", "字串模糊比對與拼字相似度計算（原 fuzzywuzzy）", "純 Python / Termux & 沙盒皆可用", listOf("fuzzy", "fuzzywuzzy", "match"), "pip", "thefuzz"),
    NativeCatalogPackage("pyfiglet", "pyfiglet", "niche", "niche", "將英數文字轉成數十種復古大字體 ASCII Banner", "純 Python / Termux & 沙盒皆可用", listOf("figlet", "banner", "ascii"), "pip", "pyfiglet"),
    NativeCatalogPackage("colorama", "colorama", "niche", "niche", "跨平台終端機 ANSI 文字前景／背景色彩工具", "純 Python / Termux & 沙盒皆可用", listOf("ansi", "color", "terminal"), "pip", "colorama"),
    NativeCatalogPackage("arrow", "arrow", "niche", "niche", "比內建 datetime 更直覺人性化的時區與日期換算庫", "純 Python / Termux & 沙盒皆可用", listOf("datetime", "time", "timezone"), "pip", "arrow"),
    NativeCatalogPackage("pendulum", "pendulum", "niche", "niche", "強大易用的日曆週期、相對時間與多語系時間格式庫", "純 Python / 沙盒與 Termux 可用", listOf("date", "time", "tz"), "pip", "pendulum"),
    NativeCatalogPackage("humanize", "humanize", "niche", "niche", "將位元組大小、秒數與數字轉為人類易讀文字（如 2 hours ago）", "純 Python / Termux & 沙盒皆可用", listOf("format", "bytes", "readable"), "pip", "humanize"),
    NativeCatalogPackage("schedule", "schedule", "niche", "niche", "極簡人類語法排程器（every().hour.do(job)）", "純 Python / Termux 常駐排程好幫手", listOf("cron", "timer", "job"), "pip", "schedule"),
    NativeCatalogPackage("loguru", "loguru", "niche", "niche", "開箱即用的彩色日誌系統（支援自動切割與例外追蹤）", "純 Python / Termux & 沙盒皆可用", listOf("log", "logger", "debug"), "pip", "loguru"),
    NativeCatalogPackage("icecream", "icecream", "niche", "niche", "比 print() 更好的除錯利器 ic(x)，自動印出變數名稱與行號", "純 Python / Termux & 沙盒皆可用", listOf("ic", "debug", "print"), "pip", "icecream"),
    NativeCatalogPackage("symspellpy", "symspellpy", "niche", "niche", "極速編輯距離拼字檢查與自動糾錯演算法庫", "純 Python / 沙盒與 Termux 皆可用", listOf("spellcheck", "typo", "editdistance"), "pip", "symspellpy"),
    NativeCatalogPackage("pinyin", "pypinyin", "niche", "niche", "將中文漢字轉換為聲調拼音、首字母縮寫或注音風格", "純 Python / Termux & 沙盒皆可用", listOf("zh", "chinese", "hanzi", "pypinyin"), "pip", "pypinyin"),
    NativeCatalogPackage("jieba", "jieba", "niche", "niche", "經典中文自然語言斷詞與關鍵字萃取工具（結巴分詞）", "純 Python / Termux & 沙盒皆可用", listOf("nlp", "segment", "chinese"), "pip", "jieba"),
    NativeCatalogPackage("art", "art", "niche", "niche", "內含數百款文字藝術字體與趣味 ASCII 表情符號庫", "純 Python / Termux & 沙盒皆可用", listOf("ascii", "emoji", "text2art"), "pip", "art"),
    NativeCatalogPackage("pyyaml", "pyyaml", "system", "popular", "讀寫 YAML 設定檔與 CI/CD Workflow 描述檔", "沙盒 WASM / Termux 皆可用", listOf("yaml", "yml", "config"), "pip", "pyyaml"),
    NativeCatalogPackage("python-dotenv", "python-dotenv", "system", "popular", "自動從 .env 檔案載入專案環境變數", "純 Python / Termux & 沙盒皆可用", listOf("env", "dotenv", "secret"), "pip", "python-dotenv"),
    NativeCatalogPackage("clang", "clang", "system", "popular", "Android 原生 C / C++ 編譯器（編譯原生擴充必備）", "Termux pkg 原生套件", listOf("gcc", "c++", "compiler", "cc"), "pkg", "clang"),
    NativeCatalogPackage("cmake", "cmake", "system", "popular", "跨平台 C/C++ 專案與高階科學庫建置系統", "Termux pkg 原生套件", listOf("make", "build", "ninja"), "pkg", "cmake"),
    NativeCatalogPackage("git", "git", "system", "popular", "在手機工作區複製 GitHub 倉庫與管理程式碼版本", "Termux pkg 原生套件", listOf("github", "clone", "vcs"), "pkg", "git"),
    NativeCatalogPackage("sqlite3-cli", "sqlite", "system", "niche", "輕量級 SQLite 命令列資料庫管理工具", "Termux pkg 原生套件（Python 已內建 sqlite3）", listOf("sql", "db", "database"), "pkg", "sqlite"),
    NativeCatalogPackage("jq", "jq", "system", "niche", "極速命令列 JSON 篩選與格式化工具", "Termux pkg 原生套件", listOf("json", "cli", "shell"), "pkg", "jq"),
    NativeCatalogPackage("psutil", "psutil", "system", "popular", "讀取 CPU、記憶體、磁碟、網路與程序狀態", "系統監控與資源統計", listOf("process", "cpu", "memory", "monitor"), "pkg", "python-psutil"),
    NativeCatalogPackage("msgpack", "msgpack", "data", "niche", "高效能 MessagePack 二進位序列化與反序列化", "資料交換與快取序列化", listOf("messagepack", "serialize", "binary"), "pkg", "python-msgpack"),
    NativeCatalogPackage("grpcio", "grpcio", "web", "niche", "gRPC 高效能遠端程序呼叫與 HTTP/2 通訊核心", "Termux 官方預編譯原生擴充", listOf("grpc", "rpc", "protobuf"), "pkg", "python-grpcio"),
    NativeCatalogPackage("brotli", "Brotli", "web", "niche", "Brotli 高壓縮率資料壓縮與解壓縮", "Termux 官方預編譯原生擴充", listOf("compression", "decompress", "http"), "pkg", "python-brotli"),
    NativeCatalogPackage("bcrypt", "bcrypt", "system", "niche", "安全的 bcrypt 密碼雜湊與驗證", "Termux 官方預編譯原生擴充", listOf("password", "hash", "security"), "pkg", "python-bcrypt"),
    NativeCatalogPackage("pycryptodomex", "pycryptodomex", "system", "niche", "提供 AES、RSA、ECC、雜湊與安全隨機數等密碼學原語", "Termux 官方預編譯原生擴充", listOf("crypto", "aes", "rsa"), "pkg", "python-pycryptodomex"),
    NativeCatalogPackage("apsw", "apsw", "data", "niche", "SQLite 的進階 Python Wrapper，提供完整 SQLite API", "Termux 官方預編譯原生擴充", listOf("sqlite", "database", "sql"), "pkg", "python-apsw"),
    NativeCatalogPackage("tflite-runtime", "tflite-runtime", "data", "niche", "TensorFlow Lite 輕量模型推論執行環境", "Termux 官方 ARM64 預編譯；適合行動端模型推論", listOf("tensorflow-lite", "tflite", "inference"), "pkg", "python-tflite-runtime"),
    NativeCatalogPackage("torch", "torch", "data", "niche", "PyTorch 張量運算與深度學習框架", "Termux 官方 ARM64 預編譯；套件體積與依賴較大，按需安裝", listOf("pytorch", "deep-learning", "tensor"), "pkg", "python-torch"),
    NativeCatalogPackage("torchvision", "torchvision", "media", "niche", "PyTorch 電腦視覺資料集、模型與影像運算擴充", "Termux 官方 ARM64 預編譯；需搭配相容 PyTorch", listOf("vision", "image", "pytorch"), "pkg", "python-torchvision"),
    NativeCatalogPackage("torchaudio", "torchaudio", "media", "niche", "PyTorch 音訊資料集、訊號處理與模型擴充", "Termux 官方 ARM64 預編譯；需搭配相容 PyTorch", listOf("audio", "speech", "pytorch"), "pkg", "python-torchaudio")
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
        .filter { category == "all" || it.category == category || (category == "niche" && it.tier == "niche") }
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
