package org.droidpy.next

import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Separate launcher entry usable when the main workspace cannot start. */
class CrashExportActivity : ComponentActivity() {
    private val createArchive = registerForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { destination: Uri? ->
        if (destination == null) return@registerForActivityResult
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { writeArchive(destination) } }
            Toast.makeText(
                this@CrashExportActivity,
                if (result.isSuccess) "診斷日誌已匯出" else "匯出失敗：${result.exceptionOrNull()?.message ?: "未知錯誤"}",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    RescueScreen(
                        onExport = { createArchive.launch("DroidPy-Crash-Logs-${System.currentTimeMillis()}.zip") },
                        onClose = { finish() }
                    )
                }
            }
        }
    }

    private fun writeArchive(destination: Uri) {
        val archivedLogs = File(filesDir, "logs/archive").listFiles()
            ?.filter { it.isFile && it.extension.equals("log", ignoreCase = true) }
            ?.sortedBy { it.lastModified() }
            .orEmpty()
        val files = listOf(
            "DroidPy-logs/native-log-file.txt" to File(filesDir, "droidpy_native.log"),
            "DroidPy-logs/latest-crash-report.txt" to File(filesDir, "crash-reports/latest.txt")
        ) + archivedLogs.map { file ->
            "DroidPy-logs/archive/${file.name}" to file
        }
        contentResolver.openOutputStream(destination, "w")?.use { raw ->
            ZipOutputStream(raw).use { zip ->
                var included = 0
                files.forEach { (entryName, file) ->
                    if (file.isFile) {
                        zip.putNextEntry(ZipEntry(entryName))
                        val safeText = DroidPyLogStore.sanitizeForExport(file.readText(Charsets.UTF_8))
                        zip.write(safeText.toByteArray(Charsets.UTF_8))
                        zip.closeEntry()
                        included++
                    }
                }
                zip.putNextEntry(ZipEntry("DroidPy-logs/README.txt"))
                zip.write(
                    ("DroidPy offline crash diagnostics\n" +
                        "Generated: ${System.currentTimeMillis()}\n" +
                        "Included files: $included\n" +
                        "Device identifiers are intentionally omitted.\n" +
                        "If no logs are present, Android may have terminated the process before a file was written.\n")
                        .toByteArray(Charsets.UTF_8)
                )
                zip.closeEntry()
            }
        } ?: error("無法建立目的檔案")
    }
}

@Composable
private fun RescueScreen(onExport: () -> Unit, onClose: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text("DroidPy 診斷救援", style = MaterialTheme.typography.headlineSmall)
        Text("這個入口獨立於主要工作空間。即使主畫面無法啟動，也能匯出已保存的原生日誌與閃退報告。")
        Text("匯出後，把 ZIP 檔交給開發者分析即可。")
        Button(onClick = onExport, modifier = Modifier.fillMaxWidth()) { Text("匯出診斷日誌 ZIP") }
        Button(onClick = onClose, modifier = Modifier.fillMaxWidth()) { Text("關閉") }
    }
}
