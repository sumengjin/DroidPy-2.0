package org.droidpy.next.runtime

import org.json.JSONArray
import org.json.JSONObject

/**
 * The only UI-facing boundary to the native execution system.
 *
 * Implementations own bridge transport, authentication and wire-protocol details.
 * UI code deals only in operations and structured results.
 */
interface RuntimeGateway {
    suspend fun post(path: String)
    suspend fun pythonHealth(): JSONObject
    suspend fun packageBackupStatus(): JSONObject
    suspend fun runPython(
        entry: String,
        files: JSONArray,
        columns: Int = 80,
        rows: Int = 24,
        onOutput: (String) -> Unit
    ): Int
}
