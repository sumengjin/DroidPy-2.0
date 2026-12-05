package org.droidpy.next.ui.settings

import android.content.res.Configuration
import org.droidpy.next.ui.interaction.WorkspaceBackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import org.droidpy.next.ui.interaction.GestureCoordinator
import org.droidpy.next.ui.interaction.GestureOwner
import org.droidpy.next.ui.interaction.GesturePolicy
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

data class NativeSettingsFileItem(val id: String, val name: String, val updatedAt: Long)

private val settingsCategories = listOf(
    "外觀與背景", "編輯器", "工作區與檔案", "Python 執行環境",
    "套件管理", "儲存空間", "關於 DroidPy"
)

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
        mutableStateOf(initialCategory.takeIf { it in settingsCategories } ?: settingsCategories.first())
    }
    var detailVisible by remember(initialCategory) { mutableStateOf(initialCategory in settingsCategories) }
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
    val swipeThreshold = with(LocalDensity.current) { GesturePolicy.NAVIGATION_SWIPE_THRESHOLD_DP.dp.toPx() }
    val systemBackEdgeWidthPx = with(LocalDensity.current) { GesturePolicy.EDGE_BACK_WIDTH_DP.dp.toPx() }
    var settingsSwipeOwned by remember { mutableStateOf(false) }
    var settingsSwipeDistance by remember { mutableStateOf(0f) }
    var settingsSwipeHandled by remember { mutableStateOf(false) }

    WorkspaceBackHandler {
        if (!isWideLayout && detailVisible) detailVisible = false else onClose()
    }

    Surface(
        modifier.fillMaxSize().pointerInput(gestureCoordinator, isWideLayout, detailVisible, category, systemBackEdgeWidthPx) {
            detectHorizontalDragGestures(
                onDragStart = { start ->
                    settingsSwipeDistance = 0f
                    settingsSwipeHandled = false
                    settingsSwipeOwned = GesturePolicy.canStartWorkspaceNavigation(start.x, size.width.toFloat(), systemBackEdgeWidthPx) &&
                        gestureCoordinator.tryAcquire(GestureOwner.SETTINGS_NAVIGATION)
                },
                onHorizontalDrag = { change, delta ->
                    if (settingsSwipeOwned &&
                        gestureCoordinator.owns(GestureOwner.SETTINGS_NAVIGATION) &&
                        !settingsSwipeHandled
                    ) {
                        settingsSwipeDistance += delta
                        if (kotlin.math.abs(settingsSwipeDistance) >= swipeThreshold) {
                            val direction = if (settingsSwipeDistance < 0f) 1 else -1
                            if (isWideLayout) {
                                val next = (settingsCategories.indexOf(category) + direction)
                                    .coerceIn(0, settingsCategories.lastIndex)
                                category = settingsCategories[next]
                            } else if (detailVisible) {
                                if (direction < 0) {
                                    val next = (settingsCategories.indexOf(category) + 1)
                                        .coerceIn(0, settingsCategories.lastIndex)
                                    category = settingsCategories[next]
                                } else {
                                    detailVisible = false
                                }
                            } else if (direction > 0) {
                                detailVisible = true
                            } else {
                                onClose()
                            }
                            settingsSwipeHandled = true
                            change.consume()
                        } else {
                            change.consume()
                        }
                    }
                },
                onDragEnd = {
                    if (settingsSwipeOwned) gestureCoordinator.release(GestureOwner.SETTINGS_NAVIGATION)
                    settingsSwipeOwned = false
                },
                onDragCancel = {
                    if (settingsSwipeOwned) gestureCoordinator.release(GestureOwner.SETTINGS_NAVIGATION)
                    settingsSwipeOwned = false
                }
            )
        },
        // Settings is an isolated native surface: workspace opacity and the 3D scene
        // must never bleed through this screen or reveal the editor/terminal beneath it.
        color = MaterialTheme.colorScheme.background.copy(alpha = 1f),
        contentColor = MaterialTheme.colorScheme.onBackground
    ) {
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    if (isWideLayout || !detailVisible) "設定" else "設定 · $category",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
            }
            BoxWithConstraints(Modifier.fillMaxSize()) {
                if (isWideLayout && maxWidth >= 720.dp) {
                    Row(Modifier.fillMaxSize()) {
                        CategoryList(category, { category = it }, Modifier.width(250.dp).fillMaxHeight())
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
                    CategoryList(category, { category = it; detailVisible = true }, Modifier.fillMaxSize())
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
private fun CategoryList(selected: String, onSelect: (String) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.verticalScroll(rememberScrollState())) {
        settingsCategories.forEach { item ->
            val active = selected == item
            Row(
                Modifier.fillMaxWidth().clickable { onSelect(item) }
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(item, Modifier.weight(1f), color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                Text(if (active) "✓" else "›", color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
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
                themes.chunked(3).forEach { group ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        group.forEach { label -> Choice(label, selectedTheme == label) { onTheme(label) } }
                    }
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(2, 4).forEach { Choice("$it 格", tabSize == it) { onTabSize(it) } }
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
    Text(value, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(top = 12.dp))
}
@Composable private fun Hint(value: String) {
    Text(value, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
@Composable private fun Choice(label: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        label,
        Modifier.clickable(onClick = onClick).padding(horizontal = 12.dp, vertical = 9.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    )
}
@Composable private fun RadioChoice(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected, onClick)
        Text(label)
    }
}
@Composable private fun ToggleRow(title: String, summary: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(title); Hint(summary) }
        Switch(checked, onChange)
    }
}
@Composable private fun Action(title: String, summary: String, onClick: () -> Unit, enabled: Boolean = true) {
    Row(Modifier.fillMaxWidth().clickable(enabled = enabled, onClick = onClick).padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, color = MaterialTheme.colorScheme.primary)
            Hint(summary)
        }
        Text("›", style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
