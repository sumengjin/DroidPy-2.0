package org.droidpy.next.data.files

import org.junit.Assert.assertEquals
import org.junit.Test

class NativeEditorSaveRecoveryTest {
    private val draft = NativeEditorDraft.from(
        NativePythonFile("file-1", "main.py", "print('old')", 10L)
    ).withContent("print('new')")

    private fun snapshot(file: NativePythonFile) = NativeWorkspaceRepository.LoadResult.Ready(
        NativeWorkspaceSnapshot(
            files = listOf(file),
            activeFileId = file.id,
            editorHistoryIds = listOf(file.id)
        )
    )

    @Test
    fun recognizesCommitWhenAcknowledgementWasLost() {
        val result = NativeEditorSaveRecovery.evaluate(
            draft,
            snapshot(NativePythonFile("file-1", "main.py", "print('new')", 11L))
        )
        assertEquals(NativeEditorSaveRecoveryResult.Saved(11L), result)
    }

    @Test
    fun recognizesSnapshotThatStillHasOriginalVersion() {
        val result = NativeEditorSaveRecovery.evaluate(
            draft,
            snapshot(NativePythonFile("file-1", "main.py", "print('old')", 10L))
        )
        assertEquals(NativeEditorSaveRecoveryResult.NotApplied, result)
    }

    @Test
    fun reportsConflictWhenAnotherVersionWon() {
        val result = NativeEditorSaveRecovery.evaluate(
            draft,
            snapshot(NativePythonFile("file-1", "main.py", "print('other')", 12L))
        )
        assertEquals(NativeEditorSaveRecoveryResult.Conflict, result)
    }

    @Test
    fun reportsConflictWhenFileWasRenamed() {
        val result = NativeEditorSaveRecovery.evaluate(
            draft,
            snapshot(NativePythonFile("file-1", "renamed.py", "print('new')", 11L))
        )
        assertEquals(NativeEditorSaveRecoveryResult.Conflict, result)
    }

    @Test
    fun reportsMissingWhenFileWasDeleted() {
        val result = NativeEditorSaveRecovery.evaluate(
            draft,
            NativeWorkspaceRepository.LoadResult.Ready(
                NativeWorkspaceSnapshot(
                    files = emptyList(),
                    activeFileId = "",
                    editorHistoryIds = emptyList()
                )
            )
        )
        assertEquals(NativeEditorSaveRecoveryResult.Missing, result)
    }

    @Test
    fun keepsUnknownWhenSnapshotCannotBeTrusted() {
        assertEquals(
            NativeEditorSaveRecoveryResult.Unknown,
            NativeEditorSaveRecovery.evaluate(draft, NativeWorkspaceRepository.LoadResult.Missing)
        )
        assertEquals(
            NativeEditorSaveRecoveryResult.Unknown,
            NativeEditorSaveRecovery.evaluate(
                draft,
                NativeWorkspaceRepository.LoadResult.Invalid(LegacyWorkspaceReadResult.Reason.INVALID_JSON)
            )
        )
    }
}
