package org.droidpy.next.ui.settings

import android.util.Log
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Typeface
import android.text.SpannableString
import android.text.Spanned
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StrikethroughSpan
import android.text.style.StyleSpan
import android.text.style.TypefaceSpan
import android.text.style.UnderlineSpan
import android.widget.TextView
import android.os.SystemClock
import android.view.KeyEvent as AndroidKeyEvent
import android.view.MotionEvent
import android.view.inputmethod.InputMethodManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.ui.viewinterop.AndroidView
import com.termux.terminal.TerminalEmulator
import com.termux.terminal.TerminalSession
import com.termux.terminal.TerminalSessionClient
import com.termux.terminal.TextStyle
import com.termux.terminal.WcWidth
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
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import org.droidpy.next.runtime.NativeTerminalHost
import org.droidpy.next.ui.DroidPyTypography
import org.droidpy.next.ui.theme.DroidPySpace





private fun formatElapsedDuration(durationMs: Long): String {
    // Match the established DroidPy terminal format:
    // under one hour = MM:SS; one hour and above = HH:MM:SS.
    // Always show minutes and seconds, including runs shorter than one minute.
    val totalSeconds = durationMs.coerceAtLeast(0L) / 1000L
    val seconds = totalSeconds % 60L
    val totalMinutes = totalSeconds / 60L
    val hours = totalSeconds / 3600L
    return if (hours > 0L) {
        String.format(Locale.US, "%02d:%02d:%02d", hours, totalMinutes % 60L, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", totalMinutes, seconds)
    }
}

private suspend fun fetchBridgeLogs(runtimeGateway: org.droidpy.next.runtime.RuntimeGateway): String {
    val payload = runtimeGateway.logs()
    val native = payload.optJSONArray("nativeLines") ?: JSONArray()
    val logcat = payload.optJSONArray("logcatLines") ?: JSONArray()
    return buildString {
        append("【DroidPy 原生日誌】\n")
        for (i in 0 until native.length()) append(native.optString(i)).append('\n')
        append("\n【Android Logcat】\n")
        for (i in 0 until logcat.length()) append(logcat.optString(i)).append('\n')
    }.takeLast(80000)
}


private suspend fun fetchInstalledPackageInventory(runtimeGateway: org.droidpy.next.runtime.RuntimeGateway): String {
    val data = runtimeGateway.packageBackupStatus()
    return buildString {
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
    runtimeGateway: org.droidpy.next.runtime.RuntimeGateway
) = withContext(Dispatchers.IO) {
    val liveLogs = fetchBridgeLogs(runtimeGateway)
    val packageInventory = fetchInstalledPackageInventory(runtimeGateway)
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



/**
 * Convert LF-only output from piped shell processes to terminal-safe CRLF.
 * A pipe does not apply the PTY's ONLCR termios mapping, while the VT emulator
 * correctly treats LF as vertical movement without a carriage return.
 * Preserve bare CR because package managers use it for in-place progress updates.
 */
/**
 * Convert the internal legacy marker to the user-facing DroidPy prefix,
 * including when a streamed JSON stdout event splits the marker across chunks.
 */
private class DroidPyOutputPrefixNormalizer {
    private val markerStart = "[DroidPy"
    private val markerPattern = Regex("\\[DroidPy([^\\]\\r\\n]*)\\]")
    private var pending = ""

    fun normalize(chunk: String): String {
        if (chunk.isEmpty()) return ""
        val combined = pending + chunk
        val lastStart = combined.lastIndexOf(markerStart)
        if (lastStart >= 0 && combined.indexOf(']', lastStart) < 0) {
            val incomplete = combined.substring(lastStart)
            val before = combined.substring(0, lastStart).replace(markerPattern) { match ->
                "DroidPy" + match.groupValues[1]
            }
            pending = incomplete
            return before
        }

        var keep = 0
        val maxKeep = minOf(markerStart.length - 1, combined.length)
        for (length in maxKeep downTo 1) {
            if (markerStart.startsWith(combined.takeLast(length))) {
                keep = length
                break
            }
        }
        pending = if (keep > 0) combined.takeLast(keep) else ""
        return combined.dropLast(keep).replace(markerPattern) { match ->
            "DroidPy" + match.groupValues[1]
        }
    }

    fun finish(): String = pending.also { pending = "" }.replace(markerPattern) { match ->
        "DroidPy" + match.groupValues[1]
    }
}

private class TerminalStreamLineEndingNormalizer {
    private var pendingCarriageReturn = false

    fun normalize(chunk: String): String {
        if (chunk.isEmpty()) return ""
        val output = StringBuilder(chunk.length + 8)
        var index = 0
        if (pendingCarriageReturn) {
            if (chunk[0] == '\n') {
                output.append("\r\n")
                index = 1
            } else {
                output.append('\r')
            }
            pendingCarriageReturn = false
        }
        while (index < chunk.length) {
            when (val character = chunk[index]) {
                '\r' -> {
                    if (index + 1 < chunk.length) {
                        if (chunk[index + 1] == '\n') {
                            output.append("\r\n")
                            index += 2
                        } else {
                            output.append('\r')
                            index++
                        }
                    } else {
                        pendingCarriageReturn = true
                        index++
                    }
                }
                '\n' -> {
                    output.append("\r\n")
                    index++
                }
                else -> {
                    output.append(character)
                    index++
                }
            }
        }
        return output.toString()
    }

    fun finish(): String {
        if (!pendingCarriageReturn) return ""
        pendingCarriageReturn = false
        return "\r"
    }
}

/**
 * Snapshot Termux's already-parsed VT buffer into proportional Compose text.
 * Per-cell ANSI colors and emphasis are retained; cursor/erase/scroll processing
 * remains owned by the mature Termux emulator.
 */
private fun buildStyledTerminalTranscript(emulator: TerminalEmulator): AnnotatedString {
    val buffer = emulator.screen
    val rows = emulator.mRows
    val columns = emulator.mColumns
    // Bound snapshot work so a long-running shell cannot make each output update quadratic.
    // Keep the most recent 1,000 rows; the emulator itself retains its full scrollback.
    val firstVisibleRow = maxOf(-buffer.activeTranscriptRows, rows - 1_000)
    val rowTexts = (firstVisibleRow until rows).map { row ->
        row to runCatching { buffer.getSelectedText(0, row, columns - 1, row, false, false) }.getOrDefault("")
    }.dropWhile { it.second.isBlank() }.dropLastWhile { it.second.isBlank() }

    fun resolveColor(encoded: Int): Int =
        if (encoded in 0 until TextStyle.NUM_INDEXED_COLORS) emulator.mColors.mCurrentColors[encoded] else encoded

    // Use the exact Unicode 15 wcwidth implementation used by the Termux
    // emulator itself. A hand-maintained range list misses common CJK Unified
    // Ideographs (U+4E00..U+9FFF), shifting ANSI style lookups by one cell per
    // Chinese character and fragmenting otherwise continuous text into spans.
    fun cellWidth(cp: Int): Int = WcWidth.width(cp)

    fun spanFor(encodedStyle: Long, structuredRow: Boolean): SpanStyle {
        var foreground = resolveColor(TextStyle.decodeForeColor(encodedStyle))
        var background = resolveColor(TextStyle.decodeBackColor(encodedStyle))
        val effects = TextStyle.decodeEffect(encodedStyle)
        if (effects and TextStyle.CHARACTER_ATTRIBUTE_INVERSE != 0) {
            val swap = foreground
            foreground = background
            background = swap
        }
        var fg = Color(foreground)
        if (effects and TextStyle.CHARACTER_ATTRIBUTE_DIM != 0) fg = fg.copy(alpha = fg.alpha * 0.62f)
        if (effects and TextStyle.CHARACTER_ATTRIBUTE_INVISIBLE != 0) fg = fg.copy(alpha = 0f)
        val decorations = buildList {
            if (effects and TextStyle.CHARACTER_ATTRIBUTE_UNDERLINE != 0) add(TextDecoration.Underline)
            if (effects and TextStyle.CHARACTER_ATTRIBUTE_STRIKETHROUGH != 0) add(TextDecoration.LineThrough)
        }
        return SpanStyle(
            color = fg,
            background = Color(background),
            // Keep ordinary prose in the Android system UI font. Rows that contain
            // multiple aligned columns use Android's system monospace face so
            // terminal padding remains geometrically stable.
            fontFamily = FontFamily.Monospace,
            fontWeight = if (effects and TextStyle.CHARACTER_ATTRIBUTE_BOLD != 0) FontWeight.Bold else FontWeight.Normal,
            fontStyle = if (effects and TextStyle.CHARACTER_ATTRIBUTE_ITALIC != 0) FontStyle.Italic else FontStyle.Normal,
            textDecoration = decorations.takeIf { it.isNotEmpty() }?.let { TextDecoration.combine(it) }
        )
    }

    return buildAnnotatedString {
        rowTexts.forEachIndexed { rowIndex, (row, line) ->
            // Some PTY snapshots can expose unused terminal cells as a large leading
            // blank run before a Chinese status sentence. That is buffer padding, not
            // intentional text indentation. Normalize only this narrow prose case;
            // ordinary Python/code indentation and aligned output remain untouched.
            val leadingSpaces = line.takeWhile { it == ' ' }.length
            val hasCjk = line.any { it.code in 0x2E80..0x9FFF || it.code in 0xF900..0xFAFF }
            val isSentence = Regex("[。！？；：]").containsMatchIn(line)
            val removeLeadingPadding = leadingSpaces >= 9 && hasCjk && isSentence && !line.contains('\t')
            val prefixStart = if (removeLeadingPadding) leadingSpaces else 0
            val prefixLength = if (line.startsWith("[DroidPy]", prefixStart)) {
                "[DroidPy]".length + if (line.getOrNull(prefixStart + "[DroidPy]".length) == ' ') 1 else 0
            } else 0
            val displayStart = prefixStart + prefixLength
            val displayLine = line.drop(displayStart)
            // Hide the internal [DroidPy] marker from terminal presentation while
            // preserving the original VT column offset for ANSI style lookup.
            // Tabs or two-or-more separated columns indicate terminal tables / aligned output.
            // Chinese prose must remain proportional even if a previous bad
            // cell-width mapping made its spacing look column-aligned.
            val proseRow = hasCjk && isSentence
            val structuredRow = !proseRow && (displayLine.contains('\t') || Regex(" {2,}\\S").findAll(displayLine).count() >= 2)
            var column = displayStart
            var activeStyle: Long? = null
            val run = StringBuilder()
            fun flushRun() {
                val style = activeStyle
                if (run.isNotEmpty() && style != null) {
                    withStyle(spanFor(style, structuredRow)) { append(run.toString()) }
                    run.clear()
                }
            }
            var offset = displayStart
            while (offset < line.length) {
                val cp = line.codePointAt(offset)
                val glyph = String(Character.toChars(cp))
                val style = runCatching { buffer.getStyleAt(row, column) }.getOrDefault(0L)
                if (activeStyle != style) {
                    flushRun()
                    activeStyle = style
                }
                run.append(glyph)
                column += cellWidth(cp)
                offset += Character.charCount(cp)
            }
            flushRun()
            if (rowIndex < rowTexts.lastIndex) append('\n')
        }
    }
}

/**
 * Convert the styled VT transcript to a native selectable TextView buffer.
 * Android's own text-selection implementation confines its handles/highlight to
 * the actual glyph range and provides the familiar Copy / Select all toolbar.
 */
private fun AnnotatedString.toNativeSelectableText(): SpannableString {
    val result = SpannableString(text)
    spanStyles.forEach { range ->
        val style = range.item
        val start = range.start.coerceIn(0, text.length)
        val end = range.end.coerceIn(start, text.length)
        if (start == end) return@forEach
        val flags = Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
        if (style.color != Color.Unspecified) {
            result.setSpan(ForegroundColorSpan(style.color.toArgb()), start, end, flags)
        }
        if (style.background != Color.Unspecified) {
            result.setSpan(BackgroundColorSpan(style.background.toArgb()), start, end, flags)
        }
        val typefaceStyle = when {
            style.fontWeight?.weight?.let { it >= 600 } == true && style.fontStyle == FontStyle.Italic -> Typeface.BOLD_ITALIC
            style.fontWeight?.weight?.let { it >= 600 } == true -> Typeface.BOLD
            style.fontStyle == FontStyle.Italic -> Typeface.ITALIC
            else -> Typeface.NORMAL
        }
        if (typefaceStyle != Typeface.NORMAL) {
            result.setSpan(StyleSpan(typefaceStyle), start, end, flags)
        }
        style.fontFamily?.let { family ->
            val name = if (family == FontFamily.Monospace) "monospace" else "sans-serif"
            result.setSpan(TypefaceSpan(name), start, end, flags)
        }
        if (style.textDecoration == TextDecoration.Underline) {
            result.setSpan(UnderlineSpan(), start, end, flags)
        } else if (style.textDecoration == TextDecoration.LineThrough) {
            result.setSpan(StrikethroughSpan(), start, end, flags)
        }
    }
    return result
}

private fun cleanTerminalDisplayText(value: String): String {
    // Strip ANSI CSI/OSC controls before Compose Text sees them. Some Android
    // fonts render ESC as a tofu square, leaving fragments such as □[31m.
    return value
        .replace(Regex("[\\u001B\\u009B\\u25A1\\u25A0\\uFFFD]\\[[0-?]*[ -/]*[@-~]"), "")
        .replace(Regex("\\u001B\\][^\\u0007]*(?:\\u0007|\\u001B\\\\)"), "")
        .replace(Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F]"), "")
        .replace("\r\n", "\n")
        .replace('\r', '\n')
}

/**
 * Normalize only presentation padding in the streamed Python-output section.
 * The app's own run/finish markers delimit that section, so shell/code indentation
 * outside it is untouched. Large left offsets are terminal alignment padding,
 * not ordinary Python indentation.
 */
private fun normalizeStreamedTerminalOutput(value: String): String {
    val lines = cleanTerminalDisplayText(value).split('\n')
    val result = ArrayList<String>(lines.size)
    val scriptOutput = ArrayList<String>()
    var insideScriptOutput = false

    fun stripInternalTag(line: String): String =
        line.replaceFirst(Regex("^([ ]*)(?:\\[DroidPy\\]|DroidPy) ?"), "$1")

    fun flushScriptOutput() {
        scriptOutput.forEach { originalLine ->
            val line = stripInternalTag(originalLine)
            if (line.isBlank()) {
                result.add(line)
            } else {
                val leading = line.takeWhile { it == ' ' }.length
                // Remove conspicuous terminal-column padding, but retain normal
                // 4/8-space indentation and relative indentation in printed code.
                result.add(if (leading >= 16) line.drop(leading) else line)
            }
        }
        scriptOutput.clear()
    }

    for (line in lines) {
        val marker = line.trimStart()
        val isRunMarker = marker.startsWith("[DroidPy] 正在執行") ||
            marker.startsWith("DroidPy 正在執行") ||
            Regex("^(?:\\[DroidPy\\]|DroidPy) \\d{2}:\\d{2}:\\d{2} 正在執行").containsMatchIn(marker)
        val isFinishMarker = marker.startsWith("[DroidPy] 程式結束") ||
            marker.startsWith("DroidPy 程式結束") ||
            Regex("^(?:\\[DroidPy\\]|DroidPy) \\d{2}:\\d{2}:\\d{2} 程式結束").containsMatchIn(marker) ||
            marker.startsWith("[DroidPy] 執行失敗") ||
            marker.startsWith("DroidPy 執行失敗") ||
            marker.startsWith("[DroidPy] 已送出停止") ||
            marker.startsWith("DroidPy 已送出停止")

        when {
            isRunMarker -> {
                if (insideScriptOutput) flushScriptOutput()
                insideScriptOutput = true
                result.add(stripInternalTag(line))
            }
            isFinishMarker -> {
                flushScriptOutput()
                insideScriptOutput = false
                result.add(stripInternalTag(line))
            }
            insideScriptOutput -> scriptOutput.add(line)
            else -> result.add(stripInternalTag(line))
        }
    }
    flushScriptOutput()
    return result.joinToString("\n")
}

@Composable
private fun LegacyTerminalOutputFeed(
    externalOutput: String,
    packageOutput: String,
    modifier: Modifier = Modifier
) {
    // Match the native PTY: use the device's system UI font, not the generic
    // DroidSansMono alias. The terminal grid remains aligned by TerminalRenderer.
    val terminalOutputFont = DroidPyTypography.terminalFamily
    val content = buildString {
        if (externalOutput.isNotBlank()) append(normalizeStreamedTerminalOutput(externalOutput).trimEnd())
        if (packageOutput.isNotBlank()) {
            if (isNotEmpty()) append("\n\n")
            val cleanPackages = cleanTerminalDisplayText(packageOutput)
                .replace(Regex("(?m)^\\[DroidPy(?: [^]]+)?\\] ?"), "")
            append("[套件管理]\n").append(cleanPackages.trimEnd())
        }
    }
    val scrollState = rememberScrollState()
    LaunchedEffect(content) {
        if (content.isNotEmpty()) scrollState.animateScrollTo(scrollState.maxValue)
    }
    Column(modifier = modifier.fillMaxSize()) {
        SelectionContainer {
        Column(
            modifier = Modifier.weight(1f).fillMaxWidth().verticalScroll(scrollState)
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (content.isBlank()) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("終端機已就緒", color = MaterialTheme.colorScheme.onBackground,
                            style = MaterialTheme.typography.bodyMedium)
                        Text("執行 Python 程式後，輸出會顯示在這裡。",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodySmall)
                    }
                }
            } else {
                content.split(Regex("\\n\\s*\\n")).forEach { block ->
                    val isError = Regex("(?i)(traceback|\\berror\\b|exception|failed|fatal)").containsMatchIn(block)
                    val isSystem = Regex("^\\[[0-9]{2}:[0-9]{2}").containsMatchIn(block.trimStart())
                    // Keep all ordinary terminal output neutral; semantic errors remain distinct.
                    val color = MaterialTheme.colorScheme.onBackground
                    if (isError) {
                        Surface(color = MaterialTheme.colorScheme.error.copy(alpha = 0.09f),
                            shape = RoundedCornerShape(10.dp)) {
                            Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("錯誤訊息", color = MaterialTheme.colorScheme.error,
                                    style = MaterialTheme.typography.labelSmall)
                                Text(block, color = MaterialTheme.colorScheme.error,
                                    fontFamily = terminalOutputFont,
                                    fontSize = 13.sp, lineHeight = 19.5.sp, softWrap = true)
                            }
                        }
                    } else {
                        Text(block,
                            color = if (isSystem) MaterialTheme.colorScheme.onBackground.copy(alpha = 0.82f) else color,
                            fontFamily = terminalOutputFont,
                            fontSize = if (isSystem) 12.sp else 13.sp,
                            lineHeight = if (isSystem) 18.sp else 19.5.sp,
                            softWrap = true)
                    }
                }
            }
        }
        }
    }
}

@Composable
fun NativeTerminalScreen(
    terminalHost: NativeTerminalHost,
    runtimeGateway: org.droidpy.next.runtime.RuntimeGateway,
    externalOutput: String = "",
    locale: String,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
    workspaceTransparency: Int = 35,
    enable3dBg: Boolean = true,
    isScriptRunning: Boolean = false,
    isScriptPaused: Boolean = false,
    showExecutionControls: Boolean = true,
    onRunOrStopScript: () -> Unit = {},
    onPauseOrResumeScript: () -> Unit = {},
    onClearOutput: () -> Unit = {},
    onRequestTerminal: () -> Unit = {},
    initializePythonOnDemand: Boolean = false,
    onPythonInitialized: () -> Unit = {},
    onPythonInitializationCancelled: () -> Unit = {},
    onTerminalSizeChanged: (Int, Int) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scriptRunningState = rememberUpdatedState(isScriptRunning)
    val terminalSizeCallback = rememberUpdatedState(onTerminalSizeChanged)
    // Use the device's system UI typeface for PTY output. Termux's renderer compensates
    // for proportional glyph widths when drawing into fixed-width terminal cells.
    // Reapply after session attachment because TerminalView may rebuild its renderer.
    val editorFontSizeSp = context.getSharedPreferences("droidpy_editor", Context.MODE_PRIVATE)
        .getInt("font_size", 13).coerceIn(12, 14)
    // Resolve the terminal's fixed-cell system monospace face. Proportional UI
    // fonts make terminal output look uneven even when CJK glyphs are available.
    val terminalTypeface = DroidPyTypography.resolveTerminalTypeface()
    val terminalCodeFontFamily = remember(terminalTypeface) { androidx.compose.ui.text.font.FontFamily(terminalTypeface) }
    val terminalTextSizePx = (editorFontSizeSp.coerceIn(12, 14) * context.resources.displayMetrics.scaledDensity)
        .toInt().coerceAtLeast(1)
    fun applyTerminalTypography(view: TerminalView?) {
        view ?: return
        // Termux calculates its fixed-cell metrics from the renderer Paint.
        // A zero-sized AndroidView has not completed measurement yet, so defer
        // diagnostics/reapplication until the real layout size is available.
        if (view.width <= 0 || view.height <= 0) return
        fun rendererFields(): Pair<android.graphics.Typeface?, android.graphics.Paint?> =
            runCatching {
                val renderer = view.mRenderer ?: return@runCatching null to null
                val typefaceField = renderer.javaClass.getDeclaredField("mTypeface").apply {
                    isAccessible = true
                }
                val paintField = renderer.javaClass.getDeclaredField("mTextPaint").apply {
                    isAccessible = true
                }
                (typefaceField.get(renderer) as? android.graphics.Typeface) to
                    (paintField.get(renderer) as? android.graphics.Paint)
            }.getOrElse { null to null }

        if (rendererFields().first != terminalTypeface) view.setTypeface(terminalTypeface)
        val (rendererTypeface, textPaint) = rendererFields()
        val paintTypeface = textPaint?.typeface
        val metrics = textPaint?.fontMetrics
        val metricSummary = if (metrics == null || textPaint == null) {
            "paintMetrics=unavailable"
        } else {
            "textSizePx=${textPaint.textSize}; textScaleX=${textPaint.textScaleX}; " +
                "fontSpacing=${textPaint.fontSpacing}; top=${metrics.top}; ascent=${metrics.ascent}; " +
                "descent=${metrics.descent}; bottom=${metrics.bottom}; leading=${metrics.leading}"
        }
        val baseCellWidth = runCatching { textPaint?.measureText("W") }.getOrNull() ?: 0f
        val glyphs = listOf("中", "文", "測", "試", "國", "A", "W", "i", " ").joinToString(";") { glyph ->
            val cp = glyph.codePointAt(0)
            val measured = runCatching { textPaint?.measureText(glyph) }.getOrNull()
            val cells = WcWidth.width(cp)
            val expectedCellWidth = baseCellWidth * cells
            val scaleToCell = if (measured != null && measured > 0f) expectedCellWidth / measured else null
            val bounds = android.graphics.Rect()
            val boundsText = runCatching {
                textPaint?.getTextBounds(glyph, 0, glyph.length, bounds)
                "bounds=${bounds.left},${bounds.top},${bounds.right},${bounds.bottom};ink=${bounds.width()}x${bounds.height()}"
            }.getOrDefault("bounds=unavailable")
            val hasGlyph = runCatching { textPaint?.hasGlyph(glyph) }.getOrNull()
            "${glyph}(U+${cp.toString(16).uppercase(Locale.US)}):measured=${measured};cells=${cells};cellTarget=${expectedCellWidth};scaleToCell=${scaleToCell};${boundsText};hasGlyph=${hasGlyph}"
        }
        // Use Termux's public metric accessors. Private field names are changed by R8
        // in release builds, so reflection against mFontWidth/mFontLineSpacing is unreliable.
        val rendererFontWidth = runCatching { view.mRenderer?.getFontWidth() }.getOrNull()
        val rendererLineSpacing = runCatching { view.mRenderer?.getFontLineSpacing() }.getOrNull()
        // R8 can rename Termux renderer fields in release builds. Record only
        // primitive numeric fields so the real cell metrics remain inspectable
        // without dumping renderer objects or unrelated application data.
        val rendererNumericFields = runCatching {
            val values = mutableListOf<String>()
            var type: Class<*>? = view.mRenderer?.javaClass
            while (type != null && type != Any::class.java) {
                type.declaredFields.forEach { field ->
                    val fieldType = field.type
                    if (fieldType == java.lang.Float.TYPE || fieldType == java.lang.Double.TYPE ||
                        fieldType == java.lang.Integer.TYPE || fieldType == java.lang.Long.TYPE ||
                        Number::class.java.isAssignableFrom(fieldType)
                    ) {
                        runCatching {
                            field.isAccessible = true
                            values += "${type?.simpleName}.${field.name}=${field.get(view.mRenderer)}"
                        }
                    }
                }
                type = type.superclass
            }
            values.joinToString(",").ifBlank { "none" }
        }.getOrElse { "unavailable:${it.javaClass.simpleName}" }
        val candidateWidths = listOf(
            "requested" to terminalTypeface,
            "default" to android.graphics.Typeface.DEFAULT,
            "sans-serif" to android.graphics.Typeface.create("sans-serif", android.graphics.Typeface.NORMAL),
            "system-ui" to android.graphics.Typeface.create("system-ui", android.graphics.Typeface.NORMAL),
            "monospace" to android.graphics.Typeface.MONOSPACE
        ).joinToString(";") { (name, typeface) ->
            val paint = android.graphics.Paint(textPaint ?: android.graphics.Paint()).apply { this.typeface = typeface }
            "$name:i=${paint.measureText("iiiiiiiiii")};W=${paint.measureText("WWWWWWWWWW")};" +
                "CJK=${paint.measureText("中文測試")};typeface=${typeface};style=${typeface.style}"
        }
        val renderer = view.mRenderer
        val fontSource = if (terminalTypeface == Typeface.MONOSPACE) "system-monospace-fallback" else "SarasaTermTC-Regular.ttf"
        val diagnostic = "stage=apply; view=${view.width}x${view.height}; fontSource=${fontSource}; rendererClass=${renderer?.javaClass?.name}; " +
            "rendererTypeface=${rendererTypeface}; paintTypeface=${paintTypeface}; " +
            "requestedTypeface=${terminalTypeface}; rendererMatch=${rendererTypeface == terminalTypeface}; " +
            "paintMatch=${paintTypeface == terminalTypeface}; rendererFontWidth=${rendererFontWidth}; " +
            "rendererLineSpacing=${rendererLineSpacing}; " +
            "rendererNumericFields=[$rendererNumericFields]; baseCellWidth=${baseCellWidth}; " +
            "$metricSummary; glyphs=[$glyphs]; candidates=[$candidateWidths]"
        android.util.Log.i("DroidPyFont", diagnostic)
        // Also persist in DroidPy's own native log so users do not need a separate
        // Android Logcat filter to provide font diagnostics.
        terminalHost.logDiagnostic("DroidPyFont", diagnostic)
        if (rendererTypeface != terminalTypeface || paintTypeface != terminalTypeface) {
            val warning = "PTY renderer/Canvas Paint does not hold the requested system typeface"
            android.util.Log.e("DroidPyFont", warning)
            terminalHost.logDiagnostic("DroidPyFont", "WARNING: $warning")
        }
    }
    val terminalForeground = MaterialTheme.colorScheme.onBackground
    val zh = locale == "zh-TW" || locale == "zh-CN"
    val ja = locale == "ja"
    val title = when { zh -> "原生終端機"; ja -> "ネイティブ端末"; else -> "Native terminal" }
    val readyLabel = when { zh -> "正在啟動 PTY…"; ja -> "PTY を起動中…"; else -> "Starting PTY…" }
    val runningLabel = when { zh -> "PTY 已連線"; ja -> "PTY 接続済み"; else -> "PTY connected" }
    val endedLabel = when { zh -> "工作階段已結束"; ja -> "セッション終了"; else -> "Session ended" }
    val busyLabel = when { zh -> "目前有其他 Termux 程序正在執行"; ja -> "別の Termux プロセスが実行中です"; else -> "Another Termux process is already running" }
    val unavailableLabel = when { zh -> "無法啟動原生 PTY"; ja -> "ネイティブ PTY を起動できません"; else -> "Unable to start native PTY" }

    var session by remember(terminalHost) { mutableStateOf<TerminalSession?>(null) }
    // Keep VT protocol/input in Termux; render its transcript with Android's proportional system font.
    var terminalTranscript by remember(terminalHost) { mutableStateOf("") }
    var terminalStyledTranscript by remember(terminalHost) { mutableStateOf(AnnotatedString("")) }
    var terminalClearGeneration by remember(terminalHost) { mutableStateOf(0) }
    val transcriptScrollState = rememberScrollState()
    val transcriptHorizontalScrollState = rememberScrollState()
    LaunchedEffect(terminalTranscript) {
        if (terminalTranscript.isNotEmpty()) transcriptScrollState.animateScrollTo(transcriptScrollState.maxValue)
    }
    var status by remember(terminalHost) { mutableStateOf(readyLabel) }
    var scriptStartedAtMs by remember { mutableStateOf<Long?>(null) }
    var displayedScriptDurationMs by remember { mutableStateOf<Long?>(null) }
    var elapsedClockMs by remember { mutableStateOf(0L) }
    var terminalCommandStartedAtMs by remember { mutableStateOf<Long?>(null) }
    var nativePromptGeneration by remember(terminalHost) { mutableStateOf(0L) }
    var nativePromptExitCode by remember(terminalHost) { mutableStateOf(-1) }
    var terminalCommandDurationMs by remember { mutableStateOf<Long?>(null) }
    var terminalCommandElapsedMs by remember { mutableStateOf(0L) }
    // Start the terminal activity clock on either user input or fresh PTY output.
    // Do not reset an active clock; the shell prompt marker closes the current interval.
    fun startTerminalActivityTimer() {
        if (scriptStartedAtMs == null && terminalCommandStartedAtMs == null) {
            terminalCommandStartedAtMs = SystemClock.elapsedRealtime()
            terminalCommandDurationMs = null
        }
    }
    LaunchedEffect(terminalCommandStartedAtMs) {
        val startedAt = terminalCommandStartedAtMs ?: return@LaunchedEffect
        while (true) {
            terminalCommandElapsedMs = (SystemClock.elapsedRealtime() - startedAt).coerceAtLeast(0L)
            delay(250)
        }
    }
    LaunchedEffect(isScriptRunning) {
        if (isScriptRunning) {
            val startedAt = SystemClock.elapsedRealtime()
            scriptStartedAtMs = startedAt
            displayedScriptDurationMs = null
            while (true) {
                elapsedClockMs = (SystemClock.elapsedRealtime() - startedAt).coerceAtLeast(0L)
                delay(250)
            }
        } else {
            scriptStartedAtMs?.let { startedAt ->
                displayedScriptDurationMs =
                    (SystemClock.elapsedRealtime() - startedAt).coerceAtLeast(0L)
            }
            scriptStartedAtMs = null
        }
    }
    val visibleScriptDurationMs = if (scriptStartedAtMs != null) elapsedClockMs else displayedScriptDurationMs
    val visibleTerminalCommandDurationMs = if (scriptStartedAtMs != null) null
        else terminalCommandStartedAtMs?.let { terminalCommandElapsedMs } ?: terminalCommandDurationMs
    var errorText by remember(terminalHost) { mutableStateOf<String?>(null) }
    var showLogsDialog by remember { mutableStateOf(false) }
    var pythonInitializeBusy by remember(session) { mutableStateOf(false) }
    var showBackupRestoreDialog by remember { mutableStateOf(false) }
    var backupRestoreDescription by remember { mutableStateOf("") }
    var backupRestoreBusy by remember { mutableStateOf(false) }
    // Package restoration is a terminal operation rather than a user Python
    // script, but it participates in both existing elapsed-time systems.
    // The terminal-command clock is closed explicitly when the streamed restore ends.
    LaunchedEffect(backupRestoreBusy) {
        if (backupRestoreBusy) {
            val startedAt = scriptStartedAtMs ?: return@LaunchedEffect
            while (true) {
                elapsedClockMs = (SystemClock.elapsedRealtime() - startedAt).coerceAtLeast(0L)
                delay(250)
            }
        }
    }
    var backupRestoreResult by remember { mutableStateOf("") }
    var packageOutput by remember { mutableStateOf("") }
    var logContent by remember { mutableStateOf("尚未載入日誌") }
    var loadingLogs by remember { mutableStateOf(false) }
    val exportLogsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/zip")
    ) { destination ->
        if (destination != null) {
            loadingLogs = true
            scope.launch {
                try {
                    writeDiagnosticArchive(context, destination, runtimeGateway)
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
    var terminalViewReady by remember(terminalHost) { mutableStateOf(false) }
    var isTerminalSelectingText by remember(terminalHost, session) { mutableStateOf(false) }
    var pythonConnected by remember(terminalHost) { mutableStateOf(false) }
    val terminalInputHostRef = remember { mutableStateOf<DroidPyTerminalInputHost?>(null) }
    fun enforceTransparentTerminalBackground(activeSession: TerminalSession?) {
        val terminalView = terminalViewRef.value
        terminalView?.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        activeSession?.getEmulator()?.mColors?.mCurrentColors?.let { colors ->
            // Keep ordinary terminal text aligned with the active DroidPy theme,
            // but preserve Termux's ANSI palette. Programs such as Python scripts
            // rely on indexed ANSI colors (including bright 90-97 colors) for
            // rainbow output, syntax highlighting and status indicators.
            // Flattening every indexed color here silently disabled all ANSI colors.
            colors[TextStyle.COLOR_INDEX_BACKGROUND] = android.graphics.Color.TRANSPARENT
            colors[TextStyle.COLOR_INDEX_FOREGROUND] = terminalForeground.toArgb()
        }
        terminalView?.invalidate()
    }
    // A recreated PTY session has a fresh scrollback; reset both append cursors
    // with the session so the visible transcript is restored into that one terminal.
    var lastExternalOutput by remember(terminalHost, session) { mutableStateOf("") }
    var lastPackageOutput by remember(terminalHost, session) { mutableStateOf("") }
    val sessionClient = remember(terminalHost) {
        object : TerminalSessionClient {
            override fun onTextChanged(changedSession: TerminalSession) {
                // Termux updates scroll position, cursor and transcript state here, not just pixels.
                enforceTransparentTerminalBackground(changedSession)
                changedSession.getEmulator()?.let { emulator ->
                    val updatedTranscript = emulator.screen.transcriptText.orEmpty()
                    if (pythonInitializeBusy && updatedTranscript != terminalTranscript) {
                        val delta = if (updatedTranscript.startsWith(terminalTranscript)) {
                            updatedTranscript.substring(terminalTranscript.length)
                        } else {
                            updatedTranscript.takeLast(4000)
                        }
                        if (delta.isNotBlank()) terminalHost.logDiagnostic("InitOutput", redactDiagnosticText(delta.takeLast(4000)))
                    }
                    if (updatedTranscript != terminalTranscript) {
                        // Output is activity too: commands, interactive programs and
                        // background PTY output must all activate the toolbar timer.
                        startTerminalActivityTimer()
                    }
                    terminalTranscript = updatedTranscript
                    terminalStyledTranscript = buildStyledTerminalTranscript(emulator)
                }
                terminalViewRef.value?.onScreenUpdated()
            }
            override fun onTitleChanged(changedSession: TerminalSession) {
                val terminalTitle = changedSession.getTitle().orEmpty()
                if (pythonInitializeBusy || terminalTitle.startsWith("DROIDPY_PROMPT:")) {
                    terminalHost.logDiagnostic(
                        "TerminalTitle",
                        "title=${terminalTitle.take(180)}; pid=${changedSession.getPid()}; " +
                            "promptGeneration=$nativePromptGeneration; initBusy=$pythonInitializeBusy"
                    )
                }
                if (terminalTitle.startsWith("DROIDPY_PROMPT:")) {
                    nativePromptExitCode = terminalTitle.substringAfterLast(':').toIntOrNull() ?: -1
                    nativePromptGeneration += 1L
                    terminalCommandStartedAtMs?.let { startedAt ->
                        terminalCommandDurationMs = (SystemClock.elapsedRealtime() - startedAt).coerceAtLeast(0L)
                    }
                    terminalCommandStartedAtMs = null
                    status = runningLabel
                } else {
                    terminalTitle.takeIf { it.isNotBlank() }?.let { status = it.take(80) }
                }
            }
            override fun onSessionFinished(finishedSession: TerminalSession) {
                // A dead interactive shell does not mean the Python installation is gone.
                // Re-check the interpreter independently from the PTY lifecycle.
                status = endedLabel
                scope.launch {
                    val health = runCatching { runtimeGateway.pythonHealth() }.getOrNull()
                    pythonConnected = health?.optBoolean("hasPython") == true
                    terminalHost.logDiagnostic(
                        "PythonStatus",
                        "Terminal shell ended; pythonReady=$pythonConnected; " +
                            "healthResponse=${health != null}; shellPid=${finishedSession.getPid()}"
                    )
                }
            }
            override fun onCopyTextToClipboard(session: TerminalSession, text: String) {
                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                clipboard.setPrimaryClip(ClipData.newPlainText("DroidPy terminal", text))
                Log.i("DroidPyTerminalCopy", "Native selection copied chars=${text.length}")
                android.widget.Toast.makeText(context, "已複製終端機文字", android.widget.Toast.LENGTH_SHORT).show()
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
                val host = terminalInputHostRef.value ?: return
                host.requestTerminalInput()
            }
            // Android Back is owned by the workspace BackHandler; never inject it into the PTY as ESC.
            override fun shouldBackButtonBeMappedToEscape(): Boolean = false
            override fun shouldEnforceCharBasedInput(): Boolean = true
            override fun shouldUseCtrlSpaceWorkaround(): Boolean = false
            override fun isTerminalViewSelected(): Boolean = true
            // Track Termux's native selection mode so compact copy/paste actions appear in the toolbar.
            // Selection remains inside TerminalView; do not draw a full-pane Compose selection overlay.
            override fun copyModeChanged(copyMode: Boolean) { isTerminalSelectingText = copyMode }
            override fun onKeyDown(keyCode: Int, e: AndroidKeyEvent, session: TerminalSession): Boolean = false
            override fun onKeyUp(keyCode: Int, e: AndroidKeyEvent): Boolean = false
            override fun onLongPress(event: MotionEvent): Boolean = false
            // No auxiliary Ctrl/Alt/Shift/Fn toolbar: use the Android keyboard directly.
            override fun readControlKey(): Boolean = false
            override fun readAltKey(): Boolean = false
            override fun readShiftKey(): Boolean = false
            override fun readFnKey(): Boolean = false
            override fun onCodePoint(codePoint: Int, ctrlDown: Boolean, session: TerminalSession): Boolean {
                // Any typed character is terminal activity, even before Enter is pressed.
                startTerminalActivityTimer()
                // While Python is running, hardware-keyboard input belongs to its PTY, not the shell PTY.
                if (scriptRunningState.value) {
                    val input = String(Character.toChars(codePoint))
                    if (terminalHost.writeActivePythonInput(input)) return true
                }
                // Enter submits an interactive shell command; the prompt marker ends its timer.
                if (codePoint == 10 || codePoint == 13) {
                    startTerminalActivityTimer()
                }
                return false
            }
            override fun onEmulatorSet() {
                terminalViewRef.value?.post {
                    val activeView = terminalViewRef.value
                    enforceTransparentTerminalBackground(session)
                    // Termux may rebuild its renderer when the emulator is attached.
                    // Reapply and verify the Android system typeface only after that rebuild.
                    applyTerminalTypography(activeView)
                    activeView?.mEmulator?.let { emulator ->
                        val columns = emulator.mColumns
                        val rows = emulator.mRows
                        if (columns > 0 && rows > 0) terminalSizeCallback.value(columns, rows)
                    }
                    activeView?.onScreenUpdated()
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

    DisposableEffect(terminalHost, session) {
        // Capture the session belonging to this exact effect instance.
        // Reading the delegated state inside onDispose can observe the NEW session
        // while disposing the previous (null) effect, killing a PTY immediately
        // after it is created and registered.
        val sessionToRelease = session
        onDispose { sessionToRelease?.let(terminalHost::finishSession) }
    }

    LaunchedEffect(session, terminalForeground, workspaceTransparency, enable3dBg) {
        // Re-apply colors when the user switches theme or glass transparency.
        enforceTransparentTerminalBackground(session)
    }

    LaunchedEffect(session, initializePythonOnDemand) {
        Log.i("DroidPyInit", "Terminal init effect started requested=$initializePythonOnDemand sessionReady=${session != null}")
        val activeSession = session ?: return@LaunchedEffect
        while (true) {
            val pid = activeSession.getPid()
            if (pid > 0) {
                terminalHost.registerPid(activeSession, pid)
                enforceTransparentTerminalBackground(activeSession)
                terminalViewReady = true
                status = runningLabel
                try {
                    val health = runtimeGateway.pythonHealth()
                    // Python readiness is determined by the interpreter health probe.
                    // The terminal shell PID is a separate lifecycle signal.
                    pythonConnected = health.optBoolean("hasPython")
                    terminalHost.logDiagnostic(
                        "PythonStatus",
                        "Startup health: pythonReady=$pythonConnected; pythonVersion=${health.optString("pythonVersion")}; " +
                            "shellPid=${activeSession.getPid()}; requested=$initializePythonOnDemand"
                    )
                    Log.i("DroidPyInit", "Terminal health check hasPython=${health.optBoolean("hasPython")} connected=$pythonConnected requested=$initializePythonOnDemand pid=${activeSession.getPid()}")
                    suspend fun inspectBackupAndPrompt(): Boolean {
                        val backup = try {
                            runtimeGateway.packageBackupStatus()
                        } catch (backupError: Exception) {
                            errorText = "讀取套件備份狀態失敗：" + (backupError.message ?: backupError.javaClass.simpleName)
                            return false
                        }
                        val missingPip = backup.optJSONArray("missingPipPackages")?.length() ?: 0
                        val missingPkg = backup.optJSONArray("missingPkgPackages")?.length() ?: 0
                        val pipComplete = backup.optBoolean("pipInventoryComplete")
                        val pkgComplete = backup.optBoolean("pkgInventoryComplete")
                        val backedPip = backup.optJSONArray("pipPackages")?.length() ?: 0
                        val backedPkg = backup.optJSONArray("pkgPackages")?.length() ?: 0
                        if (!backup.optBoolean("hasStoragePermission")) {
                            errorText = "尚未授予共用儲存空間存取權限，自動備份目前無法在清除 App 資料後保留。"
                        } else if (!backup.optBoolean("durableBackupAvailable")) {
                            errorText = "尚未確認共用儲存空間中的套件備份；請保持儲存空間權限開啟。"
                        }
                        val shouldPrompt = backup.optBoolean("hasBackup") && (
                            (pipComplete && missingPip > 0) ||
                            (pkgComplete && missingPkg > 0) ||
                            (!pipComplete && backedPip > 0) ||
                            (!pkgComplete && backedPkg > 0)
                        )
                        if (shouldPrompt) {
                            backupRestoreDescription = buildString {
                                append("偵測到先前自動備份的套件。")
                                if (missingPip > 0) append("\n缺少 Python／pip 套件：").append(missingPip).append(" 項")
                                else if (!pipComplete && backedPip > 0) append("\n已備份 Python／pip 套件：").append(backedPip).append(" 項（將在 Python 基礎環境安裝後恢復）")
                                if (missingPkg > 0) append("\n缺少 Termux 系統套件：").append(missingPkg).append(" 項")
                                else if (!pkgComplete && backedPkg > 0) append("\n已備份 Termux 系統套件：").append(backedPkg).append(" 項（目前清單不完整，恢復時會先安裝 Python 基礎套件）")
                                if (!pythonConnected) append("\n\nPython 尚未初始化；恢復程序會先安裝 Python 和 pip，再恢復備份套件。")
                                append("\n\n是否立即恢復？現有套件和使用者檔案不會被清除。")
                            }
                            backupRestoreResult = ""
                            showBackupRestoreDialog = true
                            return true
                        }
                        if (pythonConnected && pipComplete && pkgComplete) {
                            runCatching { runtimeGateway.savePackageBackup() }
                        }
                        return false
                    }

                    if (pythonConnected) {
                        if (!inspectBackupAndPrompt()) onPythonInitialized()
                    } else if (initializePythonOnDemand && !pythonInitializeBusy) {
                        Log.i("DroidPyInit", "Starting Python initialization in attached native PTY")
                        pythonInitializeBusy = true
                        onRequestTerminal()
                        try {
                            // Run initialization inside the exact PTY already attached to TerminalView.
                            // PROMPT_COMMAND reports completion and the real shell exit code through an OSC title.
                            val promptGenerationBefore = nativePromptGeneration
                            val initStartedAtMs = System.currentTimeMillis()
                            val transcriptBefore = activeSession.getEmulator()?.screen?.transcriptText.orEmpty()
                            terminalHost.logDiagnostic(
                                "Init",
                                "Python initialization started; transport=RuntimeGateway; shellPid=${activeSession.getPid()}; " +
                                    "dpkgStatus=\$PREFIX/var/lib/dpkg/status; promptGeneration=$promptGenerationBefore"
                            )
                            // Show only normal package-manager progress and Python/pip results.
                            // Detailed failure diagnostics remain in the native diagnostic log.
                            val initializationCommand =
                                "pkg update -y && pkg install -y python python-pip && " +
                                "python --version && python -m pip --version && " +
                                "mkdir -p \"${'$'}PREFIX/var/lib/droidpy\" && " +
                                "touch \"${'$'}PREFIX/var/lib/droidpy/python-initialized\"; " +
                                "droidpy_init_status=${'$'}?; " +
                                "if [ \"${'$'}droidpy_init_status\" -eq 0 ]; then true; else false; fi\n"
                            val commandBytes = initializationCommand.toByteArray(Charsets.UTF_8)
                            val activeEmulator = activeSession.getEmulator()
                            terminalHost.logDiagnostic(
                                "Init",
                                "PTY dispatch preflight: bytes=${commandBytes.size}; shellPid=${activeSession.getPid()}; " +
                                    "sessionPidMatches=${activeSession === session}; emulatorReady=${activeEmulator != null}; " +
                                    "promptGeneration=$nativePromptGeneration"
                            )
                            Log.i("DroidPyInit", "Initialization command prepared bytes=${commandBytes.size}; shellPid=${activeSession.getPid()}; emulatorReady=${activeEmulator != null}; timeoutMs=900000")
                            terminalHost.logDiagnostic("Init", "Writing initialization command to attached native PTY")
                            activeSession.write(commandBytes, 0, commandBytes.size)
                            terminalHost.logDiagnostic("Init", "PTY write call returned; awaiting terminal output and prompt marker")
                            var promptWaitMs = 0
                            var lastProgressLogMs = initStartedAtMs
                            var lastObservedTranscript = transcriptBefore
                            while (nativePromptGeneration == promptGenerationBefore &&
                                activeSession.getPid() > 0 && promptWaitMs < 900_000
                            ) {
                                delay(250L)
                                promptWaitMs += 250
                                val now = System.currentTimeMillis()
                                val currentTranscript = activeSession.getEmulator()?.screen?.transcriptText.orEmpty()
                                if (currentTranscript != lastObservedTranscript) {
                                    val delta = if (currentTranscript.startsWith(lastObservedTranscript)) {
                                        currentTranscript.substring(lastObservedTranscript.length)
                                    } else {
                                        currentTranscript.takeLast(4000)
                                    }
                                    if (delta.isNotBlank()) {
                                        terminalHost.logDiagnostic("InitOutput", redactDiagnosticText(delta.takeLast(4000)))
                                    }
                                    lastObservedTranscript = currentTranscript
                                    lastProgressLogMs = now
                                } else if (now - lastProgressLogMs >= 10_000L) {
                                    terminalHost.logDiagnostic(
                                        "Init",
                                        "PTY initialization still running; elapsedMs=${now - initStartedAtMs}; " +
                                            "shellPid=${activeSession.getPid()}; transcriptChars=${currentTranscript.length}; " +
                                            "promptGeneration=${nativePromptGeneration}; title=${activeSession.getTitle().orEmpty().take(100)}"
                                    )
                                    lastProgressLogMs = now
                                }
                            }
                            if (nativePromptGeneration == promptGenerationBefore) {
                                val elapsed = System.currentTimeMillis() - initStartedAtMs
                                val snapshot = activeSession.getEmulator()?.screen?.transcriptText.orEmpty()
                                terminalHost.logDiagnostic(
                                    "Init",
                                    "Initialization timed out after ${elapsed}ms; shellPid=${activeSession.getPid()}; " +
                                        "promptGenerationBefore=$promptGenerationBefore; currentGeneration=$nativePromptGeneration"
                                )
                                terminalHost.logDiagnostic("InitOutput", redactDiagnosticText(snapshot.takeLast(12000)))
                                error("等待 Termux Shell 完成初始化逾時；PTY 仍保留，沒有啟動第二個輸出程序")
                            }
                            val exitCode = nativePromptExitCode
                            val elapsed = System.currentTimeMillis() - initStartedAtMs
                            val transcriptAfter = activeSession.getEmulator()?.screen?.transcriptText.orEmpty()
                            val newOutput = if (transcriptAfter.length >= transcriptBefore.length &&
                                transcriptAfter.startsWith(transcriptBefore)
                            ) transcriptAfter.substring(transcriptBefore.length) else transcriptAfter
                            val diagnosticOutput = redactDiagnosticText(newOutput.takeLast(18000))
                            terminalHost.logDiagnostic(
                                "Init",
                                "Initialization shell returned; exitCode=$exitCode; durationMs=${elapsed}; " +
                                    "shellPid=${activeSession.getPid()}; promptGenerationBefore=$promptGenerationBefore; " +
                                    "promptGenerationAfter=$nativePromptGeneration"
                            )
                            terminalHost.logDiagnostic("InitOutput", diagnosticOutput.ifBlank {
                                "Terminal produced no capturable initialization output"
                            })
                            Log.i("DroidPyInit", "Native PTY prompt received exitCode=$exitCode durationMs=${elapsed} outputChars=${diagnosticOutput.length}")
                            val initialized = runtimeGateway.pythonHealth()
                            terminalHost.logDiagnostic(
                                "Init",
                                "Post-init health: hasPython=${initialized.optBoolean("hasPython")}; " +
                                    "shellPid=${activeSession.getPid()}; healthPayload=${initialized}"
                            )
                            // Do not couple Python readiness to the interactive shell PID.
                            // The health endpoint verifies the marker, dpkg state and a real interpreter launch.
                            pythonConnected = initialized.optBoolean("hasPython")
                            terminalHost.logDiagnostic(
                                "PythonStatus",
                                "Initialization result: exitCode=$exitCode; pythonReady=$pythonConnected; " +
                                    "pythonVersion=${initialized.optString("pythonVersion")}; " +
                                    "shellPid=${activeSession.getPid()}; shellAlive=${activeSession.getPid() > 0}"
                            )
                            if (exitCode != 0 || !pythonConnected) error("初始化未完成（exit code $exitCode）")
                            terminalHost.logDiagnostic("Init", "Python initialization succeeded")
                            if (!inspectBackupAndPrompt()) onPythonInitialized()
                        } catch (error: Exception) {
                            Log.e("DroidPyInit", "Python initialization failed", error)
                            pythonConnected = false
                            errorText = "Python 初始化失敗：" + (error.message ?: error.javaClass.simpleName)
                        } finally { pythonInitializeBusy = false }
                    } else {
                        inspectBackupAndPrompt()
                    }
                } catch (error: Exception) {
                    pythonConnected = false
                    errorText = "Python 環境檢查失敗：" + (error.message ?: error.javaClass.simpleName)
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
            // One transparent legacy-style toolbar: status and the three original actions.
            Row(
                Modifier.fillMaxWidth().height(36.dp).padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
            ) {
                Text(
                    when {
                        zh && pythonConnected -> "Python 已連接"
                        zh -> "Python 未連接"
                        ja && pythonConnected -> "Python 接続済み"
                        ja -> "Python 未接続"
                        pythonConnected -> "Python connected"
                        else -> "Python disconnected"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (pythonConnected) Color(0xFF35B86B) else Color(0xFFE05A5A),
                    modifier = Modifier.weight(1f)
                )
                (visibleTerminalCommandDurationMs ?: visibleScriptDurationMs)?.let { duration ->
                    Text(
                        formatElapsedDuration(duration),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = terminalCodeFontFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                        maxLines = 1,
                        modifier = Modifier.padding(end = 6.dp)
                    )
                }
                if (isTerminalSelectingText) {
                    TextButton(
                        onClick = {
                            val clip = (context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager)
                                .primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                            if (clip.isNotEmpty()) session?.getEmulator()?.paste(clip)
                            terminalViewRef.value?.stopTextSelectionMode()
                            isTerminalSelectingText = false
                        },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 7.dp, vertical = 2.dp)
                    ) { Text("貼上", style = MaterialTheme.typography.labelSmall) }
                    TextButton(
                        onClick = {
                            terminalViewRef.value?.stopTextSelectionMode()
                            isTerminalSelectingText = false
                        },
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 7.dp, vertical = 2.dp)
                    ) { Text("完成", style = MaterialTheme.typography.labelSmall) }
                }
                IconButton(onClick = {
                    // Copy the complete Termux scrollback independently of long-press selection.
                    val fullOutput = session?.getEmulator()?.screen?.transcriptText.orEmpty()
                    if (fullOutput.isNotBlank()) {
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("DroidPy terminal output", fullOutput))
                        android.widget.Toast.makeText(context, "完整終端機輸出已複製", android.widget.Toast.LENGTH_SHORT).show()
                    } else {
                        android.widget.Toast.makeText(context, "目前沒有可複製的終端機輸出", android.widget.Toast.LENGTH_SHORT).show()
                    }
                }, modifier = Modifier.size(36.dp).clip(RoundedCornerShape(12.dp))) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = "複製全部輸出",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = {
                    showLogsDialog = true
                    loadingLogs = true
                    scope.launch {
                        try { logContent = fetchBridgeLogs(runtimeGateway) }
                        catch (error: Exception) { logContent = "讀取日誌失敗：${error.message}" }
                        finally { loadingLogs = false }
                    }
                }, modifier = Modifier.size(36.dp).clip(RoundedCornerShape(12.dp))) {
                    Icon(Icons.Outlined.Description, contentDescription = "日誌",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = {
                    // Python output is streamed from a separate PTY and injected into
                    // this emulator. Clearing the shell PTY with Ctrl-L/Form Feed does
                    // not clear that stream, the Compose snapshot, or package output.
                    val emulator = session?.getEmulator()
                    if (emulator != null) {
                        val clear = "\u001b[3J\u001b[2J\u001b[H".toByteArray(Charsets.UTF_8)
                        emulator.append(clear, clear.size)
                        terminalTranscript = emulator.screen.transcriptText.orEmpty()
                        terminalStyledTranscript = buildStyledTerminalTranscript(emulator)
                    } else {
                        terminalTranscript = ""
                        terminalStyledTranscript = AnnotatedString("")
                    }
                    if (!isScriptRunning) {
                        displayedScriptDurationMs = null
                        elapsedClockMs = 0L
                    }
                    if (terminalCommandStartedAtMs == null) terminalCommandDurationMs = null
                    packageOutput = ""
                    lastExternalOutput = externalOutput
                    terminalClearGeneration++
                    onClearOutput()
                    terminalViewRef.value?.onScreenUpdated()
                    scope.launch {
                        transcriptScrollState.scrollTo(0)
                        transcriptHorizontalScrollState.scrollTo(0)
                    }
                }, modifier = Modifier.size(36.dp).clip(RoundedCornerShape(12.dp))) {
                    Box(Modifier.size(16.dp), contentAlignment = Alignment.Center) {
                        val clearIconTint = MaterialTheme.colorScheme.onSurfaceVariant
                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "清除",
                            tint = clearIconTint, modifier = Modifier.fillMaxSize())
                        // Match the old DroidPy clear glyph: two short inner bin slats.
                        Canvas(Modifier.fillMaxSize()) {
                            val stroke = 1.05.dp.toPx()
                            val top = size.height * 0.39f
                            val bottom = size.height * 0.72f
                            listOf(0.43f, 0.59f).forEach { x ->
                                drawLine(
                                    color = clearIconTint,
                                    start = Offset(size.width * x, top),
                                    end = Offset(size.width * x, bottom),
                                    strokeWidth = stroke,
                                    cap = StrokeCap.Round
                                )
                            }
                        }
                    }
                }
                if (showExecutionControls) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(0.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isScriptRunning) {
                        TextButton(
                            onClick = onPauseOrResumeScript,
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Icon(if (isScriptPaused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                                    contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
                                Text(if (isScriptPaused) "繼續" else "暫停", color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                            }
                        }
                    }
                    TextButton(
                        onClick = onRunOrStopScript,
                        enabled = isScriptRunning || session?.getPid()?.let { it > 0 } == true,
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 5.dp, vertical = 2.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                            Icon(if (isScriptRunning) Icons.Outlined.Stop else Icons.Outlined.PlayArrow,
                                contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(15.dp))
                            Text(if (isScriptRunning) "停止" else "執行",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                maxLines = 1)
                        }
                    }
                }
                }
            }
            Box(
                modifier = Modifier.fillMaxWidth().weight(1f)
                    .heightIn(min = 0.dp)
                    .padding(horizontal = 3.dp)
                    .clipToBounds()
            ) {
                // Render through Termux's own VT cell renderer. Do not flatten the
                // terminal grid into Android TextView text: proportional layout wraps
                // package-manager output and makes terminal columns look space-padded.
                AndroidView(
                    modifier = Modifier.fillMaxSize()
                        .alpha(if (terminalViewReady && session?.getPid()?.let { it > 0 } == true) 1f else 0f),
                    factory = { viewContext ->
                        val terminalView = TerminalView(viewContext, null).apply {
                            setTerminalViewClient(viewClient)
                            setTextSize(terminalTextSizePx)
                            setTypeface(terminalTypeface)
                            setBackgroundColor(android.graphics.Color.TRANSPARENT)
                            isClickable = true
                            addOnLayoutChangeListener { view, _, _, _, _, _, _, _, _ ->
                                val measuredTerminalView = view as? TerminalView
                                val emulator = measuredTerminalView?.mEmulator
                                val columns = emulator?.mColumns ?: 0
                                val rows = emulator?.mRows ?: 0
                                if (columns > 0 && rows > 0) terminalSizeCallback.value(columns, rows)
                                // First apply after Android has assigned the actual
                                // view bounds; the initial 0x0 pass is intentionally skipped.
                                if (measuredTerminalView != null &&
                                    measuredTerminalView.width > 0 && measuredTerminalView.height > 0
                                ) {
                                    applyTerminalTypography(measuredTerminalView)
                                }
                            }
                        }
                        val host = DroidPyTerminalInputHost(
                            viewContext,
                            terminalView,
                            { session },
                            inputDispatcher = { text, _ ->
                                scriptRunningState.value && terminalHost.writeActivePythonInput(text)
                            }
                        ).apply { setBackgroundColor(android.graphics.Color.TRANSPARENT) }
                        terminalViewRef.value = terminalView
                        terminalInputHostRef.value = host
                        host
                    },
                    update = { host ->
                        terminalViewRef.value = host.terminalView
                        terminalInputHostRef.value = host
                        host.setBackgroundColor(android.graphics.Color.TRANSPARENT)
                        host.terminalView.setBackgroundColor(android.graphics.Color.TRANSPARENT)
                        host.terminalView.setTextSize(terminalTextSizePx)
                        host.terminalView.setTypeface(terminalTypeface)
                        session?.let { active ->
                            if (host.terminalView.mTermSession !== active) host.terminalView.attachSession(active)
                        }
                        // The input host can replace the AndroidView's renderer instance.
                        applyTerminalTypography(host.terminalView)
                    }
                )
            }

            // Create the PTY only after the native Termux view is attached.
            LaunchedEffect(terminalHost, terminalViewRef.value) {
                val terminalView = terminalViewRef.value ?: return@LaunchedEffect
                val active = session
                if (active != null) {
                    if (terminalView.mTermSession !== active) terminalView.attachSession(active)
                    return@LaunchedEffect
                }
                try {
                    terminalViewReady = false
                    val created = terminalHost.createSession(sessionClient)
                    if (created == null) {
                        errorText = busyLabel
                    } else {
                        session = created
                        terminalView.attachSession(created)
                        enforceTransparentTerminalBackground(created)
                        created.getEmulator()?.let { emulator ->
                            terminalTranscript = emulator.screen.transcriptText.orEmpty()
                            terminalStyledTranscript = buildStyledTerminalTranscript(emulator)
                        }
                        terminalView.onScreenUpdated()
                        terminalViewReady = created.getPid() > 0
                    }
                } catch (error: Exception) {
                    errorText = error.message ?: unavailableLabel
                }
            }

            // Bridge-produced Python output is still injected into the same VT session,
            // so its line endings and terminal control handling remain consistent.
            LaunchedEffect(externalOutput, session, terminalViewReady, terminalViewRef.value) {
                val activeSession = session ?: return@LaunchedEffect
                val emulator = activeSession.getEmulator() ?: return@LaunchedEffect
                val previous = lastExternalOutput
                val appended = if (externalOutput.startsWith(previous)) {
                    externalOutput.substring(previous.length)
                } else {
                    // A replacement/truncated stream must clear saved scrollback too;
                    // ED2 alone leaves older transcript rows behind in Termux's buffer.
                    val clear = "\u001b[3J\u001b[2J\u001b[H".toByteArray(Charsets.UTF_8)
                    emulator.append(clear, clear.size)
                    externalOutput
                }
                if (appended.isNotEmpty()) {
                    // LF advances the VT cursor vertically but does not necessarily return
                    // it to column zero. DroidPy's run/finish markers are composed with
                    // '\n'; without CRLF, the following Python output starts at the
                    // marker's final column and long frames wrap at the right edge.
                    // Normalize LF only, preserving intentional standalone CR progress updates
                    // and avoiding duplicate CR when a streamed chunk already contains CRLF.
                    val terminalSafeOutput = buildString(appended.length + 8) {
                        appended.forEachIndexed { index, character ->
                            val precededByCarriageReturn = if (index == 0) previous.endsWith('\r')
                                else appended[index - 1] == '\r'
                            if (character == '\n' && !precededByCarriageReturn) append('\r')
                            append(character)
                        }
                    }
                    val bytes = terminalSafeOutput.toByteArray(Charsets.UTF_8)
                    emulator.append(bytes, bytes.size)
                    lastExternalOutput = externalOutput
                    terminalTranscript = emulator.screen.transcriptText.orEmpty()
                    terminalStyledTranscript = buildStyledTerminalTranscript(emulator)
                    terminalViewRef.value?.onScreenUpdated()
                }
            }

            errorText?.let {
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

        }
    }

    if (showLogsDialog) {
        AlertDialog(
            onDismissRequest = { showLogsDialog = false },
            title = { Text("日誌") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SelectionContainer {
                        Text(
                            if (loadingLogs) "正在讀取日誌…" else logContent,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp, max = 420.dp)
                                .verticalScroll(rememberScrollState()),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = terminalCodeFontFamily
                        )
                    }
                    Text(
                        "可長按選取文字；也可直接複製全部日誌。",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            },
            confirmButton = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TextButton(
                            modifier = Modifier.weight(1f),
                            onClick = {
                                val textToCopy = logContent
                                if (textToCopy.isNotBlank() && !loadingLogs) {
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("DroidPy logs", textToCopy))
                                    android.widget.Toast.makeText(context, "完整日誌已複製", android.widget.Toast.LENGTH_SHORT).show()
                                }
                            },
                            enabled = logContent.isNotBlank() && !loadingLogs
                        ) { Text("複製全部日誌") }
                        TextButton(
                            modifier = Modifier.weight(1f),
                            onClick = {
                                loadingLogs = true
                                scope.launch {
                                    try { logContent = fetchBridgeLogs(runtimeGateway) }
                                    catch (error: Exception) { logContent = "讀取日誌失敗：${error.message}" }
                                    finally { loadingLogs = false }
                                }
                            },
                            enabled = !loadingLogs
                        ) { Text("重新整理") }
                    }
                    TextButton(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            exportLogsLauncher.launch("DroidPy-Diagnostics-${java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.US).format(java.util.Date())}.zip")
                        },
                        enabled = !loadingLogs
                    ) { Text("匯出完整診斷包（含套件清單）") }
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = {
                        scope.launch {
                            try {
                                runtimeGateway.post("/logs/clear")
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

    if (showBackupRestoreDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!backupRestoreBusy) {
                    showBackupRestoreDialog = false
                    onPythonInitialized()
                }
            },
            title = { Text("偵測到套件備份") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(backupRestoreDescription)
                    if (backupRestoreResult.isNotBlank()) {
                        Text(backupRestoreResult, color = MaterialTheme.colorScheme.error)
                    }
                    if (backupRestoreBusy) Text("正在恢復套件，請稍候…")
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !backupRestoreBusy,
                    onClick = {
                        // Close the prompt immediately and run the restore as a live
                        // terminal operation instead of keeping progress hidden in a dialog.
                        showBackupRestoreDialog = false
                        backupRestoreBusy = true
                        backupRestoreResult = ""
                        val restoreStartedAt = SystemClock.elapsedRealtime()
                        scriptStartedAtMs = restoreStartedAt
                        displayedScriptDurationMs = null
                        elapsedClockMs = 0L
                        terminalCommandStartedAtMs = restoreStartedAt
                        terminalCommandDurationMs = null
                        val lineEndings = TerminalStreamLineEndingNormalizer()
                        val outputPrefix = DroidPyOutputPrefixNormalizer()
                        fun appendRestoreOutput(chunk: String) {
                            val normalized = lineEndings.normalize(outputPrefix.normalize(chunk))
                            if (normalized.isEmpty()) return
                            session?.getEmulator()?.let { emulator ->
                                val bytes = normalized.toByteArray(Charsets.UTF_8)
                                emulator.append(bytes, bytes.size)
                                terminalTranscript = emulator.screen.transcriptText.orEmpty()
                                terminalStyledTranscript = buildStyledTerminalTranscript(emulator)
                                terminalViewRef.value?.onScreenUpdated()
                            }
                        }
                        appendRestoreOutput("DroidPy 正在恢復套件備份…\r\n")
                        scope.launch {
                            try {
                                val (_, exitCode) = runtimeGateway.restorePackageBackup(::appendRestoreOutput)
                                appendRestoreOutput(lineEndings.normalize(outputPrefix.finish()))
                                appendRestoreOutput(lineEndings.finish())
                                if (exitCode == 0) {
                                    val restoredHealth = runtimeGateway.pythonHealth()
                                    pythonConnected = restoredHealth.optBoolean("hasPython")
                                    if (!pythonConnected) {
                                        appendRestoreOutput("DroidPy Python 尚未通過啟動檢查，請查看上方輸出後重試。\r\n")
                                    } else {
                                        val restoredStatus = runtimeGateway.packageBackupStatus()
                                        val stillMissingPip = restoredStatus.optJSONArray("missingPipPackages")?.length() ?: 0
                                        val stillMissingPkg = restoredStatus.optJSONArray("missingPkgPackages")?.length() ?: 0
                                        val inventoryComplete = restoredStatus.optBoolean("pipInventoryComplete") &&
                                            restoredStatus.optBoolean("pkgInventoryComplete")
                                        if (!inventoryComplete || stillMissingPip + stillMissingPkg > 0) {
                                            val message = if (!inventoryComplete) {
                                                "Python 已就緒，但套件清單尚未完整；請稍後重新嘗試恢復。"
                                            } else {
                                                "仍有套件未恢復：Python／pip $stillMissingPip 項，Termux $stillMissingPkg 項。可重新嘗試。"
                                            }
                                            appendRestoreOutput("DroidPy $message\r\n")
                                        } else {
                                            appendRestoreOutput("DroidPy 套件備份恢復完成。\r\n")
                                            onPythonInitialized()
                                        }
                                    }
                                } else {
                                    appendRestoreOutput("DroidPy 套件備份恢復未完整完成（exit code $exitCode），可稍後重新嘗試。\r\n")
                                }
                            } catch (error: Exception) {
                                appendRestoreOutput("DroidPy 套件備份恢復失敗：${error.message ?: error.javaClass.simpleName}\r\n")
                            } finally {
                                val elapsed = (SystemClock.elapsedRealtime() - restoreStartedAt).coerceAtLeast(0L)
                                terminalCommandDurationMs = elapsed
                                terminalCommandStartedAtMs = null
                                displayedScriptDurationMs = elapsed
                                elapsedClockMs = elapsed
                                scriptStartedAtMs = null
                                backupRestoreBusy = false
                            }
                        }
                    }
                ) { Text("立即恢復") }
            },
            dismissButton = {
                TextButton(
                    enabled = !backupRestoreBusy,
                    onClick = {
                        showBackupRestoreDialog = false
                        onPythonInitialized()
                    }
                ) { Text("稍後") }
            }
        )
    }


}
