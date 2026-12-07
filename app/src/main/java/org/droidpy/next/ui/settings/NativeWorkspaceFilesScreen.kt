package org.droidpy.next.ui.settings

import org.droidpy.next.ui.interaction.WorkspaceBackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import org.droidpy.next.data.files.NativeWorkspaceRepository
import java.io.File

@Composable
fun NativeWorkspaceFilesScreen(
    snapshotFile: File,
    liveSnapshotJson: String?,
    liveSnapshotRevision: Long,
    selectionStatus: String?,
    onSelectFile: (String) -> Unit,
    onSnapshotChanged: (String) -> Unit,
    locale: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = NativeSettingsStrings(locale)
    var refreshKey by remember { mutableIntStateOf(0) }
    var loading by remember { mutableStateOf(true) }
    var result by remember { mutableStateOf<NativeWorkspaceRepository.LoadResult?>(null) }
    var nameDialog by remember { mutableStateOf(false) }
    var nameDialogFileId by remember { mutableStateOf<String?>(null) }
    var nameInput by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<org.droidpy.next.data.files.NativePythonFile?>(null) }
    var mutationBusy by remember { mutableStateOf(false) }
    var mutationMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val isZh = locale.startsWith("zh")

    fun performMutation(operation: (NativeWorkspaceRepository) -> NativeWorkspaceRepository.MutationResult) {
        if (mutationBusy) return
        scope.launch {
            mutationBusy = true
            mutationMessage = null
            val outcome = withContext(Dispatchers.IO) { operation(NativeWorkspaceRepository(snapshotFile)) }
            mutationBusy = false
            when (outcome) {
                is NativeWorkspaceRepository.MutationResult.Updated -> {
                    result = NativeWorkspaceRepository.LoadResult.Ready(outcome.snapshot)
                    onSnapshotChanged(outcome.rawJson)
                    refreshKey++
                }
                is NativeWorkspaceRepository.MutationResult.Rejected -> {
                    mutationMessage = when (outcome.reason) {
                        NativeWorkspaceRepository.MutationRejection.INVALID_NAME -> if (isZh) "檔名無效" else "Invalid file name"
                        NativeWorkspaceRepository.MutationRejection.DUPLICATE_NAME -> if (isZh) "已有相同名稱的檔案" else "A file with this name already exists"
                        NativeWorkspaceRepository.MutationRejection.MISSING_FILE -> if (isZh) "找不到檔案" else "File not found"
                        NativeWorkspaceRepository.MutationRejection.LAST_FILE -> if (isZh) "至少保留一個專案檔案" else "Keep at least one project file"
                    }
                }
                is NativeWorkspaceRepository.MutationResult.InvalidSnapshot -> mutationMessage = if (isZh) "工作區資料異常，為保護資料已停止操作" else "Workspace data is invalid; operation was stopped to protect your files"
                is NativeWorkspaceRepository.MutationResult.Unavailable -> mutationMessage = if (isZh) "無法保存檔案變更" else "Could not save file changes"
            }
        }
    }

    WorkspaceBackHandler(enabled = true, onBack = onClose)

    LaunchedEffect(snapshotFile.absolutePath, liveSnapshotRevision, refreshKey) {
        loading = true
        result = withContext(Dispatchers.IO) {
            val repository = NativeWorkspaceRepository(snapshotFile)
            if (liveSnapshotJson != null) repository.loadJson(liveSnapshotJson)
            else repository.load()
        }
        loading = false
    }

    Column(modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(strings.get("native_project_files"), style = MaterialTheme.typography.titleLarge)
                Text(
                    strings.get("native_project_files_summary"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = { refreshKey++ }, enabled = !loading && !mutationBusy) {
                Text(strings.get("refresh"))
            }
            TextButton(onClick = { nameInput = ""; nameDialogFileId = null; nameDialog = true }, enabled = !loading && !mutationBusy) {
                Text(if (isZh) "新增檔案" else "New file")
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

        when {
            loading -> {
                Column(
                    Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator()
                    Text(strings.get("loading"))
                }
            }
            result == null -> EmptyWorkspaceMessage(strings.get("workspace_unavailable"))
            result is NativeWorkspaceRepository.LoadResult.Missing ->
                EmptyWorkspaceMessage(strings.get("workspace_snapshot_missing"))
            result is NativeWorkspaceRepository.LoadResult.Invalid ->
                EmptyWorkspaceMessage(strings.get("workspace_snapshot_invalid"))
            result is NativeWorkspaceRepository.LoadResult.Unavailable ->
                EmptyWorkspaceMessage(strings.get("workspace_snapshot_unavailable"))
            result is NativeWorkspaceRepository.LoadResult.Ready -> {
                val snapshot = (result as NativeWorkspaceRepository.LoadResult.Ready).snapshot
                val repository = remember(snapshotFile.absolutePath) { NativeWorkspaceRepository(snapshotFile) }
                val activeFile = repository.activeFile(snapshot)
                val history = repository.historyFiles(snapshot)
                var selectedFileId by remember(snapshot.activeFileId, refreshKey) {
                    mutableStateOf(snapshot.activeFileId)
                }
                val selectedFile = snapshot.files.firstOrNull { it.id == selectedFileId }
                    ?: activeFile ?: snapshot.files.firstOrNull()
                LazyColumn(
                    Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Card(Modifier.fillMaxWidth()) {
                            Column(
                                Modifier.fillMaxWidth().padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(if (isZh) "原生專案檔案管理" else "Native project files", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                Text(
                                    strings.get("workspace_file_count").replace("%s", snapshot.files.size.toString()),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    strings.get("workspace_history_count").replace("%s", history.size.toString()),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                                Text(
                                    strings.get("workspace_active_file") + ": " + (activeFile?.name ?: strings.get("none")),
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                    if (history.isNotEmpty()) {
                        item {
                            Text(
                                strings.get("workspace_recent_files"),
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                        items(history, key = { "history-${it.id}" }) { file ->
                            WorkspaceFileRow(
                                name = file.name,
                                path = file.externalPath,
                                active = file.id == snapshot.activeFileId,
                                selected = file.id == selectedFileId,
                                onSelect = { selectedFileId = file.id },
                                onRename = { nameInput = file.name; nameDialogFileId = file.id; nameDialog = true },
                                onDelete = { deleteTarget = file },
                                strings = strings,
                                isZh = isZh
                            )
                        }
                    }
                    item {
                        Text(
                            strings.get("workspace_all_files"),
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                    items(snapshot.files, key = { "file-${it.id}" }) { file ->
                        WorkspaceFileRow(
                            name = file.name,
                            path = file.externalPath,
                            active = file.id == snapshot.activeFileId,
                            selected = file.id == selectedFileId,
                            onSelect = { selectedFileId = file.id },
                            onRename = { nameInput = file.name; nameDialogFileId = file.id; nameDialog = true },
                            onDelete = { deleteTarget = file },
                            strings = strings,
                            isZh = isZh
                        )
                    }
                    selectedFile?.let { file ->
                        item {
                            Card(Modifier.fillMaxWidth()) {
                                Column(
                                    Modifier.fillMaxWidth().padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(strings.get("workspace_preview"), style = MaterialTheme.typography.titleMedium)
                                    Text(file.name, style = MaterialTheme.typography.labelLarge)
                                    Text(
                                        file.content.ifBlank { strings.get("none") },
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 14,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    TextButton(
                                        onClick = { onSelectFile(file.id) },
                                        enabled = file.id != snapshot.activeFileId && selectionStatus != "pending",
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(strings.get("workspace_open_in_editor"))
                                    }
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.padding(bottom = 12.dp)) }
                }
            }
        }
    }

    mutationMessage?.let { message ->
        Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp))
    }

    if (nameDialog) {
        AlertDialog(
            containerColor = settingsContainerColor(),
            onDismissRequest = { if (!mutationBusy) nameDialog = false },
            title = { Text(if (nameDialogFileId == null) { if (isZh) "新增 Python 檔案" else "Create Python file" } else { if (isZh) "重新命名檔案" else "Rename file" }) },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    singleLine = true,
                    label = { Text(if (isZh) "檔案名稱" else "File name") },
                    placeholder = { Text("main.py") }
                )
            },
            confirmButton = {
                TextButton(enabled = !mutationBusy && nameInput.isNotBlank(), onClick = {
                    val targetId = nameDialogFileId
                    val nextName = nameInput.trim().let { if (it.substringAfterLast('.', "") == "") "$it.py" else it }
                    nameDialog = false
                    if (targetId == null) performMutation { it.createFile(nextName, "", System.currentTimeMillis(), liveSnapshotJson) }
                    else performMutation { it.renameFile(targetId, nextName, System.currentTimeMillis(), liveSnapshotJson) }
                }) { Text(if (isZh) "保存" else "Save") }
            },
            dismissButton = { TextButton(onClick = { nameDialog = false }, enabled = !mutationBusy) { Text(if (isZh) "取消" else "Cancel") } }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            containerColor = settingsContainerColor(),
            onDismissRequest = { if (!mutationBusy) deleteTarget = null },
            title = { Text(if (isZh) "刪除專案檔案？" else "Delete project file?") },
            text = { Text(if (isZh) "確定刪除「${target.name}」？此操作無法復原。" else "Delete “${target.name}”? This cannot be undone.") },
            confirmButton = {
                TextButton(enabled = !mutationBusy, onClick = {
                    deleteTarget = null
                    performMutation { it.deleteFile(target.id, liveSnapshotJson) }
                }) { Text(if (isZh) "刪除" else "Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }, enabled = !mutationBusy) { Text(if (isZh) "取消" else "Cancel") } }
        )
    }
}

@Composable
private fun WorkspaceFileRow(
    name: String,
    path: String?,
    active: Boolean,
    selected: Boolean,
    onSelect: () -> Unit,
    onRename: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
    strings: NativeSettingsStrings,
    isZh: Boolean = false
) {
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onSelect),
        shape = MaterialTheme.shapes.large,
        color = if (selected) MaterialTheme.colorScheme.tertiaryContainer
            else if (active) MaterialTheme.colorScheme.secondaryContainer
            else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(name, style = MaterialTheme.typography.bodyLarge)
                if (!path.isNullOrBlank()) {
                    Text(path, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (active) {
                Text(
                    strings.get("workspace_active_badge"),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            onRename?.let { action -> TextButton(onClick = action) { Text(if (isZh) "改名" else "Rename") } }
            onDelete?.let { action -> TextButton(onClick = action) { Text(if (isZh) "刪除" else "Delete", color = MaterialTheme.colorScheme.error) } }
        }
    }
}

@Composable
private fun EmptyWorkspaceMessage(message: String) {
    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
