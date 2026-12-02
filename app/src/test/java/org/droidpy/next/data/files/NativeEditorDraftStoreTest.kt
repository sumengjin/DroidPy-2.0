package org.droidpy.next.data.files

import java.io.File
import java.io.FileOutputStream
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeEditorDraftStoreTest {
    private fun tempFile(): File = File.createTempFile("droidpy-editor-draft", ".bin").apply { delete() }
    private fun draft(content: String = "print('draft')") = NativeEditorDraft(
        fileId = "file-1",
        fileName = "main.py",
        sourceUpdatedAt = 42L,
        originalContent = "print('source')",
        content = content
    )

    @Test
    fun persistsAndRestoresUnsavedDraft() {
        val file = tempFile()
        val store = NativeEditorDraftStore(file)
        assertTrue(store.save(draft()))
        val result = store.load()
        assertTrue(result is NativeEditorDraftStore.LoadResult.Ready)
        assertEquals(draft(), (result as NativeEditorDraftStore.LoadResult.Ready).draft)
        file.delete()
    }

    @Test
    fun cleanDraftRemovesJournal() {
        val file = tempFile()
        val store = NativeEditorDraftStore(file)
        assertTrue(store.save(draft()))
        assertTrue(store.save(draft().markSaved(50L)))
        assertFalse(file.exists())
    }

    @Test
    fun explicitDeleteRemovesJournal() {
        val file = tempFile()
        val store = NativeEditorDraftStore(file)
        assertTrue(store.save(draft()))
        assertTrue(store.delete())
        assertEquals(NativeEditorDraftStore.LoadResult.Missing, store.load())
    }

    @Test
    fun truncatedJournalIsNotTreatedAsEmptyDraft() {
        val file = tempFile()
        FileOutputStream(file).use { it.write(byteArrayOf(0x44, 0x50, 0x45, 0x31)) }
        assertEquals(NativeEditorDraftStore.LoadResult.Invalid, NativeEditorDraftStore(file).load())
        file.delete()
    }

    @Test
    fun rejectsOversizedDraftWithoutWriting() {
        val file = tempFile()
        val oversized = draft("x".repeat(2 * 1024 * 1024 + 1))
        assertFalse(NativeEditorDraftStore(file).save(oversized))
        assertFalse(file.exists())
    }
}
