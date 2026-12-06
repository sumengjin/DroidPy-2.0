package org.droidpy.next.runtime

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * Compatibility adapter for the existing loopback bridge.
 *
 * This is the sole owner of the bridge HTTP protocol for the first migration
 * stage. The bridge routes and payload formats intentionally remain unchanged.
 */
class BridgeRuntimeGateway(
    private val endpoint: String,
    private val token: String
) : RuntimeGateway {
    override suspend fun post(path: String) = withContext(Dispatchers.IO) {
        val connection = openConnection(path, "POST", 12000).apply {
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            doOutput = true
        }
        try {
            connection.outputStream.use {
                it.write(JSONObject().toString().toByteArray(Charsets.UTF_8))
            }
            val code = connection.responseCode
            if (code !in 200..299) {
                val detail = connection.errorStream?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }.orEmpty()
                error("Bridge HTTP $code: $detail")
            }
        } finally {
            connection.disconnect()
        }
    }

    override suspend fun pythonHealth(): JSONObject = getJson(
        "/health", 12000, "Python 環境檢查失敗"
    )

    override suspend fun packageBackupStatus(): JSONObject = getJson(
        "/backup/status", 15000, "套件備份檢查失敗"
    )

    override suspend fun runPython(
        entry: String,
        files: JSONArray,
        columns: Int,
        rows: Int,
        onOutput: (String) -> Unit
    ): Int = withContext(Dispatchers.IO) {
        val connection = openConnection("/run-stream", "POST", 0).apply {
            connectTimeout = 10000
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            doOutput = true
        }
        try {
            val payload = JSONObject().put("entry", entry).put("files", files)
                .put("columns", columns.coerceIn(20, 300))
                .put("rows", rows.coerceIn(5, 200))
            connection.outputStream.use {
                it.write(payload.toString().toByteArray(Charsets.UTF_8))
            }
            val code = connection.responseCode
            if (code !in 200..299) {
                val detail = connection.errorStream?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }.orEmpty()
                error("Python 執行請求失敗（HTTP $code）：$detail")
            }
            var exitCode = -1
            connection.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                while (true) {
                    val line = reader.readLine() ?: break
                    if (line.isBlank()) continue
                    val event = runCatching { JSONObject(line) }.getOrNull() ?: continue
                    if (event.optString("type") == "stdout") {
                        val output = event.optString("data")
                        if (output.isNotEmpty()) {
                            withContext(Dispatchers.Main) { onOutput(output) }
                        }
                    } else if (event.optString("type") == "done") {
                        exitCode = event.optInt("exitCode", -1)
                    }
                }
            }
            exitCode
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun getJson(
        path: String,
        timeoutMs: Int,
        errorLabel: String
    ): JSONObject = withContext(Dispatchers.IO) {
        val connection = openConnection(path, "GET", timeoutMs)
        try {
            val code = connection.responseCode
            val stream = if (code in 200..299) connection.inputStream else connection.errorStream
            val raw = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
            if (code !in 200..299) error("$errorLabel（HTTP $code）：$raw")
            JSONObject(raw)
        } finally {
            connection.disconnect()
        }
    }

    private fun openConnection(
        path: String,
        method: String,
        readTimeoutMs: Int
    ): HttpURLConnection =
        (URL(endpoint.trimEnd('/') + path).openConnection() as HttpURLConnection).apply {
            requestMethod = method
            connectTimeout = 8000
            readTimeout = readTimeoutMs
            setRequestProperty("X-DroidPy-Token", token)
        }
}
