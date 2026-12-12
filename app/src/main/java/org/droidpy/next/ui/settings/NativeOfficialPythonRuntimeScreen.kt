package org.droidpy.next.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.droidpy.next.runtime.OfficialPythonRuntimeCatalog
import org.droidpy.next.runtime.PythonRuntimeSlotRegistry
import org.droidpy.next.ui.interaction.WorkspaceBackHandler
import java.io.File

@Composable
fun NativeOfficialPythonRuntimeScreen(
    filesRoot: File,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var snapshot by remember { mutableStateOf<PythonRuntimeSlotRegistry.Snapshot?>(null) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var refreshing by remember { mutableStateOf(false) }

    suspend fun refresh() {
        refreshing = true
        try {
            snapshot = withContext(Dispatchers.IO) {
                PythonRuntimeSlotRegistry(filesRoot).snapshot()
            }
            loadError = null
        } catch (error: Exception) {
            loadError = error.message ?: "無法讀取官方 Python 安裝狀態"
        } finally {
            refreshing = false
        }
    }

    LaunchedEffect(filesRoot.absolutePath) { refresh() }
    WorkspaceBackHandler(onBack = onClose)

    Surface(modifier.fillMaxSize(), color = settingsContainerColor()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text("官方 Python 安裝", style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.onSurface)
            Text(
                "官方 python.org Android ARM64 CPython。此環境與舊版 Termux Python 分開保存，原生套件由 Frostwork 在幕後建置。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("主要版本", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    Text("Python 3.14.11", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text("建議作為 DroidPy 的主要官方執行環境。", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    HorizontalDivider()
                    Text("可選版本：Python 3.15.3", style = MaterialTheme.typography.titleSmall)
                    Text("保留獨立安裝槽，不會覆蓋 3.14。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("安裝狀態", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    if (snapshot == null && loadError == null) {
                        Text("正在讀取…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else if (loadError != null) {
                        Text("讀取失敗：$loadError", color = MaterialTheme.colorScheme.error)
                    } else {
                        val current = snapshot!!
                        val active = current.activeRuntime()
                        Text(
                            active?.let { "目前預設：Python ${it.version}（安裝槽 ${it.slot.key.uppercase()}）" }
                                ?: "尚未設定官方 Python 預設版本",
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        OfficialPythonRuntimeCatalog.available().forEach { release ->
                            val installed = current.installed.firstOrNull { it.version.toString() == release.version }
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("Python ${release.version}", style = MaterialTheme.typography.bodyLarge)
                                    Text(
                                        if (release.channel == OfficialPythonRuntimeCatalog.Channel.PRIMARY) "主要版本" else "可選版本",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    installed?.let { "已登記（槽位 ${it.slot.key.uppercase()}）" } ?: "尚未安裝",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (installed != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    TextButton(enabled = !refreshing, onClick = { scope.launch { refresh() } }) {
                        Text(if (refreshing) "正在重新整理…" else "重新整理")
                    }
                }
            }
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("安裝器進度", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
                    Text("已完成：官方版本鎖定、下載來源限制、SHA-256 完整性驗證、雙版本安裝槽登記。")
                    Text("尚在建置：安全解壓、官方直譯器啟動與 SOABI 探測、JNI 執行接入及版本切換。")
                    Text(
                        "目前不會下載或修改任何 Python 環境；舊版 Termux Python 仍照常保留。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
