package org.droidpy.next.data.files

/**
 * In-memory-only editor draft. This type deliberately has no persistence API.
 */
data class NativeEditorDraft(
    val fileId: String,
    val fileName: String,
    val sourceUpdatedAt: Long,
    val originalContent: String,
    val content: String
) {
    val isDirty: Boolean get() = content != originalContent
    val lineCount: Int get() = content.count { it == '\n' } + 1
    val characterCount: Int get() = content.length

    fun withContent(nextContent: String): NativeEditorDraft = copy(content = nextContent)

    fun markSaved(savedAtMillis: Long): NativeEditorDraft = copy(
        sourceUpdatedAt = savedAtMillis,
        originalContent = content
    )

    fun stillMatches(source: NativePythonFile): Boolean =
        source.id == fileId &&
            source.name == fileName &&
            source.updatedAt == sourceUpdatedAt &&
            source.content == originalContent

    companion object {
        fun from(source: NativePythonFile): NativeEditorDraft = NativeEditorDraft(
            fileId = source.id,
            fileName = source.name,
            sourceUpdatedAt = source.updatedAt,
            originalContent = source.content,
            content = source.content
        )
    }
}
