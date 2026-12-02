package org.droidpy.next.data.files

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class NativeWorkspaceSnapshotWriterTest {
    private fun snapshot(content: String = "print('saved')"): String =
        JSONObject()
            .put("files", JSONArray().put(
                JSONObject()
                    .put("id", "file-1")
                    .put("name", "main.py")
                    .put("content", content)
                    .put("updatedAt", 10L)
                    .put("legacyMarker", "preserve")
            ))
            .put("activeFileId", "file-1")
            .put("editorHistoryIds", JSONArray().put("file-1"))
            .put("settings", JSONObject().put("theme", "rose"))
            .put("termuxConfig", JSONObject().put("token", "private-token"))
            .toString()

    private fun tempDirectory() =
        File(System.getProperty("java.io.tmpdir"), "droidpy-snapshot-writer-${System.nanoTime()}").apply { mkdirs() }

    @Test
    fun validSnapshotIsAtomicallyReplacedWithoutDroppingLegacyFields() {
        val directory = tempDirectory()
        try {
            val target = File(directory, "workspace.json")
            target.writeText(snapshot("old"), Charsets.UTF_8)

            assertTrue(NativeWorkspaceSnapshotWriter.write(target, snapshot("new")))

            val saved = JSONObject(target.readText(Charsets.UTF_8))
            assertEquals("new", saved.getJSONArray("files").getJSONObject(0).getString("content"))
            assertEquals("preserve", saved.getJSONArray("files").getJSONObject(0).getString("legacyMarker"))
            assertEquals("rose", saved.getJSONObject("settings").getString("theme"))
            assertEquals("private-token", saved.getJSONObject("termuxConfig").getString("token"))
            assertEquals(1, directory.listFiles()?.size)
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun invalidSnapshotNeverOverwritesPreviousGoodCopy() {
        val directory = tempDirectory()
        try {
            val target = File(directory, "workspace.json")
            val original = snapshot("keep")
            target.writeText(original, Charsets.UTF_8)

            assertFalse(NativeWorkspaceSnapshotWriter.write(target, "{broken"))
            assertFalse(NativeWorkspaceSnapshotWriter.write(target, """{"files":[]}"""))
            assertEquals(original, target.readText(Charsets.UTF_8))
            assertEquals(1, directory.listFiles()?.size)
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun oversizedSnapshotIsRejectedBeforeTouchingDisk() {
        val directory = tempDirectory()
        try {
            val target = File(directory, "workspace.json")
            val original = snapshot("safe")
            target.writeText(original, Charsets.UTF_8)
            val oversized = " ".repeat(NativeWorkspaceSnapshotWriter.MAX_SNAPSHOT_BYTES + 1)

            assertFalse(NativeWorkspaceSnapshotWriter.write(target, oversized))
            assertEquals(original, target.readText(Charsets.UTF_8))
        } finally {
            directory.deleteRecursively()
        }
    }
}
