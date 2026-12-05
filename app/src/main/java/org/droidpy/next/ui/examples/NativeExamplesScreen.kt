package org.droidpy.next.ui.examples

import org.droidpy.next.ui.interaction.WorkspaceBackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

private data class NativeExample(
    val title: String, val fileName: String, val description: String,
    val packages: String, val install: String, val source: String
)

private val nativeExamples = listOf(
    NativeExample("DroidPy 主程式", "main.py", "查看 Python 版本、Android 執行環境、目前目錄與檔案清單。", "sys、platform、os", "Python 內建，無需安裝",
        """import os, platform, sys
print("Python:", sys.version)
print("平台:", platform.platform())
print("目前目錄:", os.getcwd())
print("檔案:", os.listdir(".")[:20])
"""),
    NativeExample("路徑與檔案管理", "pathlib_demo.py", "建立資料夾、列出檔案、讀寫文字與檢查檔案大小。", "pathlib、os", "內建，無需安裝",
        """from pathlib import Path
folder = Path("DroidPy_demo")
folder.mkdir(exist_ok=True)
file = folder / "hello.txt"
file.write_text("Hello from DroidPy!", encoding="utf-8")
print(file.exists(), file.stat().st_size)
print(file.read_text(encoding="utf-8"))
print(list(Path(".").glob("*.py")))
"""),
    NativeExample("CSV 試算表資料", "csv_demo.py", "讀取與建立 CSV，適合名單、報表與爬蟲結果。", "csv", "內建，無需安裝",
        """import csv
rows = [{"name": "Amy", "age": 24}, {"name": "Ben", "age": 31}]
with open("people.csv", "w", newline="", encoding="utf-8-sig") as f:
    writer = csv.DictWriter(f, fieldnames=rows[0].keys())
    writer.writeheader()
    writer.writerows(rows)
with open("people.csv", encoding="utf-8-sig") as f:
    for row in csv.DictReader(f):
        print(row)
"""),
    NativeExample("JSON API 資料", "json_demo.py", "解析 API 常見 JSON、修改欄位並輸出 UTF-8 檔案。", "json", "內建，無需安裝",
        """import json
data = {"app": "DroidPy", "version": 2, "features": ["Python", "Terminal"], "ready": True}
text = json.dumps(data, ensure_ascii=False, indent=2)
print(text)
restored = json.loads(text)
print("功能數量:", len(restored["features"]))
with open("settings_demo.json", "w", encoding="utf-8") as f:
    f.write(text)
"""),
    NativeExample("SQLite 本機資料庫", "sqlite_demo.py", "不需資料庫伺服器即可建立資料表、寫入與查詢資料。", "sqlite3", "內建，無需安裝",
        """import sqlite3
db = sqlite3.connect("demo.db")
db.execute("CREATE TABLE IF NOT EXISTS tasks (id INTEGER PRIMARY KEY, title TEXT)")
db.execute("INSERT INTO tasks(title) VALUES (?)", ("認識 SQLite",))
db.commit()
for row in db.execute("SELECT * FROM tasks"):
    print(row)
db.close()
"""),
    NativeExample("正規表示式文字擷取", "regex_demo.py", "從文字中找出網址、Email、電話、數字與指定格式內容。", "re", "內建，無需安裝",
        """import re
text = "Email amy@example.com 網站 https://example.org 訂單 DP-2026-001"
patterns = {"Email": r"[\w.+-]+@[\w.-]+\.[A-Za-z]{2,}",
            "網址": r"https?://[^\s]+", "訂單": r"DP-\d{4}-\d{3}"}
for label, pattern in patterns.items():
    print(label, re.findall(pattern, text))
"""),
    NativeExample("日期時間與時區", "datetime_demo.py", "日期計算、時間格式化、時區轉換與時間差。", "datetime、zoneinfo", "內建，無需安裝",
        """from datetime import datetime, timedelta
from zoneinfo import ZoneInfo
now = datetime.now().astimezone()
print("本地時間:", now.strftime("%Y-%m-%d %H:%M:%S %Z"))
print("七天後:", now + timedelta(days=7))
print("東京:", datetime.now(ZoneInfo("Asia/Tokyo")))
"""),
    NativeExample("日誌與錯誤追蹤", "logging_demo.py", "將執行狀態、警告與錯誤寫入日誌檔，方便除錯。", "logging、traceback", "內建，無需安裝",
        """import logging
logging.basicConfig(filename="demo.log", level=logging.DEBUG,
                    format="%(asctime)s %(levelname)s %(message)s", encoding="utf-8")
logging.info("程式開始")
try:
    result = 10 / 0
except ZeroDivisionError:
    logging.exception("計算發生錯誤")
print("日誌已寫入 demo.log")
"""),
    NativeExample("HTTP 網路請求", "requests_demo.py", "呼叫公開 API、讀取狀態碼、標頭與 JSON 回應。", "requests", "套件管理搜尋並安裝：requests",
        """try:
    import requests
except ImportError:
    print("請先在 DroidPy 套件管理安裝 requests")
    raise SystemExit(0)
try:
    response = requests.get("https://httpbin.org/json", timeout=15)
    print("HTTP:", response.status_code)
    response.raise_for_status()
    print(response.json())
except requests.RequestException as error:
    print("請求失敗:", error)
"""),
    NativeExample("HTTPX 非同步請求", "httpx_async.py", "示範 async/await 與非同步 HTTP，同時抓取多個網址。", "httpx、asyncio", "套件管理搜尋並安裝：httpx",
        """import asyncio
try:
    import httpx
except ImportError:
    print("請先安裝 httpx")
    raise SystemExit(0)
async def main():
    urls = ["https://example.com", "https://httpbin.org/get"]
    async with httpx.AsyncClient(timeout=15) as client:
        results = await asyncio.gather(*(client.get(url) for url in urls))
    for response in results:
        print(response.status_code, response.url, len(response.text))
asyncio.run(main())
"""),
    NativeExample("BeautifulSoup 網頁解析", "beautifulsoup_demo.py", "解析 HTML 節點，擷取標題、連結與文字，是爬蟲常用工具。", "beautifulsoup4（bs4）", "套件管理搜尋並安裝：beautifulsoup4",
        """try:
    from bs4 import BeautifulSoup
except ImportError:
    print("請先安裝 beautifulsoup4")
    raise SystemExit(0)
html = '<html><title>範例網站</title><body><h1>DroidPy</h1><a href="/docs">文件</a></body></html>'
soup = BeautifulSoup(html, "html.parser")
print("標題:", soup.title.get_text(strip=True))
print("H1:", soup.select_one("h1").get_text(strip=True))
for link in soup.select("a"):
    print(link.get_text(strip=True), link.get("href"))
"""),
    NativeExample("lxml XML／HTML 解析", "lxml_demo.py", "以 XPath 查詢 XML/HTML，適合結構化文件與爬蟲解析。", "lxml", "套件管理搜尋 lxml，確認 Android 相容版本",
        """try:
    from lxml import etree
except ImportError:
    print("請先在套件管理搜尋 lxml")
    raise SystemExit(0)
root = etree.fromstring(b"<catalog><book id='1'><title>Python</title></book></catalog>")
print(root.xpath("//book/@id"))
print(root.xpath("string(//book/title)"))
"""),
    NativeExample("Pandas 資料分析", "pandas_demo.py", "用 DataFrame 整理表格、篩選資料、分組統計與匯出 CSV。", "pandas、numpy", "套件管理搜尋並安裝：pandas、numpy",
        """try:
    import pandas as pd
except ImportError:
    print("請先安裝 pandas 與 numpy")
    raise SystemExit(0)
data = pd.DataFrame({"商品": ["書", "筆", "書"], "價格": [320, 25, 320], "數量": [2, 10, 1]})
print(data)
print(data.groupby("商品")["數量"].sum())
print("總金額:", (data["價格"] * data["數量"]).sum())
data.to_csv("sales.csv", index=False, encoding="utf-8-sig")
"""),
    NativeExample("NumPy 數值運算", "numpy_demo.py", "快速陣列、矩陣、統計與向量化運算，是科學計算基礎。", "numpy", "套件管理搜尋並安裝：numpy",
        """try:
    import numpy as np
except ImportError:
    print("請先安裝 numpy")
    raise SystemExit(0)
values = np.array([12, 18, 25, 31, 44], dtype=float)
print("平均:", values.mean(), "標準差:", values.std())
print("大於 20:", values[values > 20])
matrix = np.arange(1, 10).reshape(3, 3)
print(matrix)
print("每欄總和:", matrix.sum(axis=0))
"""),
    NativeExample("Matplotlib 資料視覺化", "matplotlib_demo.py", "繪製折線、長條與散佈圖，把數據轉成圖表。", "matplotlib、numpy", "套件管理搜尋並安裝：matplotlib、numpy",
        """try:
    import matplotlib.pyplot as plt
except ImportError:
    print("請先安裝 matplotlib")
    raise SystemExit(0)
months = ["Jan", "Feb", "Mar", "Apr", "May"]
sales = [12, 18, 15, 27, 33]
plt.figure(figsize=(7, 4))
plt.plot(months, sales, marker="o", label="Sales")
plt.bar(months, sales, alpha=0.25)
plt.title("Monthly Sales")
plt.xlabel("Month")
plt.ylabel("Orders")
plt.grid(True, alpha=0.25)
plt.legend()
plt.tight_layout()
plt.show()
"""),
    NativeExample("Pillow 圖片處理", "pillow_demo.py", "讀取、縮放、裁切、旋轉與儲存 JPG／PNG 圖片。", "Pillow（PIL）", "套件管理搜尋並安裝：pillow",
        """try:
    from PIL import Image, ImageDraw
except ImportError:
    print("請先安裝 pillow")
    raise SystemExit(0)
image = Image.new("RGB", (480, 300), "#26364a")
draw = ImageDraw.Draw(image)
draw.rounded_rectangle((30, 30, 450, 270), radius=24, outline="#f5c2e7", width=5)
draw.text((65, 110), "DroidPy Image Demo", fill="white")
image.save("droidpy_demo.png")
print("已建立 droidpy_demo.png")
"""),
    NativeExample("OpenPyXL Excel 活頁簿", "openpyxl_demo.py", "建立與讀取 .xlsx，設定儲存格、工作表與欄寬。", "openpyxl", "套件管理搜尋並安裝：openpyxl",
        """try:
    from openpyxl import Workbook, load_workbook
except ImportError:
    print("請先安裝 openpyxl")
    raise SystemExit(0)
book = Workbook()
sheet = book.active
sheet.title = "銷售"
sheet.append(["商品", "數量", "單價"])
sheet.append(["筆記本", 3, 80])
sheet["D1"] = "小計"
sheet["D2"] = "=B2*C2"
book.save("sales_demo.xlsx")
check = load_workbook("sales_demo.xlsx", data_only=False)
print(check["銷售"]["A2"].value, check["銷售"]["D2"].value)
"""),
    NativeExample("python-docx Word 文件", "python_docx_demo.py", "自動產生 .docx 報告，加入標題、段落、清單與表格。", "python-docx", "套件管理搜尋並安裝：python-docx",
        """try:
    from docx import Document
except ImportError:
    print("請先安裝 python-docx")
    raise SystemExit(0)
doc = Document()
doc.add_heading("DroidPy 自動報告", 0)
doc.add_paragraph("這份文件由 Python 自動產生。")
for item in ["整理資料", "分析結果", "輸出報告"]:
    doc.add_paragraph(item, style="List Bullet")
doc.save("droidpy_report.docx")
print("已建立 Word 文件")
"""),
    NativeExample("pypdf PDF 文件讀取", "pypdf_demo.py", "讀取 PDF 頁數與文字，適合文件搜尋與摘要前處理。", "pypdf", "套件管理搜尋並安裝：pypdf",
        """try:
    from pypdf import PdfReader
except ImportError:
    print("請先安裝 pypdf")
    raise SystemExit(0)
try:
    reader = PdfReader("sample.pdf")
    print("頁數:", len(reader.pages))
    for number, page in enumerate(reader.pages[:3], 1):
        print("第", number, "頁:", (page.extract_text() or "")[:1000])
except FileNotFoundError:
    print("請把 sample.pdf 放在目前工作目錄")
"""),
    NativeExample("PyYAML 設定檔", "pyyaml_demo.py", "讀寫 YAML 設定，常見於部署設定、工具設定與資料交換。", "PyYAML（yaml）", "套件管理搜尋並安裝：pyyaml",
        """try:
    import yaml
except ImportError:
    print("請先安裝 pyyaml")
    raise SystemExit(0)
config = {"app": "DroidPy", "debug": False, "plugins": ["requests", "pandas"]}
text = yaml.safe_dump(config, allow_unicode=True, sort_keys=False)
print(text)
print(yaml.safe_load(text))
"""),
    NativeExample("Rich 終端機美化", "rich_demo.py", "在終端機顯示彩色文字、表格與更清楚的輸出。", "rich", "套件管理搜尋並安裝：rich",
        """try:
    from rich.console import Console
    from rich.table import Table
except ImportError:
    print("請先安裝 rich")
    raise SystemExit(0)
console = Console()
table = Table(title="DroidPy 套件用途")
table.add_column("套件")
table.add_column("用途")
table.add_row("requests", "HTTP 請求")
table.add_row("pandas", "表格分析")
table.add_row("pillow", "圖片處理")
console.print(table)
console.print("[bold green]範例執行成功[/bold green]")
"""),
    NativeExample("TQDM 長任務進度條", "tqdm_demo.py", "為大量迴圈或批次處理顯示進度與速度。", "tqdm", "套件管理搜尋並安裝：tqdm",
        """import time
try:
    from tqdm import tqdm
except ImportError:
    print("請先安裝 tqdm")
    raise SystemExit(0)
total = 0
for number in tqdm(range(30), desc="處理資料"):
    total += number
    time.sleep(0.03)
print("結果:", total)
"""),
    NativeExample("psutil 系統資源", "psutil_demo.py", "查看 CPU、記憶體與程序資訊；Android 可見範圍受系統限制。", "psutil", "套件管理搜尋 psutil，確認 Android 相容性",
        """try:
    import psutil
except ImportError:
    print("請先在套件管理搜尋 psutil")
    raise SystemExit(0)
print("CPU:", psutil.cpu_percent(interval=1), "%")
memory = psutil.virtual_memory()
print("記憶體:", memory.percent, "%")
print("可用:", round(memory.available / 1024**2), "MB")
"""),
    NativeExample("SymPy 符號數學", "sympy_demo.py", "進行代數化簡、微分、積分與方程式求解。", "sympy", "套件管理搜尋並安裝：sympy",
        """try:
    import sympy as sp
except ImportError:
    print("請先安裝 sympy")
    raise SystemExit(0)
x = sp.symbols("x")
print("因式分解:", sp.factor(x**2 + 2*x + 1))
print("微分:", sp.diff(sp.sin(x) * x**2, x))
print("積分:", sp.integrate(x**2, x))
print("解方程:", sp.solve(x**2 - 4, x))
"""),
    NativeExample("SciPy 科學計算", "scipy_demo.py", "示範統計工具；大型原生套件必須有相容 Android wheel 才能安裝。", "scipy、numpy", "先在套件管理確認 scipy 可安裝",
        """try:
    from scipy import stats
except ImportError:
    print("目前環境未安裝或不支援 scipy。")
    print("請先確認有 Android／Python 相容版本。")
    raise SystemExit(0)
samples = [12, 15, 14, 10, 18, 17, 16, 13]
print("平均:", stats.tmean(samples))
print("中位數:", stats.tmedian(samples))
print("標準差:", stats.tstd(samples))
"""),
    NativeExample("機器學習：線性回歸", "machine_learning_demo.py", "用 NumPy 從零理解訓練資料、預測、誤差與梯度下降，避開難安裝的原生 ML 框架。", "numpy", "套件管理搜尋並安裝：numpy",
        """try:
    import numpy as np
except ImportError:
    print("請先安裝 numpy")
    raise SystemExit(0)
x = np.array([1, 2, 3, 4, 5], dtype=float)
y = np.array([3, 5, 7, 9, 11], dtype=float)
weight, bias, rate = 0.0, 0.0, 0.01
for _ in range(3000):
    error = weight * x + bias - y
    weight -= rate * 2 * (error * x).mean()
    bias -= rate * 2 * error.mean()
print("學到的公式: y =", round(weight, 3), "* x +", round(bias, 3))
print("x=8 預測:", weight * 8 + bias)
"""),
    NativeExample("QR Code 產生器", "qrcode_demo.py", "把網址或文字轉成 QR Code 圖片，適合分享連結與標籤。", "qrcode、Pillow", "套件管理搜尋並安裝：qrcode、pillow",
        """try:
    import qrcode
except ImportError:
    print("請先安裝 qrcode 與 pillow")
    raise SystemExit(0)
image = qrcode.make("https://www.google.com")
image.save("droidpy_qrcode.png")
print("已建立 droidpy_qrcode.png")
"""),
    NativeExample("ZIP 壓縮與解壓", "zipfile_demo.py", "建立 ZIP、列出壓縮檔內容與解壓到指定資料夾。", "zipfile、pathlib", "內建，無需安裝",
        """from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED
folder = Path("zip_source")
folder.mkdir(exist_ok=True)
(folder / "hello.txt").write_text("DroidPy ZIP demo", encoding="utf-8")
with ZipFile("demo.zip", "w", ZIP_DEFLATED) as archive:
    archive.write(folder / "hello.txt", "hello.txt")
with ZipFile("demo.zip") as archive:
    print("檔案:", archive.namelist())
    archive.extractall("zip_output")
print(Path("zip_output/hello.txt").read_text(encoding="utf-8"))
"""),
    NativeExample("雜湊與檔案完整性", "hashlib_demo.py", "計算 SHA-256 摘要，用於檔案校驗與資料完整性檢查。", "hashlib、secrets", "內建，無需安裝",
        """import hashlib, secrets
message = "DroidPy".encode("utf-8")
print("SHA-256:", hashlib.sha256(message).hexdigest())
print("安全隨機 Token:", secrets.token_urlsafe(24))
"""),
    NativeExample("多執行緒網路工作", "threading_demo.py", "理解執行緒與併發 I/O；CPU 密集工作不一定因此更快。", "concurrent.futures、urllib", "內建，無需安裝",
        """from concurrent.futures import ThreadPoolExecutor
from urllib.request import urlopen
def check(url):
    try:
        with urlopen(url, timeout=10) as response:
            return url, response.status
    except Exception as error:
        return url, str(error)
urls = ["https://example.com", "https://httpbin.org/get"]
with ThreadPoolExecutor(max_workers=2) as pool:
    for result in pool.map(check, urls):
        print(result)
"""),
    NativeExample("爬蟲登入工作階段", "crawler_session.py", "讀取瀏覽器匯出的 Cookie JSON，再帶入 HTTP 請求；請遵守網站規範。", "json、urllib.request", "內建，無需安裝",
        """import json
import urllib.request
from pathlib import Path
session_file = Path("cookies.json")
if not session_file.exists():
    print("請先在爬蟲瀏覽器登入並匯出 cookies.json")
    raise SystemExit(0)
session = json.loads(session_file.read_text(encoding="utf-8"))
url = session.get("url", "")
headers = dict(session.get("headers", {}))
if session.get("cookie_header"):
    headers["Cookie"] = session["cookie_header"]
if not url.startswith(("http://", "https://")):
    print("cookies.json 裡沒有有效網址")
    raise SystemExit(0)
request = urllib.request.Request(url, headers=headers)
with urllib.request.urlopen(request, timeout=20) as response:
    print("HTTP:", response.status, response.url)
    print(response.read(500).decode("utf-8", errors="replace"))
"""),
    NativeExample("Flask 本機 Web API", "flask_demo.py", "建立輕量 HTTP API，理解路由與 JSON 回應；執行後會啟動本機服務。", "flask", "套件管理搜尋並安裝：flask",
        """try:
    from flask import Flask, jsonify
except ImportError:
    print("請先安裝 flask")
    raise SystemExit(0)
app = Flask(__name__)
@app.get("/")
def home():
    return "DroidPy Flask demo"
@app.get("/api/status")
def status():
    return jsonify({"app": "DroidPy", "ready": True})
if __name__ == "__main__":
    app.run(host="127.0.0.1", port=5000, debug=False)
"""),
    NativeExample("FastAPI 型別化 API", "fastapi_demo.py", "用型別提示建立 API 與自動資料驗證；需安裝相容版本後啟動。", "fastapi、uvicorn", "套件管理搜尋並安裝：fastapi、uvicorn",
        """try:
    from fastapi import FastAPI
    import uvicorn
except ImportError:
    print("請先安裝 fastapi 與 uvicorn")
    raise SystemExit(0)
app = FastAPI(title="DroidPy API")
@app.get("/hello/{name}")
def hello(name: str, count: int = 1):
    return {"message": f"Hello {name}", "count": count}
if __name__ == "__main__":
    uvicorn.run(app, host="127.0.0.1", port=8000)
""")
)

@Composable
fun NativeExamplesScreen(
    onUseExample: (fileName: String, source: String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var searchText by remember { mutableStateOf("") }
    val query = searchText.trim()
    val visible = remember(query) {
        if (query.isEmpty()) nativeExamples
        else nativeExamples.filter { example ->
            listOf(example.title, example.fileName, example.description, example.packages, example.install)
                .any { it.contains(query, ignoreCase = true) }
        }
    }
    WorkspaceBackHandler(onBack = onClose)
    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BookOpenMark(Modifier.size(24.dp))
                Text("學習範例", style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f).padding(start = 10.dp))
                TextButton(onClick = onClose) { Text("返回編輯器") }
            }
            OutlinedTextField(
                value = searchText,
                onValueChange = { searchText = it },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
                singleLine = true,
                placeholder = { Text("搜尋範例、套件或用途") },
                leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = "搜尋") },
                trailingIcon = {
                    if (searchText.isNotEmpty()) TextButton(onClick = { searchText = "" }) { Text("清除") }
                },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = MaterialTheme.colorScheme.onSurface,
                    unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedLeadingIconColor = MaterialTheme.colorScheme.primary,
                    unfocusedLeadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
            Text("共 ${nativeExamples.size} 個範例 · 點選即可載入編輯器",
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (visible.isEmpty()) {
                Text("沒有符合的範例，試試套件名稱或功能關鍵字。",
                    modifier = Modifier.padding(20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                LazyColumn(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(visible, key = { it.fileName }) { example ->
                        Surface(
                            modifier = Modifier.fillMaxWidth().clickable {
                                onUseExample(example.fileName, example.source)
                            },
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            shape = MaterialTheme.shapes.large
                        ) {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(example.title, style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.weight(1f))
                                    Text(example.fileName, style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary)
                                }
                                Text(example.description, style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text("套件／模組：${example.packages}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface)
                                Text("安裝：${example.install}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary)
                                Text("載入此範例 →", style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BookOpenMark(modifier: Modifier = Modifier) {
    val color = MaterialTheme.colorScheme.primary
    androidx.compose.foundation.Canvas(modifier) {
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.7.dp.toPx())
        val half = size.width / 2f
        val left = androidx.compose.ui.graphics.Path().apply {
            moveTo(half, size.height * 0.22f)
            cubicTo(size.width * 0.34f, size.height * 0.08f, size.width * 0.12f, size.height * 0.12f, size.width * 0.08f, size.height * 0.2f)
            lineTo(size.width * 0.08f, size.height * 0.78f)
            cubicTo(size.width * 0.25f, size.height * 0.7f, size.width * 0.39f, size.height * 0.73f, half, size.height * 0.84f)
            close()
        }
        drawPath(left, color, style = stroke)
        val right = androidx.compose.ui.graphics.Path().apply {
            moveTo(half, size.height * 0.22f)
            cubicTo(size.width * 0.66f, size.height * 0.08f, size.width * 0.88f, size.height * 0.12f, size.width * 0.92f, size.height * 0.2f)
            lineTo(size.width * 0.92f, size.height * 0.78f)
            cubicTo(size.width * 0.75f, size.height * 0.7f, size.width * 0.61f, size.height * 0.73f, half, size.height * 0.84f)
            close()
        }
        drawPath(right, color, style = stroke)
        drawLine(color, androidx.compose.ui.geometry.Offset(half, size.height * 0.22f),
            androidx.compose.ui.geometry.Offset(half, size.height * 0.84f), strokeWidth = stroke.width)
    }
}
