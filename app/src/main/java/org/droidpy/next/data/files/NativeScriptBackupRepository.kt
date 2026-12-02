package org.droidpy.next.data.files

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID

/**
 * Atomic native storage for script backups.
 *
 * Android private storage is authoritative after the bridge validates and
 * migrates the legacy localStorage payload without discarding its recovery copy.
 */
class NativeScriptBackupRepository(
    private val backupFile: File
) {
    sealed class LoadResult {
        data object Missing : LoadResult()
        data class Ready(val backups: List<NativeScriptBackup>) : LoadResult()
        data class Invalid(val reason: LegacyScriptBackupReadResult.Reason) : LoadResult()
        data class Unavailable(val cause: IOException) : LoadResult()
    }

    sealed class MutationResult {
        data class Updated(val backups: List<NativeScriptBackup>) : MutationResult()
        data class Rejected(val reason: Rejection) : MutationResult()
        data class InvalidStore(val reason: LegacyScriptBackupReadResult.Reason) : MutationResult()
        data class Unavailable(val cause: IOException) : MutationResult()
    }

    enum class Rejection { EMPTY_FILES, MISSING_BACKUP }

    /** Returns the validated legacy-compatible JSON without changing the store. */
    fun readRawStore(): String? = synchronized(backupFile.absolutePath.intern()) {
        if (!backupFile.exists()) return@synchronized null
        val raw = try {
            backupFile.readText(Charsets.UTF_8)
        } catch (error: IOException) {
            throw error
        }
        when (LegacyScriptBackupReader.readStoredBackups(raw)) {
            is LegacyScriptBackupReadResult.Valid -> raw
            LegacyScriptBackupReadResult.Missing -> null
            is LegacyScriptBackupReadResult.Invalid -> throw IOException("Native script backup store is invalid")
        }
    }

    /** One-time compatibility migration / bridge write. Invalid input never replaces existing data. */
    fun replaceFromLegacyJson(rawJson: String): Boolean =
        synchronized(backupFile.absolutePath.intern()) {
            when (LegacyScriptBackupReader.readStoredBackups(rawJson)) {
                is LegacyScriptBackupReadResult.Valid -> Unit
                else -> return@synchronized false
            }
            try {
                writeAtomically(rawJson)
                true
            } catch (_: IOException) {
                false
            }
        }

    fun load(): LoadResult = synchronized(backupFile.absolutePath.intern()) {
        if (!backupFile.exists()) return@synchronized LoadResult.Missing
        val raw = try {
            backupFile.readText(Charsets.UTF_8)
        } catch (error: IOException) {
            return@synchronized LoadResult.Unavailable(error)
        }
        when (val parsed = LegacyScriptBackupReader.readStoredBackups(raw)) {
            LegacyScriptBackupReadResult.Missing -> LoadResult.Missing
            is LegacyScriptBackupReadResult.Invalid -> LoadResult.Invalid(parsed.reason)
            is LegacyScriptBackupReadResult.Valid -> LoadResult.Ready(parsed.backups)
        }
    }

    fun create(
        files: List<NativePythonFile>,
        label: String,
        reason: NativeBackupReason,
        createdAtMillis: Long
    ): MutationResult = mutate { existing ->
        if (files.isEmpty()) return@mutate MutationResult.Rejected(Rejection.EMPTY_FILES)
        val snapshotFiles = files.map { it.copy() }
        val backup = NativeScriptBackup(
            id = "bak-${UUID.randomUUID()}",
            createdAt = createdAtMillis,
            label = label.trim().ifEmpty { "Snapshot $createdAtMillis" },
            reason = reason,
            fileCount = snapshotFiles.size,
            totalBytes = NativeWorkspaceDataContract.calculateUtf8Bytes(snapshotFiles),
            files = snapshotFiles
        )
        listOf(backup) + existing
    }

    fun import(candidate: NativeBackupImportCandidate, importedAtMillis: Long): MutationResult =
        create(candidate.files, candidate.label, NativeBackupReason.IMPORT, importedAtMillis)

    fun delete(id: String): MutationResult = mutate { existing ->
        if (existing.none { it.id == id }) return@mutate MutationResult.Rejected(Rejection.MISSING_BACKUP)
        existing.filterNot { it.id == id }
    }

    private fun mutate(transform: (List<NativeScriptBackup>) -> Any): MutationResult =
        synchronized(backupFile.absolutePath.intern()) {
            val existing = when (val loaded = load()) {
                LoadResult.Missing -> emptyList()
                is LoadResult.Ready -> loaded.backups
                is LoadResult.Invalid -> return@synchronized MutationResult.InvalidStore(loaded.reason)
                is LoadResult.Unavailable -> return@synchronized MutationResult.Unavailable(loaded.cause)
            }
            val transformed = transform(existing)
            if (transformed is MutationResult) return@synchronized transformed
            @Suppress("UNCHECKED_CAST")
            val next = transformed as List<NativeScriptBackup>
            val invalid = next.firstOrNull { !NativeWorkspaceDataContract.validate(it).isValid }
            if (invalid != null) return@synchronized MutationResult.Rejected(Rejection.EMPTY_FILES)
            try {
                writeAtomically(encodeBackups(next))
            } catch (error: IOException) {
                return@synchronized MutationResult.Unavailable(error)
            }
            MutationResult.Updated(next.sortedByDescending { it.createdAt })
        }

    /** Serialize validated snapshots in the legacy-compatible store shape. */
    fun encodeBackups(backups: List<NativeScriptBackup>): String {
        require(backups.all { NativeWorkspaceDataContract.validate(it).isValid })

        val array = JSONArray()
        backups.forEach { backup ->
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
            array.put(JSONObject()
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
                .put("files", files))
        }
        return array.toString(2)
    }

    private fun writeAtomically(content: String) {
        val parent = backupFile.parentFile
            ?: throw IOException("Backup store has no parent directory")
        if (!parent.exists() && !parent.mkdirs()) {
            throw IOException("Unable to create backup store directory")
        }
        val temporary = File(parent, ".${backupFile.name}.${System.nanoTime()}.tmp")
        try {
            FileOutputStream(temporary).use { output ->
                output.write(content.toByteArray(Charsets.UTF_8))
                output.flush()
                output.fd.sync()
            }
            if (!temporary.renameTo(backupFile)) {
                throw IOException("Unable to atomically replace backup store")
            }
        } finally {
            if (temporary.exists()) temporary.delete()
        }
    }
}
