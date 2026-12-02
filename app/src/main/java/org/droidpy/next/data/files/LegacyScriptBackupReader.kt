package org.droidpy.next.data.files

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Read-only compatibility reader for droidpy_script_backups_v1 and exported
 * backup JSON. It never writes to localStorage or creates a restore point.
 */
sealed class LegacyScriptBackupReadResult {
    data object Missing : LegacyScriptBackupReadResult()
    data class Valid(val backups: List<NativeScriptBackup>) : LegacyScriptBackupReadResult()
    data class Invalid(val reason: Reason) : LegacyScriptBackupReadResult()

    enum class Reason {
        INVALID_JSON,
        INVALID_STORE_ROOT,
        INVALID_BACKUP_ENTRY,
        INVALID_FILE_ENTRY,
        INVALID_BACKUP_METADATA,
        BACKUP_VALIDATION_FAILED
    }
}

data class NativeBackupImportCandidate(
    val label: String,
    val files: List<NativePythonFile>,
    val sourceFormat: String?,
    val exportedAt: Long?
)

/** Result for a user-selected export/import JSON; no import side effect occurs. */
sealed class LegacyBackupImportReadResult {
    data object Invalid : LegacyBackupImportReadResult()
    data class Valid(val candidate: NativeBackupImportCandidate) : LegacyBackupImportReadResult()
}

object LegacyScriptBackupReader {
    /**
     * Reads the existing localStorage array. Metadata is kept intact and
     * malformed entries fail the whole read instead of appearing as an empty
     * backup list, which could conceal recoverable user data.
     */
    fun readStoredBackups(rawJson: String?): LegacyScriptBackupReadResult {
        if (rawJson == null) return LegacyScriptBackupReadResult.Missing
        if (rawJson.isBlank()) return LegacyScriptBackupReadResult.Invalid(
            LegacyScriptBackupReadResult.Reason.INVALID_JSON
        )

        return try {
            val array = JSONArray(rawJson)
            val backups = ArrayList<NativeScriptBackup>(array.length())
            for (index in 0 until array.length()) {
                val item = array.optJSONObject(index)
                    ?: return LegacyScriptBackupReadResult.Invalid(
                        LegacyScriptBackupReadResult.Reason.INVALID_BACKUP_ENTRY
                    )
                val backup = decodeStoredBackup(item)
                    ?: return LegacyScriptBackupReadResult.Invalid(
                        LegacyScriptBackupReadResult.Reason.INVALID_BACKUP_METADATA
                    )
                val validation = NativeWorkspaceDataContract.validate(backup)
                if (!validation.isValid) {
                    return LegacyScriptBackupReadResult.Invalid(
                        LegacyScriptBackupReadResult.Reason.BACKUP_VALIDATION_FAILED
                    )
                }
                backups += backup
            }
            LegacyScriptBackupReadResult.Valid(backups.sortedByDescending { it.createdAt })
        } catch (_: JSONException) {
            LegacyScriptBackupReadResult.Invalid(
                LegacyScriptBackupReadResult.Reason.INVALID_JSON
            )
        }
    }

    /**
     * Mirrors the legacy importer's accepted shapes:
     *  - exported envelope: { format, exportedAt, snapshot: { files, label } }
     *  - legacy flat payload: { files, label }
     *
     * The old importer skips invalid file rows, trims names, supplies missing
     * IDs/timestamps, and defaults the label. This method produces only an
     * in-memory candidate; it does not persist a new backup.
     */
    fun readImportCandidate(rawJson: String): LegacyBackupImportReadResult {
        if (rawJson.isBlank()) return LegacyBackupImportReadResult.Invalid
        return try {
            val root = JSONObject(rawJson)
            val snapshot = root.optJSONObject("snapshot")
            val rawFiles = snapshot?.opt("files")?.takeIf { it is JSONArray }
                ?: root.opt("files")
            val filesArray = rawFiles as? JSONArray
                ?: return LegacyBackupImportReadResult.Invalid
            if (filesArray.length() == 0) return LegacyBackupImportReadResult.Invalid

            val now = System.currentTimeMillis()
            val validFiles = ArrayList<NativePythonFile>()
            for (index in 0 until filesArray.length()) {
                val item = filesArray.optJSONObject(index) ?: continue
                val name = item.opt("name") as? String ?: continue
                val content = item.opt("content") as? String ?: continue
                if (name.trim().isEmpty()) continue

                val rawId = item.opt("id")
                val id = if (rawId is String && rawId.isNotEmpty()) {
                    rawId
                } else {
                    "imp-$now-${validFiles.size}"
                }
                val updatedAt = when (val timestamp = item.opt("updatedAt")) {
                    is Number -> timestamp.toLong()
                    else -> now
                }
                // The legacy importer intentionally drops externalPath.
                validFiles += NativePythonFile(
                    id = id,
                    name = name.trim(),
                    content = content,
                    updatedAt = updatedAt
                )
            }
            if (validFiles.isEmpty()) return LegacyBackupImportReadResult.Invalid

            val nestedLabel = snapshot?.opt("label") as? String
            val rootLabel = root.opt("label") as? String
            // Match the legacy importer: trim the selected label before storing it.
            val label = nestedLabel?.trim()?.takeIf { it.isNotEmpty() }
                ?: rootLabel?.trim()?.takeIf { it.isNotEmpty() }
                ?: "Imported Backup"
            val sourceFormat = root.opt("format") as? String
            val exportedAt = (root.opt("exportedAt") as? Number)?.toLong()

            LegacyBackupImportReadResult.Valid(
                NativeBackupImportCandidate(
                    label = label,
                    files = validFiles,
                    sourceFormat = sourceFormat,
                    exportedAt = exportedAt
                )
            )
        } catch (_: JSONException) {
            LegacyBackupImportReadResult.Invalid
        }
    }

    private fun decodeStoredBackup(item: JSONObject): NativeScriptBackup? {
        // Match the legacy isBackupSnapshot guard: id, createdAt, label and
        // files are required; optional file metadata is normalized in memory.
        val id = item.opt("id") as? String ?: return null
        val createdAt = (item.opt("createdAt") as? Number)?.toLong() ?: return null
        val label = item.opt("label") as? String ?: return null
        val rawFiles = item.opt("files") as? JSONArray ?: return null

        val files = ArrayList<NativePythonFile>(rawFiles.length())
        for (index in 0 until rawFiles.length()) {
            val file = rawFiles.optJSONObject(index) ?: return null
            val name = file.opt("name") as? String ?: return null
            val content = file.opt("content") as? String ?: return null
            val rawId = file.opt("id")
            val fileId = (rawId as? String)?.takeIf { it.isNotEmpty() }
                ?: "legacy-$id-$index"
            val updatedAt = (file.opt("updatedAt") as? Number)?.toLong() ?: createdAt
            val externalPath = when (val path = file.opt("externalPath")) {
                is String -> path
                JSONObject.NULL, null -> null
                else -> return null
            }
            files += NativePythonFile(fileId, name, content, updatedAt, externalPath)
        }

        val reason = when (item.opt("reason") as? String) {
            "pre-restore" -> NativeBackupReason.PRE_RESTORE
            "import" -> NativeBackupReason.IMPORT
            else -> NativeBackupReason.MANUAL
        }
        val fileCount = (item.opt("fileCount") as? Number)?.toInt() ?: files.size
        val totalBytes = (item.opt("totalBytes") as? Number)?.toLong()
            ?: NativeWorkspaceDataContract.calculateUtf8Bytes(files)

        return NativeScriptBackup(
            id = id,
            createdAt = createdAt,
            label = label,
            reason = reason,
            fileCount = fileCount,
            totalBytes = totalBytes,
            files = files
        )
    }
}


/**
 * Produces the exact JSON envelope used by the legacy script backup exporter.
 * Validation happens before serialization so malformed native data cannot be
 * offered as a seemingly successful backup file.
 */
object NativeScriptBackupExporter {
    const val FORMAT = "droidpy-script-backup-v1"

    fun encode(backup: NativeScriptBackup, exportedAtMillis: Long): String {
        val validation = NativeWorkspaceDataContract.validate(backup)
        require(validation.isValid) { "Invalid script backup: ${validation.issues.joinToString()}" }

        val files = JSONArray()
        backup.files.forEach { file ->
            val item = JSONObject()
                .put("id", file.id)
                .put("name", file.name)
                .put("content", file.content)
                .put("updatedAt", file.updatedAt)
            file.externalPath?.let { item.put("externalPath", it) }
            files.put(item)
        }

        val snapshot = JSONObject()
            .put("id", backup.id)
            .put("createdAt", backup.createdAt)
            .put("label", backup.label)
            .put("reason", when (backup.reason) {
                NativeBackupReason.MANUAL -> "manual"
                NativeBackupReason.PRE_RESTORE -> "pre-restore"
                NativeBackupReason.IMPORT -> "import"
            })
            .put("fileCount", backup.fileCount)
            .put("totalBytes", backup.totalBytes)
            .put("files", files)

        return JSONObject()
            .put("format", FORMAT)
            .put("exportedAt", exportedAtMillis)
            .put("snapshot", snapshot)
            .toString(2)
    }
}
