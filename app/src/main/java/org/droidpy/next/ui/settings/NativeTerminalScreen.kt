package org.droidpy.next.ui.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Typeface
import android.view.KeyEvent as AndroidKeyEvent
import android.view.MotionEvent
import android.view.inputmethod.InputMethodManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.ui.viewinterop.AndroidView
import com.termux.terminal.TerminalEmulator
import com.termux.terminal.TerminalSession
import com.termux.terminal.TerminalSessionClient
import com.termux.terminal.TextStyle
import com.termux.view.TerminalView
import com.termux.view.TerminalViewClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import androidx.compose.runtime.rememberCoroutineScope
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.droidpy.next.EmbeddedTermuxBridge
import org.droidpy.next.ui.theme.DroidPySpace





private suspend fun fetchBridgeLogs(endpoint: String, token: String): String = withContext(Dispatchers.IO) {
    val connection = (URL(endpoint.trimEnd('/') + "/logs").openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 8000
        readTimeout = 15000
        setRequestProperty("X-DroidPy-Token", token)
    }
    try {
        val code = connection.responseCode
        if (code !in 200..299) error("讀取日誌失敗（HTTP $code）")
        val payload = JSONObject(connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
        val native = payload.optJSONArray("nativeLines") ?: JSONArray()
        val logcat = payload.optJSONArray("logcatLines") ?: JSONArray()
        buildString {
            append("【DroidPy 原生日誌】\n")
            for (i in 0 until native.length()) append(native.optString(i)).append('\n')
            append("\n【Android Logcat】\n")
            for (i in 0 until logcat.length()) append(logcat.optString(i)).append('\n')
        }.takeLast(80000)
    } finally {
        connection.disconnect()
    }
}


private suspend fun fetchInstalledPackageInventory(endpoint: String, token: String): String = withContext(Dispatchers.IO) {
    val connection = (URL(endpoint.trimEnd('/') + "/backup/status").openConnection() as HttpURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 10000
        readTimeout = 30000
        setRequestProperty("X-DroidPy-Token", token)
    }
    try {
        val code = connection.responseCode
        if (code !in 200..299) error("讀取套件清單失敗（HTTP $code）")
        val data = JSONObject(connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
        buildString {
            append("【目前已安裝的 Python / pip 套件】\n")
            val pip = data.optJSONArray("installedPipPackages") ?: JSONArray()
            if (pip.length() == 0) append("（沒有可讀取的項目）\n")
            for (i in 0 until pip.length()) append("- ").append(pip.optString(i)).append('\n')
            append("\n【目前已安裝的 Termux / pkg 套件】\n")
            val pkg = data.optJSONArray("installedPkgPackages") ?: JSONArray()
            if (pkg.length() == 0) append("（沒有可讀取的項目）\n")
            for (i in 0 until pkg.length()) append("- ").append(pkg.optString(i)).append('\n')
            append("\n【備份中但目前缺少的 Python 套件】\n")
            val missingPip = data.optJSONArray("missingPipPackages") ?: JSONArray()
            for (i in 0 until missingPip.length()) append("- ").append(missingPip.optString(i)).append('\n')
            append("\n【備份中但目前缺少的 Termux 套件】\n")
            val missingPkg = data.optJSONArray("missingPkgPackages") ?: JSONArray()
            for (i in 0 until missingPkg.length()) append("- ").append(missingPkg.optString(i)).append('\n')
            append("\nInventory complete: pip=").append(data.optBoolean("pipInventoryComplete"))
                .append(", pkg=").append(data.optBoolean("pkgInventoryComplete")).append('\n')
        }
    } finally {
        connection.disconnect()
    }
}


private fun redactDiagnosticText(value: String): String {
    val sensitive = Regex("(?i)(authorization|cookie|set-cookie|access[_-]?token|refresh[_-]?token|api[_-]?key|password|passwd|secret)(\\s*[:=]\\s*)([^\\s,;]+)")
    return value.lineSequence().joinToString("\n") { line ->
        sensitive.replace(line) { match -> match.groupValues[1] + match.groupValues[2] + "[REDACTED]" }
    }
}

private suspend fun writeDiagnosticArchive(
    context: Context,
    destination: android.net.Uri,
    endpoint: String,
    token: String
) = withContext(Dispatchers.IO) {
    val liveLogs = fetchBridgeLogs(endpoint, token)
    val packageInventory = fetchInstalledPackageInventory(endpoint, token)
    val nativeLog = File(context.filesDir, "droidpy_native.log")
    val crashReport = File(context.filesDir, "crash-reports/latest.txt")
    val resolver = context.contentResolver
    val output = resolver.openOutputStream(destination, "w")
        ?: error("無法建立診斷檔案")
    ZipOutputStream(output.buffered()).use { zip ->
        fun addText(name: String, content: String) {
            zip.putNextEntry(ZipEntry(name))
            zip.write(redactDiagnosticText(content).toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        addText("DroidPy-logs/live-logs.txt", liveLogs)
        addText("DroidPy-logs/python-termux-package-inventory.txt", packageInventory)
        if (nativeLog.isFile) addText("DroidPy-logs/native-log-file.txt", nativeLog.readText(Charsets.UTF_8))
        if (crashReport.isFile) addText("DroidPy-logs/latest-crash-report.txt", crashReport.readText(Charsets.UTF_8))
        val metadata = "Diagnostic archive created: " +
            java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", java.util.Locale.US).format(java.util.Date()) + "\n"
        addText("DroidPy-logs/diagnostic-info.txt", metadata)
    }
}



private suspend fun saveBridgeBackup(endpoint: String, token: String): String = withContext(Dispatchers.IO) {
    val connection = (URL(endpoint.trimEnd('/') + "/backup/save").openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = 10000
        readTimeout = 90000
        setRequestProperty("X-DroidPy-Token", token)
        setRequestProperty("Content-Type", "application/json; charset=utf-8")
        doOutput = true
    }
    try {
        connection.outputStream.use { it.write(JSONObject().toString().toByteArray(Charsets.UTF_8)) }
        val code = connection.responseCode
        if (code !in 200..299) error("套件備份失敗（HTTP $code）")
        val result = JSONObject(connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() })
        if (!result.optBoolean("ok")) error("無法寫入套件備份清單")
        "套件備份已同步：PyPI ${result.optInt("pipPackageCount")} 項，Termux ${result.optInt("pkgPackageCount")} 項。"
    } finally { connection.disconnect() }
}

private suspend fun terminalControl(endpoint: String, token: String, path: String) = withContext(Dispatchers.IO) {
    val connection = (URL(endpoint.trimEnd('/') + path).openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = 8000
        readTimeout = 12000
        setRequestProperty("X-DroidPy-Token", token)
        setRequestProperty("Content-Type", "application/json; charset=utf-8")
        doOutput = true
    }
    try {
        connection.outputStream.use { it.write(JSONObject().toString().toByteArray(Charsets.UTF_8)) }
        val code = connection.responseCode
        if (code !in 200..299) {
            val raw = connection.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            val message = try { JSONObject(raw).optString("error") } catch (_: Exception) { raw }
            error("HTTP " + code + ": " + message.ifBlank { "Terminal control failed" })
        }
    } finally {
        connection.disconnect()
    }
}

@Composable
fun NativeTerminalScreen(
    bridge: EmbeddedTermuxBridge,
    endpoint: String,
    token: String,
    externalOutput: String = "",
    locale: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    workspaceTransparency: Int = 35,
    enable3dBg: Boolean = true,
    isScriptRunning: Boolean = false,
    isScriptPaused: Boolean = false,
    onRunOrStopScript: () -> Unit = {},
    onPauseOrResumeScript: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboardController = LocalSoftwareKeyboardController.current
    val commandInputFocus = remember { FocusRequester() }
    var commandInput by remember(bridge) { mutableStateOf("") }
    // Keep terminal typography identical to EditorPane: Android sans-serif, normal weight,
    // and the same user-configured SP size. Reapply after session attachment because
    // TerminalView may rebuild its renderer when a PTY session is attached.
    val editorFontSizeSp = context.getSharedPreferences("droidpy_editor", Context.MODE_PRIVATE)
        .getInt("font_size", 14).coerceIn(8, 40)
    // Use Android's dedicated monospace UI family (Roboto Mono on supported devices),
    // rather than inheriting TerminalView's default bitmap-like fallback face.
    val terminalTypeface = remember { Typeface.create("sans-serif-monospace", Typeface.NORMAL) }
    val terminalTextSizePx = (editorFontSizeSp.coerceAtLeast(14) * context.resources.displayMetrics.scaledDensity)
        .toInt().coerceAtLeast(1)
    fun applyEditorTypography(view: TerminalView?) {
        view ?: return
        view.setTypeface(terminalTypeface)
        view.setTextSize(terminalTextSizePx)
        view.invalidate()
    }
    val terminalForeground = MaterialTheme.colorScheme.onSurface
    val zh = locale == "zh-TW" || locale == "zh-CN"
    val ja = locale == "ja"
    val title = when { zh -> "原生終端機"; ja -> "ネイティブ端末"; else -> "Native terminal" }
    val stopLabel = when { zh -> "終止工作階段"; ja -> "セッション終了"; else -> "End session" }
    val pauseLabel = when { zh -> "暫停"; ja -> "一時停止"; else -> "Pause" }
    val resumeLabel = when { zh -> "繼續"; ja -> "再開"; else -> "Resume" }
    val readyLabel = when { zh -> "正在啟動 PTY…"; ja -> "PTY を起動中…"; else -> "Starting PTY…" }
    val runningLabel = when { zh -> "PTY 已連線"; ja -> "PTY 接続済み"; else -> "PTY connected" }
    val endedLabel = when { zh -> "工作階段已結束"; ja -> "セッション終了"; else -> "Session ended" }
    val busyLabel = when { zh -> "目前有其他 Termux 程序正在執行"; ja -> "別の Termux プロセスが実行中です"; else -> "Another Termux process is already running" }
    val unavailableLabel = when { zh -> "無法啟動原生 PTY"; ja -> "ネイティブ PTY を起動できません"; else -> "Unable to start native PTY" }

    var session by remember(bridge) { mutableStateOf<TerminalSession?>(null) }
    var status by remember(bridge) { mutableStateOf(readyLabel) }
    var showIdlePrompt by remember(bridge) { mutableStateOf(true) }
    var errorText by remember(bridge) { mutableStateOf<String?>(null) }
    var paused by remember { mutableStateOf(false) }
    var confirmClose by remember { mutableStateOf(false) }
    var showPackageDialog by remember { mutableStateOf(false) }
    var showMoreActions by remember { mutableStateOf(false) }
    var packageTarget by remember { mutableStateOf("") }
    var packageMode by remember { mutableStateOf("pip") }
    var packageOutput by remember { mutableStateOf("") }
    var showLogsDialog by remember { mutableStateOf(false) }
    var logContent by remember { mutableStateOf("尚未載入日誌") }
    var loadingLogs by remember { mutableStateOf(false) }
    val exportLogsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { destination ->
        if (destination != null) {
            loadingLogs = true
            scope.launch {
                try {
                    writeDiagnosticArchive(context, destination, endpoint, token)
                    logContent = "診斷包已成功匯出。"
                    android.widget.Toast.makeText(context, "DroidPy 診斷包已保存", android.widget.Toast.LENGTH_LONG).show()
                } catch (error: Exception) {
                    logContent = "匯出診斷包失敗：${error.message}"
                    android.widget.Toast.makeText(context, "匯出失敗：${error.message}", android.widget.Toast.LENGTH_LONG).show()
                } finally {
                    loadingLogs = false
                }
            }
        }
    }
    val terminalViewRef = remember { mutableStateOf<TerminalView?>(null) }
    val terminalInputHostRef = remember { mutableStateOf<DroidPyTerminalInputHost?>(null) }
    fun enforceTransparentTerminalBackground(activeSession: TerminalSession?) {
        val terminalView = terminalViewRef.value
        terminalView?.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        activeSession?.getEmulator()?.mColors?.mCurrentColors?.let { colors ->
            colors[TextStyle.COLOR_INDEX_BACKGROUND] = android.graphics.Color.TRANSPARENT
            // Use the active DroidPy theme's readable foreground over the live 3D scene.
            // Glass transparency belongs to the workspace surface, not glyph opacity.
            colors[TextStyle.COLOR_INDEX_FOREGROUND] = terminalForeground.toArgb()
        }
        terminalView?.invalidate()
    }
    // A recreated PTY session has a fresh scrollback; reset both append cursors
    // with the session so the visible transcript is restored into that one terminal.
    var lastExternalOutput by remember(bridge, session) { mutableStateOf("") }
    var lastPackageOutput by remember(bridge, session) { mutableStateOf("") }
    val sessionClient = remember(bridge) {
        object : TerminalSessionClient {
            override fun onTextChanged(changedSession: TerminalSession) {
                // Termux updates scroll position, cursor and transcript state here, not just pixels.
                enforceTransparentTerminalBackground(changedSession)
                terminalViewRef.value?.onScreenUpdated()
            }
            override fun onTitleChanged(changedSession: TerminalSession) {
                changedSession.getTitle()?.takeIf { it.isNotBlank() }?.let { status = it.take(80) }
            }
            override fun onSessionFinished(finishedSession: TerminalSession) {
                status = endedLabel
                paused = false
            }
            override fun onCopyTextToClipboard(session: TerminalSession, text: String) {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("DroidPy terminal", text))
            }
            override fun onPasteTextFromClipboard(session: TerminalSession?) {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val text = clipboard.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                if (text.isNotEmpty()) session?.getEmulator()?.paste(text)
            }
            override fun onBell(session: TerminalSession) {}
            override fun onColorsChanged(session: TerminalSession) {
                enforceTransparentTerminalBackground(session)
                terminalViewRef.value?.postInvalidate()
            }
            override fun onTerminalCursorStateChange(state: Boolean) { terminalViewRef.value?.postInvalidate() }
            override fun getTerminalCursorStyle(): Int = TerminalEmulator.TERMINAL_CURSOR_STYLE_BAR
            override fun logError(tag: String, message: String) {}
            override fun logWarn(tag: String, message: String) {}
            override fun logInfo(tag: String, message: String) {}
            override fun logDebug(tag: String, message: String) {}
            override fun logVerbose(tag: String, message: String) {}
            override fun logStackTraceWithMessage(tag: String, message: String, e: Exception) {}
            override fun logStackTrace(tag: String, e: Exception) {}
        }
    }

    val viewClient = remember(context) {
        object : TerminalViewClient {
            override fun onScale(scale: Float): Float = scale.coerceIn(0.65f, 2.5f)
            override fun onSingleTapUp(e: MotionEvent) {
                showIdlePrompt = false
                commandInputFocus.requestFocus()
                keyboardController?.show()
            }
            override fun shouldBackButtonBeMappedToEscape(): Boolean = true
            override fun shouldEnforceCharBasedInput(): Boolean = true
            override fun shouldUseCtrlSpaceWorkaround(): Boolean = false
            override fun isTerminalViewSelected(): Boolean = true
            override fun copyModeChanged(copyMode: Boolean) {}
            override fun onKeyDown(keyCode: Int, e: AndroidKeyEvent, session: TerminalSession): Boolean = false
            override fun onKeyUp(keyCode: Int, e: AndroidKeyEvent): Boolean = false
            override fun onLongPress(event: MotionEvent): Boolean = false
            // No auxiliary Ctrl/Alt/Shift/Fn toolbar: use the Android keyboard directly.
            override fun readControlKey(): Boolean = false
            override fun readAltKey(): Boolean = false
            override fun readShiftKey(): Boolean = false
            override fun readFnKey(): Boolean = false
            override fun onCodePoint(codePoint: Int, ctrlDown: Boolean, session: TerminalSession): Boolean {
                showIdlePrompt = false
                return false
            }
            override fun onEmulatorSet() {
                terminalViewRef.value?.post {
                    enforceTransparentTerminalBackground(session)
                    terminalViewRef.value?.onScreenUpdated()
                    // Rebind the IME after Termux attaches its emulator/session.
                    // Otherwise Android can retain a stale/empty InputConnection.
                    terminalInputHostRef.value?.let { host ->
                        host.requestFocus()
                        (context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager)
                            .restartInput(host)
                    }
                }
            }
            override fun logError(tag: String, message: String) {}
            override fun logWarn(tag: String, message: String) {}
            override fun logInfo(tag: String, message: String) {}
            override fun logDebug(tag: String, message: String) {}
            override fun logVerbose(tag: String, message: String) {}
            override fun logStackTraceWithMessage(tag: String, message: String, e: Exception) {}
            override fun logStackTrace(tag: String, e: Exception) {}
        }
    }

    fun requestClose() {
        val current = session
        if (current != null && current.getPid() > 0) confirmClose = true else onClose()
    }

    BackHandler(enabled = true) { requestClose() }

    DisposableEffect(bridge, session) {
        // Capture the session belonging to this exact effect instance.
        // Reading the delegated state inside onDispose can observe the NEW session
        // while disposing the previous (null) effect, killing a PTY immediately
        // after it is created and registered.
        val sessionToRelease = session
        onDispose { sessionToRelease?.let(bridge::finishNativeTerminalSession) }
    }

    LaunchedEffect(session, externalOutput) {
        val activeSession = session ?: return@LaunchedEffect
        val previous = lastExternalOutput
        val delta = if (externalOutput.startsWith(previous)) {
            externalOutput.removePrefix(previous)
        } else {
            "\r\n[DroidPy] 輸出記錄已更新\r\n" + externalOutput
        }
        if (delta.isNotEmpty()) {
            val bytes = delta.toByteArray(Charsets.UTF_8)
            activeSession.getEmulator().append(bytes, bytes.size)
            terminalViewRef.value?.onScreenUpdated()
        }
        lastExternalOutput = externalOutput
    }

    LaunchedEffect(session, packageOutput) {
        val activeSession = session ?: return@LaunchedEffect
        val previous = lastPackageOutput
        val delta = if (packageOutput.startsWith(previous)) {
            packageOutput.removePrefix(previous)
        } else {
            "\r\n[DroidPy 套件管理]\r\n" + packageOutput
        }
        if (delta.isNotEmpty()) {
            val rendered = "\r\n[DroidPy 套件管理] " + delta.replace("\n", "\r\n") + "\r\n"
            val bytes = rendered.toByteArray(Charsets.UTF_8)
            activeSession.getEmulator().append(bytes, bytes.size)
            terminalViewRef.value?.onScreenUpdated()
        }
        lastPackageOutput = packageOutput
    }

    LaunchedEffect(session, terminalForeground, workspaceTransparency, enable3dBg) {
        // Re-apply colors when the user switches theme or glass transparency.
        enforceTransparentTerminalBackground(session)
    }

    LaunchedEffect(session) {
        val activeSession = session ?: return@LaunchedEffect
        while (true) {
            val pid = activeSession.getPid()
            if (pid > 0) {
                bridge.registerNativeTerminalPid(activeSession, pid)
                status = runningLabel

                // First-use Python setup runs inside this visible interactive PTY.
                // Do not open a separate setup window or stream it through a side channel.
                val pythonMarker = java.io.File(context.filesDir, "usr/var/lib/droidpy/python-initialized")
                if (!pythonMarker.isFile) {
                    val command = "echo '[DroidPy] 首次初始化 Python 與 pip…' && pkg update -y && pkg install -y python python-pip && python --version && python -m pip --version && mkdir -p \"\$PREFIX/var/lib/droidpy\" && touch \"\$PREFIX/var/lib/droidpy/python-initialized\" && echo '[DroidPy] Python 與 pip 初始化完成。'"
                    val bytes = (command + "\n").toByteArray(Charsets.UTF_8)
                    activeSession.write(bytes, 0, bytes.size)
                }
                break
            }
            if (pid < 0) break
            delay(100L)
        }
    }

    Surface(
        modifier.fillMaxSize(),
        color = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(0.dp)
        ) {
            Box(modifier = Modifier.weight(1f)) {
                Column(
                    Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(0.dp)
                ) {
            // One transparent legacy-style toolbar: status and the three original actions.
            Row(
                Modifier.fillMaxWidth().heightIn(min = 40.dp).padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                Text(
                    if (session?.getPid()?.let { it > 0 } == true) "終端已連線" else if (session == null) readyLabel else status,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = {
                    val output = session?.getEmulator()?.screen?.transcriptText.orEmpty()
                    if (output.isNotBlank()) {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("DroidPy terminal", output))
                    }
                }, enabled = session != null) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "複製", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = {
                    showLogsDialog = true
                    loadingLogs = true
                    scope.launch {
                        try { logContent = fetchBridgeLogs(endpoint, token) }
                        catch (error: Exception) { logContent = "讀取日誌失敗：${error.message}" }
                        finally { loadingLogs = false }
                    }
                }) {
                    Icon(Icons.Default.Description, contentDescription = "日誌", tint = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = {
                    session?.let { active ->
                        val clear = byteArrayOf(12)
                        if (active.getPid() > 0) active.write(clear, 0, clear.size)
                    }
                }, enabled = session?.getPid()?.let { it > 0 } == true) {
                    Icon(Icons.Default.Delete, contentDescription = "清除", tint = MaterialTheme.colorScheme.primary)
                }
                Box {
                    IconButton(onClick = { showMoreActions = true }) {
                        Icon(Icons.Default.MoreVert, contentDescription = "更多終端操作", tint = MaterialTheme.colorScheme.primary)
                    }
                    DropdownMenu(expanded = showMoreActions, onDismissRequest = { showMoreActions = false }) {
                        DropdownMenuItem(
                            text = { Text(if (zh) "套件管理" else if (ja) "パッケージ管理" else "Packages") },
                            onClick = { showMoreActions = false; showPackageDialog = true }
                        )
                        DropdownMenuItem(
                            text = { Text(if (zh) "初始化 Python 與 pip" else if (ja) "Python と pip を初期化" else "Initialize Python and pip") },
                            enabled = session?.getPid()?.let { it > 0 } == true,
                            onClick = {
                                showMoreActions = false
                                session?.let { active ->
                                    val command = "pkg update -y && pkg install -y python python-pip && python --version && python -m pip --version && mkdir -p \"\$PREFIX/var/lib/droidpy\" && touch \"\$PREFIX/var/lib/droidpy/python-initialized\""
                                    val bytes = (command + "\n").toByteArray(Charsets.UTF_8)
                                    active.write(bytes, 0, bytes.size)
                                }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("同步套件備份") },
                            onClick = {
                                showMoreActions = false
                                scope.launch {
                                    packageOutput = "[DroidPy] 正在同步套件備份…"
                                    try { packageOutput = saveBridgeBackup(endpoint, token) }
                                    catch (error: Exception) { packageOutput = "套件備份失敗：${error.message}" }
                                }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(if (paused) resumeLabel else pauseLabel) },
                            enabled = session?.getPid()?.let { it > 0 } == true,
                            onClick = {
                                showMoreActions = false
                                scope.launch {
                                    try {
                                        terminalControl(endpoint, token, if (paused) "/resume" else "/pause")
                                        paused = !paused
                                    } catch (error: Exception) { errorText = error.message ?: unavailableLabel }
                                }
                            }
                        )
                        DropdownMenuItem(
                            text = { Text(stopLabel) },
                            enabled = session?.getPid()?.let { it > 0 } == true,
                            onClick = {
                                showMoreActions = false
                                scope.launch {
                                    try {
                                        terminalControl(endpoint, token, "/stop")
                                        status = endedLabel
                                    } catch (error: Exception) { errorText = error.message ?: unavailableLabel }
                                }
                            }
                        )
                    }
                }
            }
            // Script controls belong to the terminal pane, independently of editor controls.
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 38.dp).padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (isScriptRunning) {
                    TextButton(onClick = onPauseOrResumeScript) {
                        Text(if (isScriptPaused) "▶ 繼續" else "Ⅱ 暫停")
                    }
                }
                TextButton(onClick = onRunOrStopScript, enabled = isScriptRunning || session?.getPid()?.let { it > 0 } == true) {
                    Text(if (isScriptRunning) "■ 停止" else "▶ 執行", fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                }
            }
            Box(
                modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 4.dp, vertical = 3.dp),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    modifier = Modifier.fillMaxSize()
                        // TerminalView paints an opaque empty canvas before its PTY is attached.
                        // Keep that transient canvas out of the first-frame composition.
                        .alpha(if (session?.getPid()?.let { it > 0 } == true) 1f else 0f),
                    factory = { viewContext ->
                        val terminalView = TerminalView(viewContext, null).apply {
                            setTerminalViewClient(viewClient)
                            setTextSize(terminalTextSizePx)
                            setTypeface(terminalTypeface)
                            setBackgroundColor(android.graphics.Color.TRANSPARENT)
                            isClickable = true
                        }
                        val host = DroidPyTerminalInputHost(viewContext, terminalView, { session })
                            .apply { setBackgroundColor(android.graphics.Color.TRANSPARENT) }
                        terminalViewRef.value = terminalView
                        terminalInputHostRef.value = host
                        host
                    },
                    update = { host ->
                        terminalViewRef.value = host.terminalView
                        terminalInputHostRef.value = host
                        host.setBackgroundColor(android.graphics.Color.TRANSPARENT)
                        host.terminalView.setBackgroundColor(android.graphics.Color.TRANSPARENT)
                        session?.let { active ->
                            if (host.terminalView.mTermSession !== active) host.terminalView.attachSession(active)
                        }
                        applyEditorTypography(host.terminalView)
                    }
                )
                if (showIdlePrompt) {
                    Text(
                        if (zh) "點擊此處輸入終端命令\n也可以直接執行 Python 程式"
                        else if (ja) "ここをタップしてコマンドを入力\nPython プログラムも実行できます"
                        else "Tap here to enter a command\nYou can also run a Python script",
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }
            // Fixed command input row, matching the legacy TerminalPanel layout.
            // It sends UTF-8 text directly to the same PTY, including input() responses.
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp).padding(horizontal = 8.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("$", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
                BasicTextField(
                    value = commandInput,
                    onValueChange = { commandInput = it },
                    modifier = Modifier.weight(1f).focusRequester(commandInputFocus),
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = {
                        val active = session
                        val value = commandInput
                        if (active != null && active.getPid() > 0 && value.isNotEmpty()) {
                            val bytes = (value + "\\r").toByteArray(Charsets.UTF_8)
                            active.write(bytes, 0, bytes.size)
                            commandInput = ""
                        }
                    }),
                    decorationBox = { innerTextField ->
                        Box {
                            if (commandInput.isEmpty()) {
                                Text(
                                    if (zh) "輸入命令或 Python input() 回覆…" else if (ja) "コマンドまたは input() の応答…" else "Enter a command or input() response…",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.68f),
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            innerTextField()
                        }
                    }
                )
                TextButton(
                    enabled = session?.getPid()?.let { it > 0 } == true && commandInput.isNotEmpty(),
                    onClick = {
                        val active = session ?: return@TextButton
                        if (active.getPid() > 0 && commandInput.isNotEmpty()) {
                            val bytes = (commandInput + "\\r").toByteArray(Charsets.UTF_8)
                            active.write(bytes, 0, bytes.size)
                            commandInput = ""
                            commandInputFocus.requestFocus()
                            keyboardController?.show()
                        }
                    }
                ) { Text("送出") }
            }
            LaunchedEffect(bridge, terminalViewRef.value) {
                val terminalView = terminalViewRef.value ?: return@LaunchedEffect
                val active = session
                if (active != null) {
                    if (terminalView.mTermSession !== active) terminalView.attachSession(active)
                    return@LaunchedEffect
                }
                try {
                    val created = bridge.createNativeTerminalSession(sessionClient)
                    if (created == null) {
                        errorText = busyLabel
                    } else {
                        session = created
                        terminalView.attachSession(created)
                        enforceTransparentTerminalBackground(created)
                        terminalView.onScreenUpdated()
                    }
                } catch (error: Exception) {
                    errorText = error.message ?: unavailableLabel
                }
            }
            errorText?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

                }
            }
        }
    }

    if (showLogsDialog) {
        AlertDialog(
            onDismissRequest = { showLogsDialog = false },
            title = { Text("日誌") },
            text = {
                Text(
                    if (loadingLogs) "正在讀取日誌…" else logContent,
                    modifier = Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        exportLogsLauncher.launch("DroidPy-Diagnostics-${java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US).format(java.util.Date())}.zip")
                    }, enabled = !loadingLogs) { Text("匯出診斷包") }
                    TextButton(onClick = {
                        loadingLogs = true
                        scope.launch {
                            try { logContent = fetchBridgeLogs(endpoint, token) }
                            catch (error: Exception) { logContent = "讀取日誌失敗：${error.message}" }
                            finally { loadingLogs = false }
                        }
                    }, enabled = !loadingLogs) { Text("重新整理") }
                    TextButton(onClick = {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("DroidPy logs", logContent))
                    }, enabled = logContent.isNotBlank()) { Text("複製") }
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        scope.launch {
                            try {
                                terminalControl(endpoint, token, "/logs/clear")
                                logContent = "日誌已清除。"
                            } catch (error: Exception) {
                                logContent = "清除日誌失敗：${error.message}"
                            }
                        }
                    }) { Text("清除") }
                    TextButton(onClick = { showLogsDialog = false }) { Text("關閉") }
                }
            }
        )
    }

    if (showPackageDialog) {
        AlertDialog(
            onDismissRequest = { showPackageDialog = false },
            title = { Text("Python／Termux 套件管理") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = packageTarget,
                        onValueChange = { packageTarget = it },
                        label = { Text("套件名稱") },
                        placeholder = { Text("例如：requests、lxml、ffmpeg") },
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { packageMode = "pip" }, enabled = true) {
                            Text(if (packageMode == "pip") "✓ PyPI" else "PyPI")
                        }
                        TextButton(onClick = { packageMode = "pkg" }, enabled = true) {
                            Text(if (packageMode == "pkg") "✓ Termux" else "Termux")
                        }
                    }
                    Text(
                        if (packageMode == "pip") "從 PyPI 安裝 Python 套件" else "從 Termux 官方套件庫安裝系統套件",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = Regex("[A-Za-z0-9][A-Za-z0-9_.+:-]{0,127}").matches(packageTarget.trim()) && session?.getPid()?.let { it > 0 } == true,
                    onClick = {
                        val target = packageTarget.trim()
                        val active = session
                        if (active != null) {
                            val safeTarget = target.replace("'", "'\\''")
                            val command = if (packageMode == "pkg") {
                                "pkg install -y '$safeTarget'"
                            } else {
                                "python -m pip install --no-cache-dir '$safeTarget'"
                            }
                            packageOutput = "[DroidPy] 已送出套件安裝命令：$command\n"
                            val bytes = (command + "\n").toByteArray(Charsets.UTF_8)
                            active.write(bytes, 0, bytes.size)
                            showPackageDialog = false
                        }
                    }
                ) { Text("送出安裝命令") }
            },
            dismissButton = {
                TextButton(onClick = { showPackageDialog = false }) {
                    Text("關閉")
                }
            }
        )
    }

    if (confirmClose) {
        AlertDialog(
            onDismissRequest = { confirmClose = false },
            title = { Text(if (zh) "結束終端機？" else if (ja) "端末を終了しますか？" else "End terminal session?") },
            text = { Text(if (zh) "結束後會終止這個 PTY Shell 工作階段。" else if (ja) "この PTY シェル セッションを終了します。" else "The active PTY shell session will be terminated.") },
            confirmButton = {
                TextButton(onClick = {
                    session?.let(bridge::finishNativeTerminalSession)
                    confirmClose = false
                    onClose()
                }) { Text(if (zh) "結束" else if (ja) "終了" else "End") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClose = false }) { Text(if (zh) "取消" else if (ja) "キャンセル" else "Cancel") }
            }
        )
    }
}
