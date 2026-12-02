package org.droidpy.next.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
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
import androidx.compose.ui.unit.dp

data class NativeSettingsFileItem(
    val id: String,
    val name: String,
    val updatedAt: Long
)

@Composable
fun NativeSettingsHub(
    themeOptions: List<String>,
    selectedTheme: String,
    onThemeChange: (String) -> Unit,
    sceneOptions: List<String>,
    selectedScene: String,
    onSceneChange: (String) -> Unit,
    opacity: Float,
    onOpacityChange: (Float) -> Unit,
    runtimeStatus: String,
    versionName: String,
    bridgePort: Int,
    files: List<NativeSettingsFileItem>,
    activeFileId: String?,
    onSelectFile: (String) -> Unit,
    onInitializePython: () -> Unit,
    onOpenTerminal: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val categories = listOf("外觀與背景", "Python 執行環境", "專案檔案", "關於")
    var category by remember { mutableStateOf(categories.first()) }
    BackHandler(enabled = true, onBack = onClose)

    Surface(modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("設定", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                TextButton(onClick = onClose) { Text("完成") }
            }
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                categories.forEach { item ->
                    FilterChip(
                        selected = category == item,
                        onClick = { category = item },
                        label = { Text(item) }
                    )
                }
            }
            Column(
                Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 14.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                when (category) {
                    "外觀與背景" -> {
                        Text("介面主題", style = MaterialTheme.typography.titleMedium)
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            themeOptions.chunked(3).forEach { group ->
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    group.forEach { item ->
                                        FilterChip(
                                            selected = selectedTheme == item,
                                            onClick = { onThemeChange(item) },
                                            label = { Text(item) }
                                        )
                                    }
                                }
                            }
                        }
                        Text("動態背景", style = MaterialTheme.typography.titleMedium)
                        Row(
                            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            sceneOptions.forEach { item ->
                                FilterChip(
                                    selected = selectedScene == item,
                                    onClick = { onSceneChange(item) },
                                    label = { Text(item) }
                                )
                            }
                        }
                        Text("工作區紙層透明度：${opacity.toInt()}%", style = MaterialTheme.typography.titleMedium)
                        Slider(
                            value = opacity,
                            onValueChange = onOpacityChange,
                            valueRange = 0f..100f,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            "調整編輯器與終端機表面透光程度，讓動態背景保持可見。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    "Python 執行環境" -> {
                        Text("Termux 原生執行環境", style = MaterialTheme.typography.titleMedium)
                        Text(runtimeStatus, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Button(onClick = onInitializePython, modifier = Modifier.fillMaxWidth()) {
                            Text("初始化 Python 與 pip")
                        }
                        OutlinedButton(onClick = onOpenTerminal, modifier = Modifier.fillMaxWidth()) {
                            Text("開啟終端機與套件工具")
                        }
                        Text(
                            "套件管理會使用 Termux 官方預編譯套件與 PyPI；不支援的原生套件不會在手機上盲目編譯。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    "專案檔案" -> {
                        Text("目前工作區", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "選擇已保存的 Python 檔案即可切換回編輯器。建立、重新命名與刪除功能會在原生檔案管理頁逐步恢復。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        files.forEach { file ->
                            Surface(
                                color = if (file.id == activeFileId) MaterialTheme.colorScheme.secondaryContainer
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(file.name, modifier = Modifier.weight(1f),
                                        color = if (file.id == activeFileId) MaterialTheme.colorScheme.onSecondaryContainer
                                            else MaterialTheme.colorScheme.onSurface)
                                    TextButton(onClick = { onSelectFile(file.id) }) {
                                        Text(if (file.id == activeFileId) "目前" else "開啟")
                                    }
                                }
                            }
                        }
                    }
                    else -> {
                        Text("DroidPy", style = MaterialTheme.typography.headlineSmall)
                        Text("版本：$versionName")
                        Text("原生橋接連接埠：$bridgePort")
                        Text(
                            "Android 原生 Kotlin／Jetpack Compose 工作區，內嵌 Termux ARM64 Python 執行環境。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.size(2.dp))
            }
        }
    }
}
