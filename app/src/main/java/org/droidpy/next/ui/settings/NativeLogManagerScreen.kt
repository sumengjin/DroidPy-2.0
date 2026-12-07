package org.droidpy.next.ui.settings

import android.net.Uri
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.droidpy.next.DroidPyLogStore
import org.droidpy.next.runtime.RuntimeGateway
import org.droidpy.next.ui.interaction.WorkspaceBackHandler
import org.json.JSONArray

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NativeLogManagerScreen(
    runtimeGateway: RuntimeGateway,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    WorkspaceBackHandler(onBack = onClose)
    var logDocument by remember { mutableStateOf("正在讀取日誌…") }
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var showClearConfirmation by remember { mutableStateOf(false) }

    suspend fun buildCurrentDocument(): String {
        val savedLogs = withContext(Dispatchers.IO) { DroidPyLogStore.buildDocument(context) }
        val livePayload = runCatching { runtimeGateway.logs() }.getOrNull()
        val logcat = livePayload?.optJSONArray("logcatLines") ?: JSONArray()
        return buildString {
            append(savedLogs)
            append("\n==============================\n")
            append("目前工作階段 Android Logcat\n")
            append("==============================\n")
            if (logcat.length() == 0) append("（目前沒有可讀取的 Logcat 紀錄）\n")
            for (index in 0 until logcat.length()) {
                append(DroidPyLogStore.redactForExport(logcat.optString(index))).append('\n')
            }
        }
    }

    suspend fun refreshLogs() {
        logDocument = buildCurrentDocument()
    }

    LaunchedEffect(Unit) {
        runCatching { refreshLogs() }
            .onFailure { logDocument = "讀取日誌失敗：${it.message ?: "未知錯誤"}" }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { destination: Uri? ->
        if (destination != null) {
            busy = true
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val document = buildCurrentDocument()
                        context.contentResolver.openOutputStream(destination, "w")?.bufferedWriter(Charsets.UTF_8)?.use {
                            it.write(document)
                        } ?: error("無法建立日誌文件")
                    }
                    message = "日誌文件已匯出，可以附加到 GitHub Issues。"
                    refreshLogs()
                } catch (error: Exception) {
                    message = "匯出失敗：${error.message ?: "未知錯誤"}"
                } finally {
                    busy = false
                }
            }
        }
    }

    val issueReportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { destination: Uri? ->
        if (destination != null) {
            busy = true
            scope.launch {
                try {
                    withContext(Dispatchers.IO) {
                        val document = buildCurrentDocument()
                        context.contentResolver.openOutputStream(destination, "w")?.bufferedWriter(Charsets.UTF_8)?.use {
                            it.write(document)
                        } ?: error("無法建立日誌文件")
                    }
                    message = "日誌已保存。請在 GitHub 新問題頁面手動附加剛才保存的 TXT，再檢查內容並提交。"
                    refreshLogs()
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/sumengjin/DroidPy-2.0/issues/new/choose"))
                    )
                } catch (error: Exception) {
                    message = "準備回報失敗：\${error.message ?: "未知錯誤"}"
                } finally {
                    busy = false
                }
            }
        }
    }

    fun openIssueChooser() {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/sumengjin/DroidPy-2.0/issues/new/choose"))
            )
        }.onFailure { message = "無法開啟 GitHub Issues：\${it.message ?: "未知錯誤"}" }
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(
            Modifier.fillMaxSize().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TopAppBar(title = { Text("日誌管理") })
            Text(
                "日誌只保存在本機。匯出前可先檢查內容，再自行附加到 GitHub Issues；DroidPy 不會自動上傳。",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                "自動保留最近 7 個工作階段，最多約 2 MB；超過 7 天的舊日誌會自動清理。閃退報告也會一併納入匯出。",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodySmall
            )
            Text(
                "日誌預覽",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Surface(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                shape = MaterialTheme.shapes.medium
            ) {
                androidx.compose.foundation.text.selection.SelectionContainer {
                    Text(
                        logDocument.takeLast(60000),
                        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
            if (message.isNotBlank()) {
                Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    modifier = Modifier.weight(1f),
                    enabled = !busy,
                    onClick = {
                        scope.launch {
                            busy = true
                            try {
                                refreshLogs()
                                message = "日誌已更新。"
                            } catch (error: Exception) {
                                message = "讀取失敗：${error.message ?: "未知錯誤"}"
                            } finally {
                                busy = false
                            }
                        }
                    }
                ) { Text("重新整理") }
                TextButton(
                    modifier = Modifier.weight(1f),
                    enabled = !busy,
                    onClick = {
                        exportLauncher.launch(
                            "DroidPy-Logs-${java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US).format(java.util.Date())}.txt"
                        )
                    }
                ) { Text("匯出 TXT") }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    modifier = Modifier.weight(1f),
                    enabled = !busy,
                    onClick = {
                        issueReportLauncher.launch(
                            "DroidPy-Report-${java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US).format(java.util.Date())}.txt"
                        )
                    }
                ) { Text("準備日誌並回報") }
                TextButton(
                    modifier = Modifier.weight(1f),
                    enabled = !busy,
                    onClick = { openIssueChooser() }
                ) { Text("只提交問題") }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    modifier = Modifier.weight(1f),
                    enabled = !busy,
                    onClick = { showClearConfirmation = true }
                ) { Text("清除日誌") }
                TextButton(
                    modifier = Modifier.weight(1f),
                    enabled = !busy,
                    onClick = onClose
                ) { Text("關閉") }
            }
        }
    }

    if (showClearConfirmation) {
        AlertDialog(
            onDismissRequest = { showClearConfirmation = false },
            title = { Text("清除所有診斷日誌？") },
            text = {
                Text("只會清除 DroidPy 的原生日誌、歷史日誌及閃退報告，不會影響 Python、已安裝套件、程式碼、備份或工作區文件。")
            },
            confirmButton = {
                TextButton(
                    enabled = !busy,
                    onClick = {
                        showClearConfirmation = false
                        scope.launch {
                            busy = true
                            try {
                                runtimeGateway.post("/logs/clear")
                                message = "診斷日誌已清除。"
                                refreshLogs()
                            } catch (error: Exception) {
                                message = "清除失敗：${error.message ?: "未知錯誤"}"
                            } finally {
                                busy = false
                            }
                        }
                    }
                ) { Text("確認清除") }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirmation = false }) { Text("取消") }
            }
        )
    }
}
