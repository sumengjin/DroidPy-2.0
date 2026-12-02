package org.droidpy.next.data.files

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class NativeWorkspaceSnapshotReaderTest {
    private fun snapshot(content: String = "print('safe')"): String =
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
            .put("termuxConfig", JSONObject().put("token", ""))
            .toString()

    private fun tempDirectory() =
        File(System.getProperty("java.io.tmpdir"), "droidpy-snapshot-reader-${System.nanoTime()}").apply { mkdirs() }

    @Test
    fun validPrivateSnapshotWinsWithoutReadingBackup() {
        val directory = tempDirectory()
        try {
            val primary = File(directory, "private.json").apply { writeText(snapshot("private")) }
            val backup = File(directory, "backup.json").apply { writeText("{broken") }

            val result = NativeWorkspaceSnapshotReader.read(primary, backup)

            assertTrue(result is NativeWorkspaceSnapshotReader.ReadResult.Ready)
            result as NativeWorkspaceSnapshotReader.ReadResult.Ready
            assertFalse(result.recoveredFromBackup)
            assertEquals("private", JSONObject(result.rawJson).getJSONArray("files").getJSONObject(0).getString("content"))
            assertEquals("{broken", backup.readText())
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun invalidPrivateSnapshotRecoversAndAtomicallyRestoresValidatedBackup() {
        val directory = tempDirectory()
        try {
            val primary = File(directory, "private.json").apply { writeText("{broken") }
            val backupJson = snapshot("recovered")
            val backup = File(directory, "backup.json").apply { writeText(backupJson) }

            val result = NativeWorkspaceSnapshotReader.read(primary, backup)

            assertTrue(result is NativeWorkspaceSnapshotReader.ReadResult.Ready)
            result as NativeWorkspaceSnapshotReader.ReadResult.Ready
            assertTrue(result.recoveredFromBackup)
            assertTrue(result.restoredPrivateCopy)
            assertEquals(backupJson, result.rawJson)
            assertEquals(backupJson, primary.readText())
            assertEquals(2, directory.listFiles()?.size)
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun missingPrivateSnapshotCanBeRestoredFromValidatedBackup() {
        val directory = tempDirectory()
        try {
            val primary = File(directory, "private.json")
            val backupJson = snapshot("from backup")
            val backup = File(directory, "backup.json").apply { writeText(backupJson) }

            val result = NativeWorkspaceSnapshotReader.read(primary, backup)

            assertTrue(result is NativeWorkspaceSnapshotReader.ReadResult.Ready)
            result as NativeWorkspaceSnapshotReader.ReadResult.Ready
            assertTrue(result.recoveredFromBackup)
            assertTrue(result.restoredPrivateCopy)
            assertEquals(backupJson, primary.readText())
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun invalidCopiesAreNeverReturnedOrOverwritten() {
        val directory = tempDirectory()
        try {
            val primaryJson = "{primary broken"
            val backupJson = "{backup broken"
            val primary = File(directory, "private.json").apply { writeText(primaryJson) }
            val backup = File(directory, "backup.json").apply { writeText(backupJson) }

            val result = NativeWorkspaceSnapshotReader.read(primary, backup)

            assertTrue(result is NativeWorkspaceSnapshotReader.ReadResult.Invalid)
            assertEquals(primaryJson, primary.readText())
            assertEquals(backupJson, backup.readText())
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun oversizedPrivateCopyFallsBackToValidBackup() {
        val directory = tempDirectory()
        try {
            val primary = File(directory, "private.json").apply {
                writeText(" ".repeat(NativeWorkspaceSnapshotWriter.MAX_SNAPSHOT_BYTES + 1))
            }
            val backupJson = snapshot("bounded recovery")
            val backup = File(directory, "backup.json").apply { writeText(backupJson) }

            val result = NativeWorkspaceSnapshotReader.read(primary, backup)

            assertTrue(result is NativeWorkspaceSnapshotReader.ReadResult.Ready)
            result as NativeWorkspaceSnapshotReader.ReadResult.Ready
            assertTrue(result.recoveredFromBackup)
            assertEquals(backupJson, primary.readText())
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun missingCopiesRemainMissing() {
        val directory = tempDirectory()
        try {
            val result = NativeWorkspaceSnapshotReader.read(
                File(directory, "private.json"),
                File(directory, "backup.json")
            )
            assertTrue(result is NativeWorkspaceSnapshotReader.ReadResult.Missing)
        } finally {
            directory.deleteRecursively()
        }
    }
}
