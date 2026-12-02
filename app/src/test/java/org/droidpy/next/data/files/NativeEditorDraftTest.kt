package org.droidpy.next.data.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeEditorDraftTest {
    private fun file(content: String = "print('hello')", updatedAt: Long = 12L) =
        NativePythonFile("file-1", "main.py", content, updatedAt)

    @Test
    fun newDraftStartsCleanAndPreservesSource() {
        val source = file()
        val draft = NativeEditorDraft.from(source)

        assertFalse(draft.isDirty)
        assertEquals(source.content, draft.originalContent)
        assertEquals(source.content, draft.content)
        assertTrue(draft.stillMatches(source))
    }

    @Test
    fun editingMarksDraftDirtyWithoutChangingOriginalContent() {
        val draft = NativeEditorDraft.from(file()).withContent("print('changed')")

        assertTrue(draft.isDirty)
        assertEquals("print('hello')", draft.originalContent)
        assertEquals("print('changed')", draft.content)
    }

    @Test
    fun restoringOriginalContentClearsDirtyState() {
        val source = file()
        val draft = NativeEditorDraft.from(source)
            .withContent("temporary")
            .withContent(source.content)

        assertFalse(draft.isDirty)
    }

    @Test
    fun countsLinesAndCharactersForMultilineText() {
        val draft = NativeEditorDraft.from(file("a\nb\n"))

        assertEquals(3, draft.lineCount)
        assertEquals(4, draft.characterCount)
    }

    @Test
    fun detectsChangedOrDifferentSourceFile() {
        val draft = NativeEditorDraft.from(file())

        assertTrue(draft.stillMatches(file()))
        assertFalse(draft.stillMatches(file(content = "different")))
        assertFalse(draft.stillMatches(file(updatedAt = 13L)))
        assertFalse(draft.stillMatches(NativePythonFile("other", "main.py", "print('hello')", 12L)))
    }
    @Test
    fun markingDraftSavedMovesBaselineForwardAndClearsDirtyState() {
        val saved = NativeEditorDraft.from(file())
            .withContent("print('saved')")
            .markSaved(25L)

        assertFalse(saved.isDirty)
        assertEquals(25L, saved.sourceUpdatedAt)
        assertEquals("print('saved')", saved.originalContent)
        assertEquals("print('saved')", saved.content)
    }

}
