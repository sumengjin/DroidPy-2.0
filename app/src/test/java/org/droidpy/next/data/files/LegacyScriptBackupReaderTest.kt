package org.droidpy.next.data.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LegacyScriptBackupReaderTest {
    @Test
    fun readsStoredBackupWithLegacyOptionalFieldsMissing() {
        val raw = """[
            {
                "id":"bak-1",
                "createdAt":1000,
                "label":"舊備份",
                "files":[
                    {"name":"main.py","content":"print('繁體中文')"}
                ]
            }
        ]"""

        val result = LegacyScriptBackupReader.readStoredBackups(raw)
        assertTrue(result is LegacyScriptBackupReadResult.Valid)
        val backup = (result as LegacyScriptBackupReadResult.Valid).backups.single()
        assertEquals("bak-1", backup.id)
        assertEquals("舊備份", backup.label)
        assertEquals(NativeBackupReason.MANUAL, backup.reason)
        assertEquals(1, backup.fileCount)
        assertEquals(
            NativeWorkspaceDataContract.calculateUtf8Bytes(backup.files),
            backup.totalBytes
        )
        assertEquals("legacy-bak-1-0", backup.files.single().id)
        assertEquals(1000L, backup.files.single().updatedAt)
        assertTrue(NativeWorkspaceDataContract.validate(backup).isValid)
    }

    @Test
    fun readsAllKnownStoredBackupReasonsAndSortsNewestFirst() {
        val raw = """[
            {"id":"old","createdAt":10,"label":"Old","reason":"manual","fileCount":0,"totalBytes":0,"files":[]},
            {"id":"restore","createdAt":20,"label":"Restore","reason":"pre-restore","fileCount":0,"totalBytes":0,"files":[]},
            {"id":"import","createdAt":30,"label":"Import","reason":"import","fileCount":0,"totalBytes":0,"files":[]}
        ]"""

        val result = LegacyScriptBackupReader.readStoredBackups(raw)
        assertTrue(result is LegacyScriptBackupReadResult.Valid)
        val backups = (result as LegacyScriptBackupReadResult.Valid).backups
        assertEquals(listOf("import", "restore", "old"), backups.map { it.id })
        assertEquals(NativeBackupReason.IMPORT, backups[0].reason)
        assertEquals(NativeBackupReason.PRE_RESTORE, backups[1].reason)
        assertEquals(NativeBackupReason.MANUAL, backups[2].reason)
    }

    @Test
    fun reportsCorruptStoreInsteadOfReturningEmptyList() {
        val result = LegacyScriptBackupReader.readStoredBackups("""{"not":"an array"}""")
        assertTrue(result is LegacyScriptBackupReadResult.Invalid)
        assertFalse(result is LegacyScriptBackupReadResult.Valid)
    }

    @Test
    fun readsExportEnvelopeAndDropsExternalPathLikeLegacyImporter() {
        val raw = """{
            "format":"droidpy-script-backup-v1",
            "exportedAt":123456,
            "snapshot":{
                "label":"匯出測試",
                "files":[
                    {"id":"f1","name":" main.py ","content":"print(1)","updatedAt":42,"externalPath":"shared/main.py"}
                ]
            }
        }"""

        val result = LegacyScriptBackupReader.readImportCandidate(raw)
        assertTrue(result is LegacyBackupImportReadResult.Valid)
        val candidate = (result as LegacyBackupImportReadResult.Valid).candidate
        assertEquals("匯出測試", candidate.label)
        assertEquals("droidpy-script-backup-v1", candidate.sourceFormat)
        assertEquals(123456L, candidate.exportedAt)
        assertEquals("main.py", candidate.files.single().name)
        assertEquals(null, candidate.files.single().externalPath)
        assertEquals("f1", candidate.files.single().id)
        assertEquals(42L, candidate.files.single().updatedAt)
    }

    @Test
    fun acceptsLegacyFlatImportAndSkipsInvalidRows() {
        val raw = """{
            "label":"  舊格式  ",
            "files":[
                null,
                {"name":"   ","content":"ignored"},
                {"name":"ok.py","content":"print('ok')"}
            ]
        }"""

        val result = LegacyScriptBackupReader.readImportCandidate(raw)
        assertTrue(result is LegacyBackupImportReadResult.Valid)
        val candidate = (result as LegacyBackupImportReadResult.Valid).candidate
        assertEquals("舊格式", candidate.label)
        assertEquals(1, candidate.files.size)
        assertEquals("ok.py", candidate.files.single().name)
        assertTrue(candidate.files.single().id.startsWith("imp-"))
    }

    @Test
    fun rejectsImportWithoutUsableFiles() {
        val result = LegacyScriptBackupReader.readImportCandidate(
            """{"files":[{"name":" ","content":"x"}]}"""
        )
        assertTrue(result is LegacyBackupImportReadResult.Invalid)
    }

    @Test
    fun exportsLegacyEnvelopeWithCompleteMetadataAndUtf8Content() {
        val files = listOf(
            NativePythonFile(
                id = "file-1",
                name = "main.py",
                content = "print('繁體中文')",
                updatedAt = 42L,
                externalPath = "DroidPy/main.py"
            )
        )
        val backup = NativeScriptBackup(
            id = "bak-1",
            createdAt = 100L,
            label = "原生匯出",
            reason = NativeBackupReason.PRE_RESTORE,
            fileCount = 1,
            totalBytes = NativeWorkspaceDataContract.calculateUtf8Bytes(files),
            files = files
        )

        val encoded = NativeScriptBackupExporter.encode(backup, 123456L)
        val root = org.json.JSONObject(encoded)
        val snapshot = root.getJSONObject("snapshot")
        val exportedFile = snapshot.getJSONArray("files").getJSONObject(0)

        assertEquals(NativeScriptBackupExporter.FORMAT, root.getString("format"))
        assertEquals(123456L, root.getLong("exportedAt"))
        assertEquals("bak-1", snapshot.getString("id"))
        assertEquals("原生匯出", snapshot.getString("label"))
        assertEquals("pre-restore", snapshot.getString("reason"))
        assertEquals(1, snapshot.getInt("fileCount"))
        assertEquals(backup.totalBytes, snapshot.getLong("totalBytes"))
        assertEquals("print('繁體中文')", exportedFile.getString("content"))
        assertEquals("DroidPy/main.py", exportedFile.getString("externalPath"))

        val imported = LegacyScriptBackupReader.readImportCandidate(encoded)
        assertTrue(imported is LegacyBackupImportReadResult.Valid)
        val candidate = (imported as LegacyBackupImportReadResult.Valid).candidate
        assertEquals("原生匯出", candidate.label)
        assertEquals("main.py", candidate.files.single().name)
        assertEquals("print('繁體中文')", candidate.files.single().content)
    }

    @Test
    fun exporterRejectsInvalidBackupMetadataInsteadOfWritingCorruptJson() {
        val backup = NativeScriptBackup(
            id = "bak-invalid",
            createdAt = 100L,
            label = "Invalid",
            reason = NativeBackupReason.MANUAL,
            fileCount = 2,
            totalBytes = 0L,
            files = listOf(NativePythonFile("f1", "main.py", "x", 1L))
        )

        try {
            NativeScriptBackupExporter.encode(backup, 123L)
            throw AssertionError("Invalid backup should not be exported")
        } catch (_: IllegalArgumentException) {
            // Expected: invalid metadata must never be serialized as a backup.
        }
    }

}
