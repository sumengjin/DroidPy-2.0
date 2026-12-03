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
    val categories = listOf("外觀與背景", "編輯器", "Python 執行環境", "專案檔案", "關於")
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
    )package org.droidpy.next.ui.settings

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
    val categories = listOf("外觀與背景", "編輯器", "Python 執行環境", "專案檔案", "關於")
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
    )package org.droidpy.next.ui.settings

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
    val categories = listOf("外觀與背景", "編輯器", "Python 執行環境", "專案檔案", "關於")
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
                                ,
        colors = FilterChipDefaults.filterChipColors(
            containerColor = Color.Transparent,
            labelColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.82f),
            selectedContainerColor = Color.Transparent,
            selectedLabelColor = MaterialTheme.colorScheme.primary
        ),
        border = null
    )package org.droidpy.next.ui.settings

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
    val categories = listOf("外觀與背景", "編輯器", "Python 執行環境", "專案檔案", "關於")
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
