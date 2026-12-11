package org.droidpy.next

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.io.PrintWriter
import java.io.StringWriter

/**
 * Keeps a small, private diagnostic record for crashes that would otherwise be
 * invisible to users. On Android 11+, imports the system's historical process
 * exit trace (including native crash traces when Android provides one).
 */
internal object CrashDiagnostics {
    private const val TAG = "DroidPyCrash"
    private const val PREFS = "droidpy_crash_diagnostics"
    private const val LAST_EXIT_KEY = "last_imported_exit_timestamp"
    private const val MAX_TRACE_BYTES = 1024 * 1024

    fun install(context: Context) {
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                val writer = StringWriter()
                error.printStackTrace(PrintWriter(writer))
                writeReport(
                    app,
                    "UNCAUGHT EXCEPTION",
                    "Thread: ${thread.name} (id=${thread.id})\n" +
                        "Time: ${System.currentTimeMillis()}\n\n" + writer.toString()
                )
                Log.e(TAG, "Uncaught exception saved to private crash report", error)
            } catch (reportError: Throwable) {
                Log.e(TAG, "Unable to persist crash report", reportError)
            } finally {
                previous?.uncaughtException(thread, error)
            }
        }
        // Historical trace reads can involve system I/O; never block the first
        // frame of the main screen on diagnostics import.
        Thread({ importPreviousExit(app) }, "DroidPyCrashImport").apply {
            isDaemon = true
            start()
        }
    }

    private fun importPreviousExit(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        try {
            val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val lastImported = prefs.getLong(LAST_EXIT_KEY, 0L)
            val exits = manager.getHistoricalProcessExitReasons(context.packageName, 0, 8)
            exits.asSequence()
                .filter { it.timestamp > lastImported }
                .sortedBy { it.timestamp }
                .forEach { exit ->
                    val reason = when (exit.reason) {
                        ApplicationExitInfo.REASON_CRASH -> "JAVA_CRASH"
                        ApplicationExitInfo.REASON_CRASH_NATIVE -> "NATIVE_CRASH"
                        ApplicationExitInfo.REASON_ANR -> "ANR"
                        ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW_MEMORY"
                        ApplicationExitInfo.REASON_EXCESSIVE_RESOURCE_USAGE -> "RESOURCE_LIMIT"
                        else -> "SYSTEM_EXIT_${exit.reason}"
                    }
                    val details = buildString {
                        append("Timestamp: ${exit.timestamp}\n")
                        append("Reason: $reason (${exit.reason})\n")
                        append("Status: ${exit.status}\n")
                        append("Importance: ${exit.importance}\n")
                        append("Description: ${exit.description.orEmpty()}\n")
                        append("Process: ${exit.processName}\n\n")
                    }
                    val trace = try {
                        exit.traceInputStream?.use { input ->
                            val output = java.io.ByteArrayOutputStream()
                            val buffer = ByteArray(8192)
                            var remaining = MAX_TRACE_BYTES
                            while (remaining > 0) {
                                val count = input.read(buffer, 0, minOf(buffer.size, remaining))
                                if (count <= 0) break
                                output.write(buffer, 0, count)
                                remaining -= count
                            }
                            String(output.toByteArray(), Charsets.UTF_8)
                        }.orEmpty()
                    } catch (error: Exception) {
                        "Trace unavailable: ${error.message}"
                    }
                    writeReport(context, "HISTORICAL PROCESS EXIT", details + trace)
                    prefs.edit().putLong(LAST_EXIT_KEY, exit.timestamp).apply()
                }
        } catch (error: Exception) {
            Log.w(TAG, "Unable to read historical process exit information", error)
        }
    }

    private fun writeReport(context: Context, title: String, body: String) {
        val directory = File(context.filesDir, "crash-reports")
        if (!directory.exists() && !directory.mkdirs()) {
            throw IllegalStateException("Cannot create private crash report directory")
        }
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
        report.setReadable(false, false)
        report.setReadable(true, true)
        report.setWritable(false, false)
        report.setWritable(true, true)
        if (BuildConfig.FLAVOR == "beta") {
            // Mirror crash reports to shared storage for recovery when the main screen cannot launch.
            try {
                val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                    context, android.Manifest.permission.WRITE_EXTERNAL_STORAGE
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                val mounted = android.os.Environment.getExternalStorageState() == android.os.Environment.MEDIA_MOUNTED
                if (granted && mounted) {
                    val publicDirectory = File(
                        android.os.Environment.getExternalStorageDirectory(),
                        "DroidPy/logs/crash-reports"
                    )
                    if (publicDirectory.exists() || publicDirectory.mkdirs()) {
                        File(publicDirectory, "latest.txt").writeText(
                            title + "\n\n" + body, Charsets.UTF_8
                        )
                    }
                }
            } catch (error: Exception) {
                Log.w(TAG, "Unable to mirror crash report to shared storage", error)
            }
        }
    }
}
