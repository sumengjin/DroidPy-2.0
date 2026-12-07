package org.droidpy.next.ui.settings

import org.droidpy.next.ui.interaction.WorkspaceBackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.TextButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

data class NativeUpdaterDownloadState(
    val status: String = "",
    val progress: Int = 0,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val fileName: String = "",
    val message: String = ""
)

@Composable
fun NativeUpdaterScreen(
    currentVersion: String,
    isBetaBuild: Boolean,
    downloadState: NativeUpdaterDownloadState,
    onDownloadApk: (url: String, fileName: String, sha256: String?, sizeBytes: Long) -> Unit,
    onClose: () -> Unit,
    locale: String,
    onInstallDownloaded: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val zh = locale.startsWith("zh")
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var checkError by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<NativeUpdateCheckResult?>(null) }
    WorkspaceBackHandler(onBack = onClose)

    Surface(modifier.fillMaxSize(), color = settingsContainerColor()) {
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(if (zh) "應用程式更新" else "App updates", style = MaterialTheme.typography.titleLarge)
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = settingsContainerColor(),
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            ) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (zh) "目前版本" else "Installed version", style = MaterialTheme.typography.labelLarge)
                    Text(currentVersion, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        if (zh) "更新來源與下載端點由程式安全管理，不會顯示在此頁面。" else "Update sources and download endpoints are managed internally and are not shown here.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }

            TextButton(
                onClick = {
                    checking = true
                    checkError = ""
                    result = null
                    scope.launch {
                        try {
                            result = NativeUpdaterRepository.checkForUpdates(currentVersion, includePrerelease = isBetaBuild)
                        } catch (error: Exception) {
                            checkError = error.message ?: if (zh) "無法檢查更新" else "Unable to check for updates"
                        } finally {
                            checking = false
                        }
                    }
                },
                enabled = !checking,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(if (checking) { if (zh) "正在檢查…" else "Checking…" } else { if (zh) "檢查更新" else "Check for updates" })
            }

            if (checkError.isNotBlank()) {
                Text(checkError, color = MaterialTheme.colorScheme.error)
            }

            result?.let { checked ->
                Card(
                colors = CardDefaults.cardColors(
                    containerColor = settingsContainerColor(),
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            when {
                                checked.latest == null -> if (zh) { if (isBetaBuild) "目前沒有可用的測試版資訊" else "目前沒有可用的正式版本資訊" } else { if (isBetaBuild) "No Beta release information is available" else "No stable release information is available" }
                                checked.hasUpdate -> if (zh) "發現新版本" else "Update available"
                                else -> if (zh) "已是最新版本" else "You're up to date"
                            },
                            style = MaterialTheme.typography.titleMedium
                        )
                        checked.latest?.let { release ->
                            Text((if (zh) "最新版本：" else "Latest version: ") + release.version)
                            if (release.publishedAt.isNotBlank()) {
                                Text((if (zh) "發布日期：" else "Published: ") + release.publishedAt.take(10), style = MaterialTheme.typography.bodySmall)
                            }
                            if (release.notes.isNotBlank()) {
                                Text(release.notes, style = MaterialTheme.typography.bodySmall)
                            }
                            if (checked.hasUpdate && isBetaBuild && !release.prerelease) {
                                Text(
                                    if (zh) "目前是獨立測試版，不能直接安裝正式版 APK；正式版與測試版套件彼此隔離。" else "This is an isolated Beta build. A stable APK cannot replace it because the app package IDs are intentionally separate.",
                                    color = MaterialTheme.colorScheme.error
                                )
                            } else if (checked.hasUpdate) {
                                val asset = release.asset
                                if (asset == null) {
                                    Text(
                                        if (zh) "此版本沒有可用的 ARM64 APK，已停用下載。" else "No compatible ARM64 APK is available for this release.",
                                        color = MaterialTheme.colorScheme.error
                                    )
                                } else {
                                    Text(asset.name, style = MaterialTheme.typography.bodySmall)
                                    TextButton(
                                        onClick = { onDownloadApk(asset.downloadUrl, asset.name, asset.sha256, asset.sizeBytes) },
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(if (zh) "下載並安裝更新" else "Download and install")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (downloadState.status.isNotBlank()) {
                Card(
                colors = CardDefaults.cardColors(
                    containerColor = settingsContainerColor(),
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            when (downloadState.status) {
                                "downloading" -> if (zh) "正在下載 APK" else "Downloading APK"
                                "installing" -> if (zh) "驗證完成，正在開啟系統安裝器" else "Verified; opening Android installer"
                                "error" -> if (zh) "更新失敗" else "Update failed"
                                else -> downloadState.status
                            },
                            style = MaterialTheme.typography.titleMedium
                        )
                        if (downloadState.status == "downloading") {
                            if (downloadState.progress >= 0) {
                                LinearProgressIndicator(
                                    progress = downloadState.progress.coerceIn(0, 100) / 100f,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Text("${downloadState.progress.coerceIn(0, 100)}%")
                            } else {
                                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                            }
                        }
                        if (downloadState.message.isNotBlank()) {
                            Text(downloadState.message, color = if (downloadState.status == "error") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (downloadState.status == "permission") {
                            TextButton(onClick = onInstallDownloaded, modifier = Modifier.fillMaxWidth()) {
                                Text(if (zh) "繼續安裝" else "Continue installation")
                            }
                        }
                    }
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = androidx.compose.foundation.layout.Arrangement.End) {
                TextButton(onClick = onClose) { Text(if (zh) "完成" else "Done") }
            }
        }
    }
}
