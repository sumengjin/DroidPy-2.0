package org.droidpy.next.data.files

import java.io.File
import java.io.IOException

/**
 * Validates the private workspace snapshot before exposing it to the WebView.
 *
 * A shared-storage recovery copy is considered only when the private copy is
 * missing, unreadable or invalid. A valid backup is returned even if restoring
 * the private copy fails, and invalid data is never copied over a good file.
 */
object NativeWorkspaceSnapshotReader {
    sealed class ReadResult {
        data class Ready(
            val rawJson: String,
            val recoveredFromBackup: Boolean,
            val restoredPrivateCopy: Boolean
        ) : ReadResult()
        data object Missing : ReadResult()
        data class Invalid(
            val primaryReason: LegacyWorkspaceReadResult.Reason?,
            val backupReason: LegacyWorkspaceReadResult.Reason?
        ) : ReadResult()
        data class Unavailable(val cause: IOException) : ReadResult()
    }

    private data class Candidate(
        val rawJson: String? = null,
        val invalidReason: LegacyWorkspaceReadResult.Reason? = null,
        val error: IOException? = null
    )

    fun read(primaryFile: File, backupFile: File? = null): ReadResult {
        val primary = readCandidate(primaryFile)
        primary.rawJson?.let {
            return ReadResult.Ready(
                rawJson = it,
                recoveredFromBackup = false,
                restoredPrivateCopy = false
            )
        }

        val backup = backupFile?.let(::readCandidate) ?: Candidate()
        backup.rawJson?.let { raw ->
            val restored = NativeWorkspaceSnapshotWriter.write(primaryFile, raw)
            return ReadResult.Ready(
                rawJson = raw,
                recoveredFromBackup = true,
                restoredPrivateCopy = restored
            )
        }

        val readError = primary.error ?: backup.error
        if (readError != null) return ReadResult.Unavailable(readError)

        if (primary.invalidReason != null || backup.invalidReason != null) {
            return ReadResult.Invalid(primary.invalidReason, backup.invalidReason)
        }
        return ReadResult.Missing
    }

    private fun readCandidate(file: File): Candidate {
        if (!file.exists()) return Candidate()
        if (!file.isFile) {
            return Candidate(invalidReason = LegacyWorkspaceReadResult.Reason.INVALID_ROOT)
        }
        if (file.length() <= 0L || file.length() > NativeWorkspaceSnapshotWriter.MAX_SNAPSHOT_BYTES) {
            return Candidate(invalidReason = LegacyWorkspaceReadResult.Reason.INVALID_JSON)
        }

        val raw = try {
            file.readText(Charsets.UTF_8)
        } catch (error: IOException) {
            return Candidate(error = error)
        } catch (error: SecurityException) {
            return Candidate(error = IOException("Workspace snapshot access was denied", error))
        }

        if (raw.toByteArray(Charsets.UTF_8).size > NativeWorkspaceSnapshotWriter.MAX_SNAPSHOT_BYTES) {
            return Candidate(invalidReason = LegacyWorkspaceReadResult.Reason.INVALID_JSON)
        }
        return when (val parsed = LegacyWorkspaceSnapshotReader.read(raw)) {
            is LegacyWorkspaceReadResult.Valid -> Candidate(rawJson = raw)
            is LegacyWorkspaceReadResult.Invalid -> Candidate(invalidReason = parsed.reason)
            LegacyWorkspaceReadResult.MissingWorkspace -> Candidate(
                invalidReason = LegacyWorkspaceReadResult.Reason.MISSING_FILES
            )
        }
    }
}
