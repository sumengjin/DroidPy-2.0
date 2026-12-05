package org.droidpy.next.ui.settings

import android.content.res.Configuration
import org.droidpy.next.ui.interaction.WorkspaceBackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalConfiguration
import org.droidpy.next.ui.interaction.GestureCoordinator
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class NativeSettingsFileItem(val id: String, val name: String, val updatedAt: Long)

private data class SettingsCategory(val title: String, val summary: String)

private val settingsCategories = listOf(
    SettingsCategory("外觀與背景", "主題、動態背景與工作區透明度"),
    SettingsCategory("編輯器", "字體大小、縮排與程式碼輔助"),
    SettingsCategory("工作區與檔案", "工作區檔案、終端機與共用儲存空間"),
    SettingsCategory("Python 執行環境", "Python 執行程序與環境診斷"),
    SettingsCategory("套件管理", "Termux APT 與 Python PyPI 套件"),
    SettingsCategory("儲存空間", "空間用量、暫存清理與備份"),
    SettingsCategory("關於 DroidPy", "版本資訊、更新與診斷")
)
private val settingsCategoryTitles = settingsCategories.map { it.title }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NativeSettingsHub(
    initialCategory: String = "外觀與背景",
    themeOptions: List<String>, selectedTheme: String, onThemeChange: (String) -> Unit,
    sceneOptions: List<String>, selectedScene: String, onSceneChange: (String) -> Unit,
    opacity: Float, onOpacityChange: (Float) -> Unit,
    editorFontSize: Int, onEditorFontSizeChange: (Int) -> Unit,
    editorTabSize: Int, onEditorTabSizeChange: (Int) -> Unit,
    editorSymbolBar: Boolean, onEditorSymbolBarChange: (Boolean) -> Unit,
    runtimeStatus: String, versionName: String, bridgePort: Int,
    files: List<NativeSettingsFileItem>, activeFileId: String?,
    onSelectFile: (String) -> Unit, onCreateFile: (String) -> Unit,
    onRenameFile: (String, String) -> Unit, onDeleteFile: (String) -> Unit,
    onOpenTerminal: () -> Unit, onOpenPackageManager: () -> Unit,
    onOpenPythonEnvironment: () -> Unit, onOpenStorageManager: () -> Unit,
    storageCleanupBusy: Boolean, storageCleanupMessage: String,
    onCleanupStorage: () -> Unit,
    onOpenAbout: () -> Unit, onClose: () -> Unit,
    gestureCoordinator: GestureCoordinator,
    modifier: Modifier = Modifier
) {
    var category by remember(initialCategory) {
        mutableStateOf(initialCategory.takeIf { it in settingsCategoryTitles } ?: settingsCategoryTitles.first())
    }
    // Phones and portrait tablets enter the category index first.
    var detailVisible by remember(initialCategory) { mutableStateOf(false) }
    var createDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<NativeSettingsFileItem?>(null) }
    var deleteTarget by remember { mutableStateOf<NativeSettingsFileItem?>(null) }
    var fileName by remember { mutableStateOf("") }
    val configuration = LocalConfiguration.current
    val isTablet = configuration.smallestScreenWidthDp >= 600
    // Only a landscape tablet gets the persistent two-pane settings layout.
    // Phones and tablet portrait use the focused, single-column navigation.
    val isWideLayout = isTablet &&
        configuration.orientation == Configuration.ORIENTATION_LANDSCAPE &&
        configuration.screenWidthDp >= 720

    WorkspaceBackHandler {
        if (!isWideLayout && detailVisible) detailVisible = false else onClose()
    }

    Surface(
        modifier.fillMaxSize(),
        // Settings is isolated from workspace transparency and the 3D scene.
        color = MaterialTheme.colorScheme.background.copy(alpha = 1f),
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(Modifier.fillMaxSize()) {
            TopAppBar(
                title = {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(if (!isWideLayout && detailVisible) category else "設定")
                        if (!isWideLayout && !detailVisible) {
                            Text(
                                "依 Android 原生設定習慣分類整理",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            BoxWithConstraints(Modifier.fillMaxSize()) {
                if (isWideLayout && maxWidth >= 720.dp) {
                    Row(Modifier.fillMaxSize()) {
                        CategoryList(category, { category = it }, Modifier.width(300.dp).fillMaxHeight())
                        SettingsContent(
                            category, themeOptions, selectedTheme, onThemeChange,
                            sceneOptions, selectedScene, onSceneChange, opacity, onOpacityChange,
                            editorFontSize, onEditorFontSizeChange, editorTabSize, onEditorTabSizeChange,
                            editorSymbolBar, onEditorSymbolBarChange, runtimeStatus, versionName, bridgePort,
                            files, activeFileId, onSelectFile,
                            { fileName = ""; createDialog = true },
                            { item -> renameTarget = item; fileName = item.name.removeSuffix(".py") },
                            { deleteTarget = it }, onOpenTerminal, onOpenPackageManager,
                            onOpenPythonEnvironment, onOpenStorageManager,
                            storageCleanupBusy, storageCleanupMessage, onCleanupStorage, onOpenAbout,
                            Modifier.weight(1f).fillMaxHeight().padding(horizontal = 24.dp, vertical = 16.dp)
                        )
                    }
                } else if (!detailVisible) {
                    CategoryList(null, { category = it; detailVisible = true }, Modifier.fillMaxSize())
                } else {
                    Column(Modifier.fillMaxSize()) {
                        SettingsContent(
                            category, themeOptions, selectedTheme, onThemeChange,
                            sceneOptions, selectedScene, onSceneChange, opacity, onOpacityChange,
                            editorFontSize, onEditorFontSizeChange, editorTabSize, onEditorTabSizeChange,
                            editorSymbolBar, onEditorSymbolBarChange, runtimeStatus, versionName, bridgePort,
                            files, activeFileId, onSelectFile,
                            { fileName = ""; createDialog = true },
                            { item -> renameTarget = item; fileName = item.name.removeSuffix(".py") },
                            { deleteTarget = it }, onOpenTerminal, onOpenPackageManager,
                            onOpenPythonEnvironment, onOpenStorageManager,
                            storageCleanupBusy, storageCleanupMessage, onCleanupStorage, onOpenAbout,
                            Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)
                        )
                    }
                }
            }
        }
    }

    if (createDialog) AlertDialog(
        onDismissRequest = { createDialog = false },
        title = { Text("新增 Python 檔案") },
        text = { OutlinedTextField(fileName, { fileName = it }, singleLine = true, label = { Text("檔案名稱") }, placeholder = { Text("例如：tools") }) },
        confirmButton = { TextButton(onClick = { val name = fileName.trim(); if (name.isNotEmpty()) { createDialog = false; onCreateFile(name) } }) { Text("建立") } },
        dismissButton = { TextButton(onClick = { createDialog = false }) { Text("取消") } }
    )
    renameTarget?.let { target -> AlertDialog(
        onDismissRequest = { renameTarget = null },
        title = { Text("重新命名 Python 檔案") },
        text = { OutlinedTextField(fileName, { fileName = it }, singleLine = true, label = { Text("新檔案名稱") }) },
        confirmButton = { TextButton(onClick = { val name = fileName.trim(); if (name.isNotEmpty()) { renameTarget = null; onRenameFile(target.id, name) } }) { Text("儲存") } },
        dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("取消") } }
    ) }
    deleteTarget?.let { target -> AlertDialog(
        onDismissRequest = { deleteTarget = null },
        title = { Text("刪除 Python 檔案？") },
        text = { Text("確定刪除「${target.name}」？此操作無法復原。") },
        confirmButton = { TextButton(onClick = { deleteTarget = null; onDeleteFile(target.id) }) { Text("刪除") } },
        dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("取消") } }
    ) }
}

@Composable
private fun CategoryList(selected: String?, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.verticalScroll(rememberScrollState())) {
        settingsCategories.forEach { item ->
            val active = selected == item.title
            Surface(
                color = if (active) MaterialTheme.colorScheme.secondaryContainer
                    else MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth().clickable { onSelect(item.title) }
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            item.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = if (active) MaterialTheme.colorScheme.onSecondaryContainer
                                else MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            item.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(if (active) "✓" else "›", style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            HorizontalDivider(
                Modifier.padding(start = 20.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
            )
        }
    }
}

@Composable
private fun SettingsContent(
    category: String,
    themes: List<String>, selectedTheme: String, onTheme: (String) -> Unit,
    scenes: List<String>, selectedScene: String, onScene: (String) -> Unit,
    opacity: Float, onOpacity: (Float) -> Unit,
    fontSize: Int, onFontSize: (Int) -> Unit, tabSize: Int, onTabSize: (Int) -> Unit,
    symbolBar: Boolean, onSymbolBar: (Boolean) -> Unit,
    runtimeStatus: String, version: String, bridgePort: Int,
    files: List<NativeSettingsFileItem>, activeFileId: String?,
    onSelectFile: (String) -> Unit, onCreateFile: () -> Unit,
    onRenameFile: (NativeSettingsFileItem) -> Unit, onDeleteFile: (NativeSettingsFileItem) -> Unit,
    onTerminal: () -> Unit, onPackages: () -> Unit, onPython: () -> Unit,
    onStorage: () -> Unit, storageCleanupBusy: Boolean, storageCleanupMessage: String,
    onCleanupStorage: () -> Unit, onAbout: () -> Unit, modifier: Modifier = Modifier
) {
    Column(modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        when (category) {
            "外觀與背景" -> {
                Section("介面主題")
                themes.forEach { label ->
                    RadioChoice(label, selectedTheme == label) { onTheme(label) }
                }
                Section("動態背景")
                scenes.forEach { label -> RadioChoice(label, selectedScene == label) { onScene(label) } }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Section("工作區透明度")
                    Spacer(Modifier.weight(1f))
                    Text(
                        "${opacity.toInt()}%",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 12.dp),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(opacity, onOpacity, valueRange = 0f..100f)
                Hint("調整編輯器與終端機表面的透光程度，讓動態背景保持可見。")
            }
            "編輯器" -> {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Section("字體大小")
                    Spacer(Modifier.weight(1f))
                    Text(
                        "${fontSize} sp",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 12.dp),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(fontSize.toFloat(), { onFontSize(it.toInt().coerceIn(11, 22)) }, valueRange = 11f..22f, steps = 10)
                Section("縮排空格")
                listOf(2, 4).forEach { size ->
                    RadioChoice("$size 格", tabSize == size) { onTabSize(size) }
                }
                ToggleRow("符號快捷列", "顯示常用 Python 符號選擇列；不是 Android 輸入法開關。", symbolBar, onSymbolBar)
            }
            "工作區與檔案" -> {
                Section("目前工作區")
                Hint("管理工作區中的 Python 檔案。切換檔案前會先保存編輯內容；最後一個檔案受到保護。")
                Action("開啟終端機", "直接使用工作區的原生終端機", onTerminal)
                Action("外部資料夾與檔案管理", "瀏覽工作區及可存取的共用儲存空間", onStorage)
                Action("新增 Python 檔案", "建立新的 .py 檔案", onCreateFile)
                files.forEach { file ->
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(file.name, color = if (file.id == activeFileId) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                            if (file.id == activeFileId) Hint("目前開啟")
                        }
                        TextButton(onClick = { onSelectFile(file.id) }) { Text(if (file.id == activeFileId) "目前" else "開啟") }
                        TextButton(onClick = { onRenameFile(file) }) { Text("改名") }
                        TextButton(onClick = { onDeleteFile(file) }) { Text("刪除") }
                    }
                }
            }
            "Python 執行環境" -> {
                Section("Termux 原生執行環境")
                Hint(runtimeStatus)
                Action("Python 環境診斷", "檢查 Python、pip 與執行環境狀態", onPython)
                Action("開啟終端機", "直接執行 pkg、python 與系統命令", onTerminal)
            }
            "套件管理" -> {
                Section("套件來源與管理")
                Hint("使用 Termux 官方 ARM64 套件庫與 PyPI。套件安裝、升級、降級及解除安裝由同一套管理流程處理。")
                Action("開啟套件管理器", "搜尋、安裝及管理 Python 套件", onPackages)
            }
            "儲存空間" -> {
                Section("儲存空間管理")
                Hint("查看工作區與執行環境的空間使用情況。暫存檔、建置殘留與 wheel 快取應分開管理，避免誤刪已安裝套件。")
                Action("清理暫存與快取", "回收 pip／PyPI、APT、建置暫存及應用程式快取；保留已安裝套件、程式碼與備份", onCleanupStorage, enabled = !storageCleanupBusy)
                if (storageCleanupBusy) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Hint("正在掃描並清理可安全回收的檔案…")
                }
                if (storageCleanupMessage.isNotBlank()) Hint(storageCleanupMessage)
                Action("開啟儲存空間管理器", "檢視空間用量、工作區檔案與備份", onStorage)
            }
            else -> {
                Section("DroidPy")
                Hint("版本：$version")
                Hint("原生橋接連接埠：$bridgePort")
                Hint("Android 原生 Kotlin／Jetpack Compose 工作區，內嵌 Termux ARM64 Python 執行環境。")
                Action("版本資訊與更新", "查看版本、更新與診斷資訊", onAbout)
            }
        }
        Spacer(Modifier.height(12.dp))
    }
}

@Composable private fun Section(value: String) {
    Text(
        value,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.primary,
        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
        modifier = Modifier.padding(top = 12.dp)
    )
}
@Composable private fun Hint(value: String) {
    Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
@Composable private fun RadioChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 10.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            label,
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (selected) androidx.compose.ui.text.font.FontWeight.SemiBold else androidx.compose.ui.text.font.FontWeight.Normal
        )
        RadioButton(selected = selected, onClick = null)
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f))
}
@Composable private fun ToggleRow(title: String, summary: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(title); Hint(summary) }
        Switch(checked = checked, onCheckedChange = null)
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
}
@Composable private fun Action(title: String, summary: String, onClick: () -> Unit, enabled: Boolean = true) {
    Row(Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = MaterialTheme.colorScheme.primary)
            Hint(summary)
        }
        Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
}
