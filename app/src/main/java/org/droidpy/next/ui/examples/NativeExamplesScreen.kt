package org.droidpy.next.ui.examples

import org.droidpy.next.ui.interaction.WorkspaceBackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

private data class NativeExample(
    val title: String,
    val fileName: String,
    val category: String,
    val description: String,
    val source: String
)

private val nativeExamples = listOf(
    NativeExample(
        "DroidPy 主程式", "main.py", "基礎",
        "Python 版本、平台資訊與工作目錄檢查，不依賴第三方套件。",
        """import os
import platform
import sys

def main():
    print("DroidPy 原生 Python 執行成功")
    print("Python:", sys.version.split()[0])
    print("Platform:", platform.platform())
    print("工作目錄:", os.getcwd())
    print("檔案清單:", sorted(os.listdir("."))[:20])

if __name__ == "__main__":
    main()
"""
    ),
    NativeExample(
        "工具函式庫", "Utils.py", "工具",
        "可被其他 Python 檔案 import 的文字、路徑與資料整理工具。",
        """from pathlib import Path
from typing import Iterable

def format_table(rows: Iterable[tuple[str, object]]) -> str:
    pairs = [(str(key), str(value)) for key, value in rows]
    width = max((len(key) for key, _ in pairs), default=0)
    return "\n".join(f"{key:<{width}} : {value}" for key, value in pairs)

def safe_filename(name: str) -> str:
    cleaned = "".join(ch for ch in name.strip() if ch.isalnum() or ch in "._- ")
    return cleaned.strip(" .") or "untitled"

def ensure_folder(path: str) -> Path:
    folder = Path(path)
    folder.mkdir(parents=True, exist_ok=True)
    return folder

if __name__ == "__main__":
    print(format_table([("Python", "ready"), ("DroidPy", "native")]))
"""
    ),
    NativeExample(
        "圖表展示", "chart_demo.py", "圖表",
        "使用 matplotlib 繪製資料曲線；尚未安裝時會清楚提示。",
        """import math

try:
    import matplotlib.pyplot as plt
except ImportError:
    print("尚未安裝 matplotlib。")
    print("請到套件管理安裝 Termux 預編譯 python-matplotlib 後再執行。")
    raise SystemExit(0)

x = [index / 10 for index in range(100)]
y = [math.sin(value) * math.exp(-value / 8) for value in x]

plt.figure(figsize=(7, 4))
plt.plot(x, y, label="Damped sine wave")
plt.title("DroidPy Chart Demo")
plt.xlabel("Time")
plt.ylabel("Amplitude")
plt.grid(True, alpha=0.3)
plt.legend()
plt.tight_layout()
plt.show()
"""
    ),
    NativeExample(
        "互動式輸入", "interactive_cli.py", "互動",
        "在終端機輸入資料，計算筆數、總和、平均值與極值。",
        """def main():
    name = input("請輸入名稱：").strip() or "DroidPy 使用者"
    raw = input("請輸入逗號分隔的數字：").strip()
    values = [float(item.strip()) for item in raw.split(",") if item.strip()]
    if not values:
        print("沒有有效數字。")
        return

    print(f"\n你好，{name}！")
    print("筆數：", len(values))
    print("總和：", sum(values))
    print("平均：", sum(values) / len(values))
    print("最大：", max(values))
    print("最小：", min(values))

if __name__ == "__main__":
    main()
"""
    ),
    NativeExample(
        "登入後爬蟲工作階段", "crawler_session.py", "爬蟲",
        "先用爬蟲瀏覽器登入並擷取 Cookie，再由這支腳本讀取 cookies.json 發出請求。",
        """import json
import urllib.request
from pathlib import Path

SESSION_FILE = Path("cookies.json")
TARGET_URL = ""  # 留空時使用剛才登入的網址

def main():
    if not SESSION_FILE.exists():
        print("找不到 cookies.json。請先開啟爬蟲瀏覽器登入網站並擷取 Cookie。")
        return

    session = json.loads(SESSION_FILE.read_text(encoding="utf-8"))
    url = TARGET_URL.strip() or session.get("url", "")
    headers = dict(session.get("headers", {}))
    cookie_header = session.get("cookie_header", "")
    if cookie_header:
        headers["Cookie"] = cookie_header
    headers.setdefault("User-Agent", "DroidPy-Crawler/2.0")

    if not url.startswith(("http://", "https://")):
        print("目標網址無效：", url)
        return

    request = urllib.request.Request(url, headers=headers)
    try:
        with urllib.request.urlopen(request, timeout=25) as response:
            body = response.read()
            print("HTTP 狀態：", response.status)
            print("最終網址：", response.url)
            print("回應長度：", len(body))
            print(body[:500].decode("utf-8", errors="replace"))
    except Exception as error:
        print("請求失敗：", error)

if __name__ == "__main__":
    main()
"""
    )
)

@Composable
fun NativeExamplesScreen(
    onUseExample: (fileName: String, source: String) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var category by remember { mutableStateOf("全部") }
    val categories = listOf("全部", "基礎", "工具", "圖表", "互動", "爬蟲")
    val visible = nativeExamples.filter { category == "全部" || it.category == category }

    WorkspaceBackHandler(onBack = onClose)
    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BookOpenMark(Modifier.size(22.dp))
                Text("程式範例", style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f).padding(start = 10.dp))
                TextButton(onClick = onClose) { Text("返回編輯器") }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categories.forEach { item ->
                    FilterChip(
                        selected = category == item,
                        onClick = { category = item },
                        label = { Text(item) }
                    ,
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = Color.Transparent,
                            labelColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.82f),
                            selectedContainerColor = Color.Transparent,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        ),
                        border = null
                    )
                }
            }
            LazyColumn(
                Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(visible, key = { it.fileName }) { example ->
                    Surface(
                        modifier = Modifier.fillMaxWidth().clickable {
                            onUseExample(example.fileName, example.source)
                        },
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        shape = MaterialTheme.shapes.large
                    ) {
                        Column(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(example.title, style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.weight(1f))
                                Text(example.fileName, style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary)
                            }
                            Text(example.description, style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("建立或開啟範例", style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary)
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
    Canvas(modifier) {
        val stroke = Stroke(width = 1.7.dp.toPx())
        val half = size.width / 2f
        val page = Path().apply {
            moveTo(half, size.height * 0.22f)
            cubicTo(size.width * 0.34f, size.height * 0.08f, size.width * 0.12f, size.height * 0.12f, size.width * 0.08f, size.height * 0.2f)
            lineTo(size.width * 0.08f, size.height * 0.78f)
            cubicTo(size.width * 0.25f, size.height * 0.7f, size.width * 0.39f, size.height * 0.73f, half, size.height * 0.84f)
            close()
        }
        drawPath(page, color, style = stroke)
        val other = Path().apply {
            moveTo(half, size.height * 0.22f)
            cubicTo(size.width * 0.66f, size.height * 0.08f, size.width * 0.88f, size.height * 0.12f, size.width * 0.92f, size.height * 0.2f)
            lineTo(size.width * 0.92f, size.height * 0.78f)
            cubicTo(size.width * 0.75f, size.height * 0.7f, size.width * 0.61f, size.height * 0.73f, half, size.height * 0.84f)
            close()
        }
        drawPath(other, color, style = stroke)
        drawLine(color, Offset(half, size.height * 0.22f), Offset(half, size.height * 0.84f), strokeWidth = stroke.width)
    }
}
