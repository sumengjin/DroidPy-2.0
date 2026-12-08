package org.droidpy.next

import android.content.Context
import android.os.Build
import android.os.Environment
import android.Manifest
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Small, private rolling store for DroidPy's own diagnostic logs.
 * It never touches the Termux prefix, installed packages, workspace or user files.
 */
internal object DroidPyLogStore {
    private const val MAX_ARCHIVES = 7
    private const val MAX_ARCHIVE_BYTES = 2L * 1024L * 1024L
    private const val MAX_AGE_MS = 7L * 24L * 60L * 60L * 1000L

    private fun archiveDirectory(context: Context) =
        File(context.filesDir, "logs/archive")

    private val appendLock = Any()
    private val publicAppendLock = Any()

    /** Shared-storage access follows the active flavor's Android storage model. */
    private fun sharedLogsDirectory(context: Context): File? {
        if (Environment.getExternalStorageState() != Environment.MEDIA_MOUNTED) return null
        val hasAccess = if (
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            context.applicationInfo.targetSdkVersion >= Build.VERSION_CODES.R
        ) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) ==
                PackageManager.PERMISSION_GRANTED &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.WRITE_EXTERNAL_STORAGE) ==
                PackageManager.PERMISSION_GRANTED
        }
        if (!hasAccess) return null
        return File(Environment.getExternalStorageDirectory(), "DroidPy/logs")
    }

    fun internalVersionCode(context: Context): Long = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode
    }.getOrDefault(0L)

    /** Append each native diagnostic line to /storage/emulated/0/DroidPy/logs. */
    fun appendPublicLog(context: Context, line: String) {
        try {
            synchronized(publicAppendLock) {
                val directory = sharedLogsDirectory(context) ?: return
                if (!directory.exists() && !directory.mkdirs()) return
                val file = File(directory, "droidpy_native.log")
                if (file.exists() && file.length() > 220L * 1024L) {
                    val retained = file.readLines(Charsets.UTF_8).takeLast(250)
                    file.writeText(retained.joinToString("\n") + "\n", Charsets.UTF_8)
                }
                file.appendText(line, Charsets.UTF_8)
            }
        } catch (_: Exception) {
            // The private filesDir log remains the fallback.
        }
    }

    /** Archive the previous public session before the next session starts. */
    fun archivePublicSession(context: Context): Boolean {
        return try {
            synchronized(publicAppendLock) {
                val directory = sharedLogsDirectory(context) ?: return false
                val current = File(directory, "droidpy_native.log")
                if (!current.isFile || current.length() <= 0L) return true
                val archives = File(directory, "archive")
                if (!archives.exists() && !archives.mkdirs()) return false
                val stamp = SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.US).format(Date())
                val destination = File(archives, "session-$stamp.log")
                current.copyTo(destination, overwrite = false)
                // Never truncate the active log unless its archive was written.
                current.writeText("", Charsets.UTF_8)
                pruneArchives(archives)
                true
            }
        } catch (_: Exception) {
            false
        }
    }

    /** Mirror a crash report beside the native log, even when the UI cannot open. */
    fun writePublicCrashReport(context: Context, title: String, body: String) {
        try {
            val root = sharedLogsDirectory(context) ?: return
            val directory = File(root, "crash-reports")
            if (!directory.exists() && !directory.mkdirs()) return
            val report = File(directory, "latest.txt")
            val temporary = File(directory, "latest.tmp")
            FileOutputStream(temporary, false).use { output ->
                output.write((title + "\n\n" + body).toByteArray(Charsets.UTF_8))
                output.fd.sync()
            }
            if (!temporary.renameTo(report)) {
                temporary.copyTo(report, overwrite = true)
                temporary.delete()
            }
        } catch (_: Exception) {
            // Keep the private crash report as the reliable fallback.
        }
    }

    /** Explicit cleanup includes the shared mirror and its retained archives. */
    fun clearPublic(context: Context) {
        runCatching {
            synchronized(publicAppendLock) {
                val directory = sharedLogsDirectory(context) ?: return
                File(directory, "droidpy_native.log").delete()
                File(directory, "archive").deleteRecursively()
                File(directory, "crash-reports").deleteRecursively()
            }
        }
    }

    /** Append privacy-filtered browser events to the shared diagnostic log. */
    fun append(context: Context, tag: String, level: String, message: String) {
        try {
            val safeTag = tag.replace(Regex("[^A-Za-z0-9_-]"), "").take(32).ifBlank { "App" }
            val safeLevel = level.uppercase(Locale.ROOT).takeIf {
                it in setOf("DEBUG", "INFO", "WARN", "ERROR")
            } ?: "INFO"
            val safeMessage = redact(message).replace('\r', ' ').replace('\n', ' ').take(1200)
            val timestamp = SimpleDateFormat("HH:mm:ss.SSS", Locale.US).format(Date())
            val internalVersion = runCatching {
                context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode
            }.getOrDefault(0L)
            val line = "[$timestamp] [$safeLevel] [$safeTag] [v$internalVersion] $safeMessage\n"
            synchronized(appendLock) {
                val file = File(context.applicationContext.filesDir, "droidpy_native.log")
                file.parentFile?.mkdirs()
                if (file.exists() && file.length() > 220L * 1024L) {
                    val retained = file.readLines(Charsets.UTF_8).takeLast(250)
                    file.writeText(retained.joinToString("\n") + "\n", Charsets.UTF_8)
                }
                file.appendText(line, Charsets.UTF_8)
            }
        } catch (_: Exception) {
            // Diagnostics must never interfere with browser navigation.
        }
    }


    /** Preserve the completed session before the active log is reset. */
    fun archiveCurrentSession(context: Context, currentLog: File) {
        if (!currentLog.isFile || currentLog.length() <= 0L) return
        try {
            val directory = archiveDirectory(context)
            if (!directory.exists() && !directory.mkdirs()) return
            val stamp = SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.US).format(Date())
            val destination = File(directory, "session-$stamp.log")
            try {
                currentLog.copyTo(destination, overwrite = false)
                currentLog.writeText("", Charsets.UTF_8)
            } catch (_: Exception) {
                destination.delete()
                return
            }
            pruneArchives(directory)
        } catch (_: Exception) {
            // Logging must never interfere with app shutdown or runtime startup.
        }
    }

    private fun pruneArchives(directory: File) {
        val files = directory.listFiles()
            ?.filter { it.isFile && it.extension.equals("log", ignoreCase = true) }
            ?.sortedByDescending { it.lastModified() }
            ?: return
        var retainedCount = 0
        var retainedBytes = 0L
        val cutoff = System.currentTimeMillis() - MAX_AGE_MS
        files.forEach { file ->
            val size = file.length()
            val expired = file.lastModified() < cutoff
            val overLimit = retainedCount >= MAX_ARCHIVES ||
                retainedBytes + size > MAX_ARCHIVE_BYTES
            if (expired || overLimit) {
                file.delete()
            } else {
                retainedCount++
                retainedBytes += size
            }
        }
    }

    /** Explicit user cleanup: only DroidPy diagnostic files are removed. */
    fun clearAll(context: Context, currentLog: File) {
        runCatching { currentLog.writeText("", Charsets.UTF_8) }
        runCatching { archiveDirectory(context).deleteRecursively() }
        runCatching { File(context.filesDir, "crash-reports").deleteRecursively() }
        runCatching {
            val canWriteSharedStorage = ContextCompat.checkSelfPermission(
                context, Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            if (canWriteSharedStorage && Environment.getExternalStorageState() == Environment.MEDIA_MOUNTED) {
                File(
                    Environment.getExternalStorageDirectory(),
                    "DroidPy/logs/crash-reports/latest.txt"
                ).delete()
            }
        }
    }

    /** Build a reviewable plain-text document for manual attachment to GitHub Issues. */
    fun buildDocument(context: Context): String {
        val current = File(context.filesDir, "droidpy_native.log")
        val archives = archiveDirectory(context).listFiles()
            ?.filter { it.isFile && it.extension.equals("log", ignoreCase = true) }
            ?.sortedBy { it.lastModified() }
            .orEmpty()
        val crash = File(context.filesDir, "crash-reports/latest.txt")
        val files = archives + listOf(current, crash).filter { it.isFile && it.length() > 0L }
        return buildString {
            append("DroidPy 診斷日誌\n")
            append("版本：").append(BuildConfig.VERSION_NAME).append('\n')
            append("內部版本號：").append(runCatching {
                context.packageManager.getPackageInfo(context.packageName, 0).longVersionCode
            }.getOrDefault(0L)).append('\n')
            append("版本通道：").append(BuildConfig.FLAVOR.uppercase(Locale.ROOT)).append('\n')
            append("Android：").append(Build.VERSION.RELEASE)
                .append(" (API ").append(Build.VERSION.SDK_INT).append(")\n")
            append("匯出時間：").append(
                SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(Date())
            ).append('\n')
            append("日誌檔案數：").append(files.size).append("\n")
            append("內容：App／Android 版本、執行環境、套件操作摘要、檔案操作結果與錯誤資訊。\n")
            append("隱私：不包含裝置型號、程式碼、執行指令、終端機輸入／輸出或一般檔名。\n")
            append("執行紀錄只保留操作類型、結果、退出碼與耗時；閃退報告保留系統堆疊資訊。\n")
            append("注意：提交前請檢查內容，確認沒有不想分享的資訊。\n")
            files.forEach { file ->
                append("\n==============================\n")
                append("檔案：").append(file.name).append('\n')
                append("==============================\n")
                val content = runCatching {
                    file.readText(Charsets.UTF_8).takeLast(1024 * 1024)
                }.getOrElse { "[無法讀取：${it.message}]" }
                append(sanitizeForExport(content)).append('\n')
            }
            if (files.isEmpty()) append("\n目前沒有可匯出的日誌。\n")
        }
    }

    internal fun redactForExport(value: String): String = redact(value)

    internal fun sanitizeForExport(value: String): String = sanitizeDiagnosticLog(redact(value))

    /** Remove sensitive content written by older app versions before it can be exported. */
    private fun sanitizeDiagnosticLog(value: String): String {
        val timestamp = Regex("^\\[\\d{2}:\\d{2}:\\d{2}\\.\\d{3}\\]")
        val sensitive = Regex(
            "(?i)\\[InitOutput\\]|Stream shell start:|Process started .*command=|output tail:|" +
                "Run script requested:|Workspace file committed name=|PTY Python process started .*entry=|" +
                "SD-card file (read|committed) name=|SD-card backup completed .*path=|" +
                "Shell permission check|pkg launcher permission|Shell command fallback configured rc=|" +
                "TerminalTitle|DroidPyFont.*stage=apply"
        )
        val privatePath = Regex("/data/(?:user/0|data)/[^/\\s]+/files/[^\\s]+")
        val processId = Regex("(?i)\\b(?:shellPid|helperPid|rootPid|processPid|pid)=\\d+")
        var skipContinuation = false
        return value.lineSequence().mapNotNull { originalLine ->
            val startsNewLogEntry = timestamp.containsMatchIn(originalLine)
            if (startsNewLogEntry) skipContinuation = false
            if (skipContinuation && !startsNewLogEntry) return@mapNotNull null
            if (sensitive.containsMatchIn(originalLine)) {
                if (originalLine.contains("output tail:", ignoreCase = true)) skipContinuation = true
                null
            } else {
                originalLine
                    .replace(processId, "process=[omitted]")
                    .replace(privatePath, "[app-private path]")
                    .replace("EmbeddedTermuxBridge started on 127.0.0.1:", "Embedded runtime bridge started")
            }
        }.joinToString("\n")
    }

    private fun redact(value: String): String {
        val sensitive = Regex(
            "(?i)(authorization|cookie|set-cookie|access[_-]?token|refresh[_-]?token|api[_-]?key|password|passwd|secret)(\\s*[:=]\\s*)([^\\r\\n]*)"
        )
        return sensitive.replace(value) { match ->
            match.groupValues[1] + match.groupValues[2] + "[REDACTED]"
        }
    }
}
