package org.droidpy.next.data.files

/**
 * Resolves an uncertain native-editor acknowledgement against the authoritative
 * workspace snapshot. It never mutates the snapshot or retries a save.
 */
sealed class NativeEditorSaveRecoveryResult {
    data class Saved(val savedAtMillis: Long) : NativeEditorSaveRecoveryResult()
    data object NotApplied : NativeEditorSaveRecoveryResult()
    data object Missing : NativeEditorSaveRecoveryResult()
    data object Conflict : NativeEditorSaveRecoveryResult()
    data object Unknown : NativeEditorSaveRecoveryResult()
}

object NativeEditorSaveRecovery {
    fun evaluate(
        draft: NativeEditorDraft,
        loadResult: NativeWorkspaceRepository.LoadResult
    ): NativeEditorSaveRecoveryResult {
        val snapshot = when (loadResult) {
            is NativeWorkspaceRepository.LoadResult.Ready -> loadResult.snapshot
            NativeWorkspaceRepository.LoadResult.Missing,
            is NativeWorkspaceRepository.LoadResult.Invalid,
            is NativeWorkspaceRepository.LoadResult.Unavailable ->
                return NativeEditorSaveRecoveryResult.Unknown
        }

        val matches = snapshot.files.filter { it.id == draft.fileId }
        if (matches.isEmpty()) return NativeEditorSaveRecoveryResult.Missing
        if (matches.size != 1) return NativeEditorSaveRecoveryResult.Conflict

        val current = matches.single()
        if (current.name != draft.fileName) return NativeEditorSaveRecoveryResult.Conflict

        // The private snapshot is committed before React sends its acknowledgement.
        // Exact content plus a strictly advanced source timestamp proves the save landed.
        if (current.content == draft.content && current.updatedAt > draft.sourceUpdatedAt) {
            return NativeEditorSaveRecoveryResult.Saved(current.updatedAt)
        }

        // The original version is still present: no save was committed. Keep the
        // draft dirty and let the user decide whether to retry.
        if (current.content == draft.originalContent && current.updatedAt == draft.sourceUpdatedAt) {
            return NativeEditorSaveRecoveryResult.NotApplied
        }

        return NativeEditorSaveRecoveryResult.Conflict
    }
}
