package org.droidpy.next.data.files

/**
 * Versioned, platform-neutral contract for the existing DroidPy workspace data.
 *
 * This layer intentionally does not read, rewrite, or migrate storage yet.
 * The legacy WebView/localStorage snapshot remains authoritative until a
 * separate import/export adapter has been validated against real fixtures.
 */
data class NativePythonFile(
    val id: String,
    val name: String,
    val content: String,
    val updatedAt: Long,
    val externalPath: String? = null
)

enum class NativeBackupReason {
    MANUAL,
    PRE_RESTORE,
    IMPORT
}

data class NativeScriptBackup(
    val id: String,
    val createdAt: Long,
    val label: String,
    val reason: NativeBackupReason,
    val fileCount: Int,
    val totalBytes: Long,
    val files: List<NativePythonFile>
)

data class NativeWorkspaceSnapshot(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val files: List<NativePythonFile>,
    val activeFileId: String,
    val editorHistoryIds: List<String>
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

enum class WorkspaceDataIssue {
    UNSUPPORTED_SCHEMA,
    EMPTY_FILE_ID,
    EMPTY_FILE_NAME,
    DUPLICATE_FILE_ID,
    ACTIVE_FILE_NOT_FOUND,
    HISTORY_FILE_NOT_FOUND,
    DUPLICATE_HISTORY_ID,
    INVALID_BACKUP_ID,
    INVALID_BACKUP_LABEL,
    BACKUP_FILE_COUNT_MISMATCH,
    INVALID_BACKUP_SIZE,
    BACKUP_SIZE_MISMATCH
}

data class WorkspaceDataValidation(
    val issues: List<WorkspaceDataIssue>
) {
    val isValid: Boolean get() = issues.isEmpty()
}

/**
 * Validation is deliberately non-mutating: callers must not silently repair
 * or overwrite a user's only copy of data when a snapshot is malformed.
 */
object NativeWorkspaceDataContract {
    /** Matches the legacy Blob([content]).size byte count used by scriptBackup.ts. */
    fun calculateUtf8Bytes(files: List<NativePythonFile>): Long =
        files.sumOf { it.content.toByteArray(Charsets.UTF_8).size.toLong() }

    fun validate(snapshot: NativeWorkspaceSnapshot): WorkspaceDataValidation {
        val issues = mutableListOf<WorkspaceDataIssue>()
        if (snapshot.schemaVersion != NativeWorkspaceSnapshot.CURRENT_SCHEMA_VERSION) {
            issues += WorkspaceDataIssue.UNSUPPORTED_SCHEMA
        }

        val ids = snapshot.files.map { it.id }
        if (ids.any { it.isBlank() }) issues += WorkspaceDataIssue.EMPTY_FILE_ID
        if (snapshot.files.any { it.name.isBlank() }) issues += WorkspaceDataIssue.EMPTY_FILE_NAME
        if (ids.size != ids.toSet().size) issues += WorkspaceDataIssue.DUPLICATE_FILE_ID

        val validIds = ids.toSet()
        if (snapshot.activeFileId.isBlank() || snapshot.activeFileId !in validIds) {
            issues += WorkspaceDataIssue.ACTIVE_FILE_NOT_FOUND
        }
        if (snapshot.editorHistoryIds.any { it !in validIds }) {
            issues += WorkspaceDataIssue.HISTORY_FILE_NOT_FOUND
        }
        if (snapshot.editorHistoryIds.size != snapshot.editorHistoryIds.toSet().size) {
            issues += WorkspaceDataIssue.DUPLICATE_HISTORY_ID
        }
        return WorkspaceDataValidation(issues.distinct())
    }

    fun validate(backup: NativeScriptBackup): WorkspaceDataValidation {
        val issues = mutableListOf<WorkspaceDataIssue>()
        if (backup.id.isBlank()) issues += WorkspaceDataIssue.INVALID_BACKUP_ID
        if (backup.label.isBlank()) issues += WorkspaceDataIssue.INVALID_BACKUP_LABEL
        if (backup.fileCount != backup.files.size) {
            issues += WorkspaceDataIssue.BACKUP_FILE_COUNT_MISMATCH
        }
        if (backup.totalBytes < 0L) {
            issues += WorkspaceDataIssue.INVALID_BACKUP_SIZE
        } else if (backup.totalBytes != calculateUtf8Bytes(backup.files)) {
            issues += WorkspaceDataIssue.BACKUP_SIZE_MISMATCH
        }
        if (backup.files.isNotEmpty()) {
            val fileValidation = validate(
                NativeWorkspaceSnapshot(
                    files = backup.files,
                    activeFileId = backup.files.first().id,
                    editorHistoryIds = emptyList()
                )
            )
            issues += fileValidation.issues
        }
        return WorkspaceDataValidation(issues.distinct())
    }
}

/**
 * Existing keys are listed as compatibility identifiers only. Do not change
 * them or make this model a second storage owner during the migration.
 */
object LegacyWorkspaceStorageKeys {
    const val FILES = "droidpy_files_v1"
    const val ACTIVE_FILE_ID = "droidpy_active_file_v1"
    const val EDITOR_HISTORY = "droidpy_editor_history_v1"
    const val SCRIPT_BACKUPS = "droidpy_script_backups_v1"
    const val IDE_SNAPSHOT_FILE = "droidpy_ide_state.json"
}
