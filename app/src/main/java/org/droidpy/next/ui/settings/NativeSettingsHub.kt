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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class NativeSettingsFileItem(
    val id: String,
    val name: String,
    val updatedAt: Long
)

@Composable
fun NativeSettingsHub(
    initialCategory: String = "外觀與背景",
    themeOptions: List<String>,
    selectedTheme: String,
    onThemeChange: (String) -> Unit,
    sceneOptions: List<String>,
    selectedScene: String,
    onSceneChange: (String) -> Unit,
    opacity: Float,
    onOpacityChange: (Float) -> Unit,
    editorFontSize: Int,
    onEditorFontSizeChange: (Int) -> Unit,
    editorTabSize: Int,
    onEditorTabSizeChange: (Int) -> Unit,
    editorSymbolBar: Boolean,
    onEditorSymbolBarChange: (Boolean) -> Unit,
    workspaceSwipeEnabled: Boolean,
    onWorkspaceSwipeEnabledChange: (Boolean) -> Unit,
    runtimeStatus: String,
    versionName: String,
    bridgePort: Int,
    files: List<NativeSettingsFileItem>,
    activeFileId: String?,
    onSelectFile: (String) -> Unit,
    onCreateFile: (String) -> Unit,
    onRenameFile: (String, String) -> Unit,
    onDeleteFile: (String) -> Unit,
    onOpenTerminal: () -> Unit,
    onOpenPackageManager: () -> Unit,
    onOpenPythonEnvironment: () -> Unit,
    onOpenStorageManager: () -> Unit,
    onOpenAbout: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val categories = listOf("外觀與背景", "編輯器", "手勢操作", "Python 執行環境", "專案檔案", "關於")
    var category by remember(initialCategory) { mutableStateOf(initialCategory.takeIf { it in categories } ?: categories.first()) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<NativeSettingsFileItem?>(null) }
    var deleteTarget by remember { mutableStateOf<NativeSettingsFileItem?>(null) }
    var fileNameInput by remember { mutableStateOf("") }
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
                    "編輯器" -> {
                        Text("字體大小：$editorFontSize sp", style = MaterialTheme.typography.titleMedium)
                        Slider(value = editorFontSize.toFloat(), onValueChange = { onEditorFontSizeChange(it.toInt().coerceIn(11, 22)) }, valueRange = 11f..22f, steps = 10, modifier = Modifier.fillMaxWidth())
                        Text("縮排空格", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(2, 4).forEach { size ->
                                FilterChip(selected = editorTabSize == size, onClick = { onEditorTabSizeChange(size) }, label = { Text("$size 格") },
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
                        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) { Text("符號快捷列"); Text("顯示常用 Python 符號輸入列", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                            Switch(checked = editorSymbolBar, onCheckedChange = onEditorSymbolBarChange)
                        }
                    }
                    "手勢操作" -> {
                        Text("工作區手勢", style = MaterialTheme.typography.titleMedium)
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text("左右滑動切換頁面", style = MaterialTheme.typography.bodyLarge)
                                Text(
                                    "在手機或平板單窗模式下，於編輯器與終端機之間左右滑動。平板分割模式不攔截內容滑動。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = workspaceSwipeEnabled,
                                onCheckedChange = onWorkspaceSwipeEnabledChange
                            )
                        }
                        Text("固定手勢規則", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "分隔線拖曳：平板橫屏分割模式可直接拖動。\n返回操作：優先關閉目前開啟的設定、範例或瀏覽器，再返回工作區。\n編輯器與終端機內容：優先保留文字選取、捲動及輸入操作，不由頁面切換手勢搶走。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    "Python 執行環境" -> {
                        Text("Termux 原生執行環境", style = MaterialTheme.typography.titleMedium)
                        Text(runtimeStatus, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        TextButton(onClick = onOpenPackageManager, modifier = Modifier.fillMaxWidth()) {
                            Text("開啟套件管理器")
                        }
                        TextButton(onClick = onOpenPythonEnvironment, modifier = Modifier.fillMaxWidth()) {
                            Text("Python 環境診斷")
                        }
                        TextButton(onClick = onOpenTerminal, modifier = Modifier.fillMaxWidth()) {
                            Text("開啟終端機")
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
                            "管理工作區中的 Python 檔案。操作前會先保存目前編輯內容；最後一個檔案會受到保護。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(onClick = onOpenStorageManager, modifier = Modifier.fillMaxWidth()) {
                            Text("外部儲存與資料夾管理")
                        }
                        TextButton(
                            onClick = { fileNameInput = ""; showCreateDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("新增 Python 檔案") }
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
                                    Column(horizontalAlignment = Alignment.End) {
                                        TextButton(onClick = { onSelectFile(file.id) }) {
                                            Text(if (file.id == activeFileId) "目前" else "開啟")
                                        }
                                        Row {
                                            TextButton(onClick = {
                                                renameTarget = file
                                                fileNameInput = file.name.removeSuffix(".py")
                                                showCreateDialog = false
                                            }) { Text("重新命名") }
                                            TextButton(onClick = { deleteTarget = file }) { Text("刪除") }
                                        }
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
                        TextButton(onClick = onOpenAbout, modifier = Modifier.fillMaxWidth()) {
                            Text("版本資訊與更新")
                        }
                    }
                }
                Spacer(Modifier.size(2.dp))
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            title = { Text("新增 Python 檔案") },
            text = {
                OutlinedTextField(
                    value = fileNameInput,
                    onValueChange = { fileNameInput = it },
                    singleLine = true,
                    label = { Text("檔案名稱") },
                    placeholder = { Text("例如：tools") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = fileNameInput.trim()
                    if (name.isNotEmpty()) {
                        showCreateDialog = false
                        onCreateFile(name)
                    }
                }) { Text("建立") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) { Text("取消") }
            }
        )
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("重新命名 Python 檔案") },
            text = {
                OutlinedTextField(
                    value = fileNameInput,
                    onValueChange = { fileNameInput = it },
                    singleLine = true,
                    label = { Text("新檔案名稱") }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = fileNameInput.trim()
                    if (name.isNotEmpty()) {
                        renameTarget = null
                        onRenameFile(target.id, name)
                    }
                }) { Text("儲存") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("取消") }
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("刪除 Python 檔案？") },
            text = { Text("確定刪除「${target.name}」？此操作無法復原。") },
            confirmButton = {
                TextButton(onClick = {
                    deleteTarget = null
                    onDeleteFile(target.id)
                }) { Text("刪除") }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("取消") }
            }
        )
    }
}
