package org.droidpy.next.data.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class NativeEditorSaveContractTest {
    private fun source(
        id: String = "file-1",
        name: String = "main.py",
        content: String = "print('hello')",
        updatedAt: Long = 12L,
        externalPath: String? = "/storage/emulated/0/DroidPy/main.py"
    ) = NativePythonFile(id, name, content, updatedAt, externalPath)

    @Test
    fun acceptsDraftWhenSourceStillMatchesAndPreservesMetadata() {
        val original = source()
        val draft = NativeEditorDraft.from(original).withContent("print('saved')")

        val decision = NativeEditorSaveContract.evaluate(draft, listOf(original), 20L)

        val updated = (decision as NativeEditorSaveDecision.Ready).updatedFile
        assertEquals("print('saved')", updated.content)
        assertEquals(20L, updated.updatedAt)
        assertEquals(original.id, updated.id)
        assertEquals(original.name, updated.name)
        assertEquals(original.externalPath, updated.externalPath)
        assertEquals(original, source())
    }

    @Test
    fun saveTimestampAlwaysMovesForward() {
        val original = source(updatedAt = 50L)
        val draft = NativeEditorDraft.from(original).withContent("changed")

        val decision = NativeEditorSaveContract.evaluate(draft, listOf(original), 10L)

        assertEquals(51L, (decision as NativeEditorSaveDecision.Ready).updatedFile.updatedAt)
    }

    @Test
    fun rejectsMissingSourceFile() {
        val draft = NativeEditorDraft.from(source()).withContent("changed")

        assertSame(
            NativeEditorSaveDecision.Missing,
            NativeEditorSaveContract.evaluate(draft, emptyList(), 20L)
        )
    }

    @Test
    fun rejectsChangedContentTimestampOrNameAsConflict() {
        val original = source()
        val draft = NativeEditorDraft.from(original).withContent("changed")

        assertSame(
            NativeEditorSaveDecision.Conflict,
            NativeEditorSaveContract.evaluate(draft, listOf(source(content = "newer")), 20L)
        )
        assertSame(
            NativeEditorSaveDecision.Conflict,
            NativeEditorSaveContract.evaluate(draft, listOf(source(updatedAt = 13L)), 20L)
        )
        assertSame(
            NativeEditorSaveDecision.Conflict,
            NativeEditorSaveContract.evaluate(draft, listOf(source(name = "renamed.py")), 20L)
        )
    }

    @Test
    fun rejectsAmbiguousDuplicateFileIds() {
        val original = source()
        val draft = NativeEditorDraft.from(original).withContent("changed")

        assertSame(
            NativeEditorSaveDecision.Conflict,
            NativeEditorSaveContract.evaluate(draft, listOf(original, original), 20L)
        )
    }

    @Test
    fun unchangedDraftDoesNotCreateAWriteCandidate() {
        val original = source()
        val draft = NativeEditorDraft.from(original)

        assertSame(
            NativeEditorSaveDecision.Unchanged,
            NativeEditorSaveContract.evaluate(draft, listOf(original), 20L)
        )
    }

    @Test
    fun rejectsOversizedUtf8Content() {
        val original = source()
        val draft = NativeEditorDraft.from(original).withContent("繁體中文")

        assertSame(
            NativeEditorSaveDecision.InvalidDraft,
            NativeEditorSaveContract.evaluate(draft, listOf(original), 20L, maxContentBytes = 2)
        )
    }

    @Test
    fun rejectsInvalidRequestMetadata() {
        val original = source()
        val draft = NativeEditorDraft.from(original).withContent("changed")

        assertSame(
            NativeEditorSaveDecision.InvalidDraft,
            NativeEditorSaveContract.evaluate(draft.copy(fileId = " "), listOf(original), 20L)
        )
        assertSame(
            NativeEditorSaveDecision.InvalidDraft,
            NativeEditorSaveContract.evaluate(draft, listOf(original), -1L)
        )
    }
}
