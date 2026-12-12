package org.droidpy.next.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import org.droidpy.next.ui.interaction.WorkspaceBackHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.droidpy.next.data.projects.NativeCodeProject
import org.droidpy.next.data.projects.NativeCodeProjectRepository
import org.droidpy.next.data.projects.NativeCodeProjectTemplates
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

private data class NativeProjectCommandResult(val output: String, val exitCode: Int)

private suspend fun runNativeProjectCommand(
    endpoint: String,
    token: String,
    command: String,
    onOutput: (String) -> Unit
): NativeProjectCommandResult = withContext(Dispatchers.IO) {
    val connection = (URL(endpoint.trimEnd('/') + "/shell-stream").openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = 10000
        readTimeout = 900000
        setRequestProperty("X-DroidPy-Token", token)
        setRequestProperty("Content-Type", "application/json; charset=utf-8")
        doOutput = true
    }
    val collected = StringBuilder()
    var exitCode = 1
    var receivedDone = false
    try {
        connection.outputStream.use {
            it.write(JSONObject().put("command", command).toString().toByteArray(Charsets.UTF_8))
        }
        val code = connection.responseCode
        if (code !in 200..299) {
            val detail = connection.errorStream?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }.orEmpty()
            error("Bridge HTTP $code: ${detail.ifBlank { "請求失敗" }}")
        }
        connection.inputStream.bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.forEach { line ->
                if (line.isBlank()) return@forEach
                val event = runCatching { JSONObject(line) }.getOrNull() ?: return@forEach
                when (event.optString("type")) {
                    "stdout", "stderr" -> {
                        val chunk = event.optString("data")
                        if (chunk.isNotEmpty()) {
                            collected.append(chunk)
                            withContext(Dispatchers.Main) { onOutput(collected.toString()) }
                        }
                    }
                    "done" -> {
                        exitCode = event.optInt("exitCode", 1)
                        receivedDone = true
                    }
                }
            }
        }
        if (!receivedDone) error("編譯工作中斷，未收到完成狀態。")
        NativeProjectCommandResult(collected.toString(), exitCode)
    } finally {
        connection.disconnect()
    }
}

private suspend fun requestNativeProjectStop(endpoint: String, token: String) = withContext(Dispatchers.IO) {
    val connection = (URL(endpoint.trimEnd('/') + "/stop").openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = 10000
        readTimeout = 15000
        setRequestProperty("X-DroidPy-Token", token)
        setRequestProperty("Content-Type", "application/json; charset=utf-8")
        doOutput = true
    }
    try {
        connection.outputStream.use { it.write("{}".toByteArray(Charsets.UTF_8)) }
        val code = connection.responseCode
        val raw = (if (code in 200..299) connection.inputStream else connection.errorStream)
            ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
        if (code !in 200..299) error("停止要求失敗（HTTP " + code + "）：" + raw)
        raw
    } finally {
        connection.disconnect()
    }
}

@Composable
fun NativeCodeProjectsScreen(
    projectsDirectory: File,
    endpoint: String,
    token: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val repository = remember(projectsDirectory) { NativeCodeProjectRepository(projectsDirectory) }
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var refreshKey by remember { mutableIntStateOf(0) }
    var projects by remember { mutableStateOf<List<NativeCodeProject>>(emptyList()) }
    var selectedProjectName by remember { mutableStateOf<String?>(null) }
    var projectFiles by remember { mutableStateOf<List<String>>(emptyList()) }
    var selectedFile by remember { mutableStateOf<String?>(null) }
    var editorContent by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(true) }
    var busy by remember { mutableStateOf(false) }
    var stopRequested by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var newProjectName by remember { mutableStateOf("") }
    var newTemplateId by remember { mutableStateOf(NativeCodeProjectTemplates.all.first().id) }
    var showOutputDialog by remember { mutableStateOf(false) }
    var commandOutput by remember { mutableStateOf("") }

    val selectedProject = projects.firstOrNull { it.name == selectedProjectName }
    val selectedTemplate = selectedProject?.let { NativeCodeProjectTemplates.find(it.templateId) }

    fun requestStop() {
        if (!busy || stopRequested) return
        stopRequested = true
        status = "正在送出停止要求…"
        scope.launch {
            try {
                requestNativeProjectStop(endpoint, token)
                status = "已送出停止要求，等待程序結束…"
            } catch (error: Exception) {
                stopRequested = false
                status = "停止失敗：" + (error.message ?: "未知錯誤")
            }
        }
    }

    WorkspaceBackHandler(enabled = selectedProjectName != null) {
        if (busy) {
            requestStop()
        } else {
            selectedProjectName = null
            selectedFile = null
            status = null
        }
    }

    LaunchedEffect(refreshKey) {
        loading = true
        projects = withContext(Dispatchers.IO) { repository.listProjects() }
        loading = false
        if (selectedProjectName != null && projects.none { it.name == selectedProjectName }) {
            selectedProjectName = null
        }
    }

    LaunchedEffect(selectedProjectName, refreshKey) {
        val name = selectedProjectName
        projectFiles = if (name == null) emptyList() else withContext(Dispatchers.IO) {
            repository.listFiles(name).filter { path ->
                val lower = path.lowercase()
                !lower.startsWith("build/") && !lower.startsWith("target/") &&
                    !lower.startsWith(".git/") &&
                    listOf(".cpp", ".cc", ".c", ".h", ".hpp", ".rs", ".toml", ".cmake", ".txt", ".md", ".json").any(lower::endsWith)
            }
        }
        if (selectedFile !in projectFiles) {
            selectedFile = projectFiles.firstOrNull { it == "src/main.cpp" || it == "src/main.rs" }
                ?: projectFiles.firstOrNull()
        }
    }

    LaunchedEffect(selectedProjectName, selectedFile, refreshKey) {
        val name = selectedProjectName
        val path = selectedFile
        editorContent = if (name == null || path == null) "" else {
            withContext(Dispatchers.IO) { repository.readFile(name, path).orEmpty() }
        }
    }

    fun runCommand(label: String, command: String) {
        val project = selectedProject ?: return
        if (busy) return
        val quotedDirectory = project.directory.absolutePath.replace("'", "'\\''")
        val scopedCommand = "cd '$quotedDirectory' && $command"
        busy = true
        stopRequested = false
        status = "$label 正在執行…"
        commandOutput = ""
        showOutputDialog = true
        scope.launch {
            try {
                val result = runNativeProjectCommand(endpoint, token, scopedCommand) { commandOutput = it }
                status = if (result.exitCode == 0) "$label 完成" else "$label 失敗（代碼 ${result.exitCode}）"
                commandOutput = result.output + "\n\n$label 結束，代碼：${result.exitCode}"
            } catch (error: Exception) {
                status = "$label 失敗"
                commandOutput = (commandOutput + "\n\n" + (error.message ?: "未知錯誤")).trim()
            } finally {
                busy = false
                stopRequested = false
                showOutputDialog = true
            }
        }
    }

    Surface(modifier.fillMaxSize(), color = settingsContainerColor(), contentColor = MaterialTheme.colorScheme.onSurface) {
        Column(Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = {
                        if (selectedProjectName != null) {
                            selectedProjectName = null
                            selectedFile = null
                            status = null
                        } else onClose()
                    },
                    enabled = !busy
                ) { Text(if (selectedProjectName != null) "返回" else "關閉") }
                Column(Modifier.weight(1f)) {
                    Text(if (selectedProject == null) "C++／Rust 原生專案" else selectedProject.name, style = MaterialTheme.typography.titleLarge)
                    Text("獨立專案目錄，不會混入 Python 工作區", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                if (selectedProject == null) {
                    TextButton(onClick = { newProjectName = ""; showCreateDialog = true }, enabled = !busy) {
                        Text("新增專案")
                    }
                }
            }

            if (selectedProject == null) {
                if (loading) {
                    Text("正在載入專案…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else if (projects.isEmpty()) {
                    Text("尚無原生專案。可以先建立 C++ 或 Rust 控制台專案。", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        projects.forEach { project ->
                            val template = NativeCodeProjectTemplates.find(project.templateId)
                            Card(
                                modifier = Modifier.fillMaxWidth().clickable {
                                    selectedProjectName = project.name
                                    status = null
                                }
                            ) {
                                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(project.name, style = MaterialTheme.typography.titleMedium)
                                    Text(template?.displayName ?: project.language.id, style = MaterialTheme.typography.bodyMedium)
                                    Text("${repository.listFiles(project.name).size} 個專案檔案", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
                Text("工具鏈可按需安裝；C++ 使用 CMake／Ninja，Rust 使用 Cargo。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    projectFiles.forEach { path ->
                        TextButton(onClick = { selectedFile = path }, enabled = !busy) {
                            Text(if (path == selectedFile) "• $path" else path)
                        }
                    }
                }
                if (selectedFile == null) {
                    Text("沒有可編輯的文字原始碼檔案。", color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    OutlinedTextField(
                        value = editorContent,
                        onValueChange = { editorContent = it },
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        label = { Text(selectedFile ?: "程式碼") },
                        minLines = 8,
                        maxLines = 28,
                        enabled = !busy
                    )
                }
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (busy) {
                        TextButton(onClick = ::requestStop, enabled = !stopRequested) { Text(if (stopRequested) "正在停止…" else "停止") }
                    }
                    TextButton(
                        onClick = {
                            val projectName = selectedProject.name
                            val path = selectedFile
                            if (path != null && !busy) {
                                busy = true
                                scope.launch {
                                    val saved = withContext(Dispatchers.IO) {
                                        repository.writeFile(projectName, path, editorContent)
                                    }
                                    status = if (saved) "已儲存 $path" else "儲存失敗，原始檔案未確認寫入"
                                    busy = false
                                    if (saved) refreshKey++
                                }
                            }
                        },
                        enabled = selectedFile != null && !busy
                    ) { Text("儲存檔案") }
                    TextButton(
                        onClick = {
                            val template = selectedTemplate
                            if (template != null) {
                                val packages = template.requiredPackages.joinToString(" ")
                                runCommand("安裝工具鏈", "pkg update -y && pkg install -y $packages")
                            }
                        },
                        enabled = !busy
                    ) { Text("安裝工具鏈") }
                    TextButton(
                        onClick = {
                            selectedTemplate?.let { runCommand("編譯", it.buildCommand(selectedProject.name)) }
                        },
                        enabled = !busy
                    ) { Text("編譯") }
                    TextButton(
                        onClick = {
                            selectedTemplate?.let { runCommand("執行", it.runCommand(selectedProject.name)) }
                        },
                        enabled = !busy
                    ) { Text("執行") }
                }
                status?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
    }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { if (!busy) showCreateDialog = false },
            title = { Text("建立原生專案") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newProjectName,
                        onValueChange = { newProjectName = it },
                        label = { Text("專案名稱（英文、數字、底線）") },
                        singleLine = true
                    )
                    NativeCodeProjectTemplates.all.forEach { template ->
                        Row(
                            Modifier.fillMaxWidth().clickable { newTemplateId = template.id },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = newTemplateId == template.id, onClick = { newTemplateId = template.id })
                            Column {
                                Text(template.displayName)
                                Text(template.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(enabled = !busy && newProjectName.isNotBlank(), onClick = {
                    if (busy) return@TextButton
                    busy = true
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            repository.createProject(newProjectName, newTemplateId, System.currentTimeMillis())
                        }
                        when (result) {
                            is NativeCodeProjectRepository.CreateResult.Created -> {
                                selectedProjectName = result.project.name
                                selectedFile = null
                                status = "專案已建立"
                                refreshKey++
                                showCreateDialog = false
                            }
                            NativeCodeProjectRepository.CreateResult.InvalidName -> status = "專案名稱格式不正確"
                            NativeCodeProjectRepository.CreateResult.AlreadyExists -> status = "同名專案已存在"
                            NativeCodeProjectRepository.CreateResult.UnknownTemplate -> status = "找不到所選範本"
                            is NativeCodeProjectRepository.CreateResult.Failed -> status = "建立失敗：${result.reason}"
                        }
                        busy = false
                    }
                }) { Text("建立") }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }, enabled = !busy) { Text("取消") }
            }
        )
    }

    if (showOutputDialog) {
        AlertDialog(
            onDismissRequest = { showOutputDialog = false },
            title = { Text("原生專案執行結果") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(commandOutput.ifBlank { "沒有輸出" }, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = { clipboard.setText(AnnotatedString(commandOutput)) }) { Text("複製輸出") }
            },
            dismissButton = {
                TextButton(onClick = { showOutputDialog = false }) { Text("關閉") }
            }
        )
    }
}
