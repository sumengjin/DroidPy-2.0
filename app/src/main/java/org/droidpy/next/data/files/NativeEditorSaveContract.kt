package org.droidpy.next.data.files

/**
 * Pure conflict gate for the future native-editor save transaction.
 *
 * This contract does not write storage or mutate the React-owned workspace.
 * It only decides whether a draft is eligible to be submitted to that owner.
 */
sealed class NativeEditorSaveDecision {
    data class Ready(val updatedFile: NativePythonFile) : NativeEditorSaveDecision()
    data object Unchanged : NativeEditorSaveDecision()
    data object Missing : NativeEditorSaveDecision()
    data object Conflict : NativeEditorSaveDecision()
    data object InvalidDraft : NativeEditorSaveDecision()
}

object NativeEditorSaveContract {
    const val DEFAULT_MAX_CONTENT_BYTES = 2 * 1024 * 1024

    fun evaluate(
        draft: NativeEditorDraft,
        currentFiles: List<NativePythonFile>,
        savedAtMillis: Long,
        maxContentBytes: Int = DEFAULT_MAX_CONTENT_BYTES
    ): NativeEditorSaveDecision {
        if (
            draft.fileId.isBlank() ||
            draft.fileId.length > 256 ||
            draft.fileName.isBlank() ||
            draft.sourceUpdatedAt < 0L ||
            savedAtMillis < 0L ||
            maxContentBytes < 0
        ) {
            return NativeEditorSaveDecision.InvalidDraft
        }

        val matches = currentFiles.filter { it.id == draft.fileId }
        if (matches.isEmpty()) return NativeEditorSaveDecision.Missing
        if (matches.size != 1) return NativeEditorSaveDecision.Conflict

        val source = matches.single()
        if (!draft.stillMatches(source)) return NativeEditorSaveDecision.Conflict
        if (!draft.isDirty) return NativeEditorSaveDecision.Unchanged

        val contentBytes = draft.content.toByteArray(Charsets.UTF_8).size
        if (contentBytes > maxContentBytes || source.updatedAt == Long.MAX_VALUE) {
            return NativeEditorSaveDecision.InvalidDraft
        }

        return NativeEditorSaveDecision.Ready(
            source.copy(
                content = draft.content,
                updatedAt = maxOf(savedAtMillis, source.updatedAt + 1L)
            )
        )
    }
}
