package org.droidpy.next.data.files

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class NativeWorkspaceRepositoryTest {
    private fun tempDirectory(): File =
        File(System.getProperty("java.io.tmpdir"), "droidpy-workspace-test-${System.nanoTime()}").apply { mkdirs() }

    private fun snapshotJson(content: String = "print('before')"): String =
        JSONObject()
            .put("files", org.json.JSONArray().put(
                JSONObject()
                    .put("id", "file-1")
                    .put("name", "main.py")
                    .put("content", content)
                    .put("updatedAt", 10L)
                    .put("externalPath", "/storage/emulated/0/DroidPy/main.py")
                    .put("legacyMarker", "keep-me")
            ))
            .put("activeFileId", "file-1")
            .put("editorHistoryIds", org.json.JSONArray().put("file-1"))
            .put("settings", JSONObject().put("theme", "rose"))
            .put("termuxConfig", JSONObject().put("host", "127.0.0.1"))
            .toString()

    @Test
    fun nativeSavePersistsDraftAndPreservesUnrelatedLegacyFields() {
        val directory = tempDirectory()
        try {
            val file = File(directory, "droidpy_ide_state.json")
            file.writeText(snapshotJson(), Charsets.UTF_8)
            val repository = NativeWorkspaceRepository(file)
            val source = (repository.load() as NativeWorkspaceRepository.LoadResult.Ready).snapshot.files.single()
            val draft = NativeEditorDraft.from(source).withContent("print('native save')")

            val result = repository.saveDraft(draft, 20L)

            assertTrue(result is NativeWorkspaceRepository.SaveDraftResult.Saved)
            val persisted = JSONObject(file.readText(Charsets.UTF_8))
            assertEquals("rose", persisted.getJSONObject("settings").getString("theme"))
            assertEquals("127.0.0.1", persisted.getJSONObject("termuxConfig").getString("host"))
            val savedFile = persisted.getJSONArray("files").getJSONObject(0)
            assertEquals("print('native save')", savedFile.getString("content"))
            assertEquals(20L, savedFile.getLong("updatedAt"))
            assertEquals("keep-me", savedFile.getString("legacyMarker"))
            assertEquals("/storage/emulated/0/DroidPy/main.py", savedFile.getString("externalPath"))
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun staleDraftIsRejectedWithoutChangingSnapshot() {
        val directory = tempDirectory()
        try {
            val file = File(directory, "droidpy_ide_state.json")
            file.writeText(snapshotJson(), Charsets.UTF_8)
            val repository = NativeWorkspaceRepository(file)
            val source = (repository.load() as NativeWorkspaceRepository.LoadResult.Ready).snapshot.files.single()
            file.writeText(snapshotJson("newer content"), Charsets.UTF_8)
            val before = file.readText(Charsets.UTF_8)

            val result = repository.saveDraft(
                NativeEditorDraft.from(source).withContent("stale edit"),
                30L
            )

            assertTrue(result is NativeWorkspaceRepository.SaveDraftResult.Rejected)
            assertEquals(before, file.readText(Charsets.UTF_8))
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun unchangedDraftDoesNotRewriteSnapshot() {
        val directory = tempDirectory()
        try {
            val file = File(directory, "droidpy_ide_state.json")
            val original = snapshotJson()
            file.writeText(original, Charsets.UTF_8)
            val repository = NativeWorkspaceRepository(file)
            val source = (repository.load() as NativeWorkspaceRepository.LoadResult.Ready).snapshot.files.single()

            val result = repository.saveDraft(NativeEditorDraft.from(source), 30L)

            assertTrue(result is NativeWorkspaceRepository.SaveDraftResult.Unchanged)
            assertEquals(original, file.readText(Charsets.UTF_8))
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun invalidSnapshotIsNeverOverwritten() {
        val directory = tempDirectory()
        try {
            val file = File(directory, "droidpy_ide_state.json")
            val invalid = "{not-json"
            file.writeText(invalid, Charsets.UTF_8)
            val draft = NativeEditorDraft(
                fileId = "file-1",
                fileName = "main.py",
                sourceUpdatedAt = 10L,
                originalContent = "before",
                content = "after"
            )

            val result = NativeWorkspaceRepository(file).saveDraft(draft, 30L)

            assertTrue(result is NativeWorkspaceRepository.SaveDraftResult.InvalidSnapshot)
            assertEquals(invalid, file.readText(Charsets.UTF_8))
            assertFalse(result is NativeWorkspaceRepository.SaveDraftResult.Saved)
        } finally {
            directory.deleteRecursively()
        }
    }
    @Test
    fun createFileAddsUniqueActiveFileAndPreservesRootMetadata() {
        val directory = tempDirectory()
        try {
            val file = File(directory, "droidpy_ide_state.json")
            file.writeText(snapshotJson(), Charsets.UTF_8)
            val result = NativeWorkspaceRepository(file).createFile("tool.py", "print('new')", 40L)
            assertTrue(result is NativeWorkspaceRepository.MutationResult.Updated)
            val updated = result as NativeWorkspaceRepository.MutationResult.Updated
            assertEquals("tool.py", updated.snapshot.files.last().name)
            assertEquals("print('new')", updated.snapshot.files.last().content)
            assertEquals(updated.snapshot.files.last().id, updated.snapshot.activeFileId)
            val persisted = JSONObject(file.readText(Charsets.UTF_8))
            assertEquals("rose", persisted.getJSONObject("settings").getString("theme"))
            assertEquals("keep-me", persisted.getJSONArray("files").getJSONObject(0).getString("legacyMarker"))
        } finally { directory.deleteRecursively() }
    }

    @Test
    fun renameFilePreservesContentAndUnknownMetadataAndRejectsDuplicates() {
        val directory = tempDirectory()
        try {
            val file = File(directory, "droidpy_ide_state.json")
            file.writeText(snapshotJson(), Charsets.UTF_8)
            val repository = NativeWorkspaceRepository(file)
            val renamed = repository.renameFile("file-1", "renamed.py", 50L)
            assertTrue(renamed is NativeWorkspaceRepository.MutationResult.Updated)
            val item = JSONObject(file.readText(Charsets.UTF_8)).getJSONArray("files").getJSONObject(0)
            assertEquals("renamed.py", item.getString("name"))
            assertEquals("print('before')", item.getString("content"))
            assertEquals("keep-me", item.getString("legacyMarker"))
            assertTrue(repository.createFile("RENAMED.PY", "", 60L) is NativeWorkspaceRepository.MutationResult.Rejected)
        } finally { directory.deleteRecursively() }
    }

    @Test
    fun deleteFileRepairsActiveAndHistoryAndProtectsLastFile() {
        val directory = tempDirectory()
        try {
            val file = File(directory, "droidpy_ide_state.json")
            val root = JSONObject(snapshotJson())
            root.getJSONArray("files").put(JSONObject().put("id", "file-2").put("name", "two.py").put("content", "").put("updatedAt", 20L))
            root.getJSONArray("editorHistoryIds").put("file-2")
            file.writeText(root.toString(), Charsets.UTF_8)
            val repository = NativeWorkspaceRepository(file)
            val deleted = repository.deleteFile("file-1")
            assertTrue(deleted is NativeWorkspaceRepository.MutationResult.Updated)
            val updated = deleted as NativeWorkspaceRepository.MutationResult.Updated
            assertEquals("file-2", updated.snapshot.activeFileId)
            assertEquals(listOf("file-2"), updated.snapshot.editorHistoryIds)
            assertTrue(repository.deleteFile("file-2") is NativeWorkspaceRepository.MutationResult.Rejected)
        } finally { directory.deleteRecursively() }
    }

}
