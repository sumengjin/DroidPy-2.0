package org.droidpy.next.data.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class NativeScriptBackupRepositoryTest {
    private fun tempDirectory(): File =
        File(System.getProperty("java.io.tmpdir"), "droidpy-backups-test-${System.nanoTime()}").apply { mkdirs() }

    private fun sampleFiles() = listOf(
        NativePythonFile("file-1", "main.py", "print('繁體中文')", 42L, "DroidPy/main.py")
    )

    @Test
    fun createsAndReloadsNativeBackupWithLegacyCompatibleMetadata() {
        val directory = tempDirectory()
        try {
            val file = File(directory, "script_backups.json")
            val repository = NativeScriptBackupRepository(file)
            val created = repository.create(sampleFiles(), " 手動備份 ", NativeBackupReason.MANUAL, 100L)
            assertTrue(created is NativeScriptBackupRepository.MutationResult.Updated)

            val loaded = repository.load()
            assertTrue(loaded is NativeScriptBackupRepository.LoadResult.Ready)
            val backup = (loaded as NativeScriptBackupRepository.LoadResult.Ready).backups.single()
            assertEquals("手動備份", backup.label)
            assertEquals(100L, backup.createdAt)
            assertEquals(1, backup.fileCount)
            assertEquals(NativeWorkspaceDataContract.calculateUtf8Bytes(sampleFiles()), backup.totalBytes)
            assertEquals("print('繁體中文')", backup.files.single().content)
            assertEquals("DroidPy/main.py", backup.files.single().externalPath)
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun importsCandidateAndDeletesOnlyTheRequestedBackup() {
        val directory = tempDirectory()
        try {
            val repository = NativeScriptBackupRepository(File(directory, "script_backups.json"))
            val candidate = NativeBackupImportCandidate("匯入備份", sampleFiles(), "legacy", 10L)
            val imported = repository.import(candidate, 200L)
            assertTrue(imported is NativeScriptBackupRepository.MutationResult.Updated)
            val backup = (imported as NativeScriptBackupRepository.MutationResult.Updated).backups.single()
            assertEquals(NativeBackupReason.IMPORT, backup.reason)

            val deleted = repository.delete(backup.id)
            assertTrue(deleted is NativeScriptBackupRepository.MutationResult.Updated)
            assertTrue((deleted as NativeScriptBackupRepository.MutationResult.Updated).backups.isEmpty())
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun refusesToOverwriteCorruptStore() {
        val directory = tempDirectory()
        try {
            val file = File(directory, "script_backups.json")
            val corrupt = "{not-json"
            file.writeText(corrupt, Charsets.UTF_8)
            val result = NativeScriptBackupRepository(file).create(
                sampleFiles(), "新備份", NativeBackupReason.MANUAL, 300L
            )
            assertTrue(result is NativeScriptBackupRepository.MutationResult.InvalidStore)
            assertEquals(corrupt, file.readText(Charsets.UTF_8))
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun exportsAndReimportsTheEstablishedV1Envelope() {
        val directory = tempDirectory()
        try {
            val repository = NativeScriptBackupRepository(File(directory, "script_backups.json"))
            val created = repository.create(sampleFiles(), "匯出相容", NativeBackupReason.MANUAL, 500L)
            val backup = (created as NativeScriptBackupRepository.MutationResult.Updated).backups.single()
            val exported = NativeScriptBackupExporter.encode(backup, 600L)
            val root = org.json.JSONObject(exported)
            assertEquals(NativeScriptBackupExporter.FORMAT, root.getString("format"))
            assertEquals(600L, root.getLong("exportedAt"))
            val imported = LegacyScriptBackupReader.readImportCandidate(exported)
            assertTrue(imported is LegacyBackupImportReadResult.Valid)
            val candidate = (imported as LegacyBackupImportReadResult.Valid).candidate
            assertEquals("匯出相容", candidate.label)
            assertEquals("print('繁體中文')", candidate.files.single().content)
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun rejectsEmptyBackupWithoutCreatingStore() {
        val directory = tempDirectory()
        try {
            val file = File(directory, "script_backups.json")
            val result = NativeScriptBackupRepository(file).create(
                emptyList(), "空備份", NativeBackupReason.MANUAL, 400L
            )
            assertEquals(
                NativeScriptBackupRepository.MutationResult.Rejected(
                    NativeScriptBackupRepository.Rejection.EMPTY_FILES
                ),
                result
            )
            assertTrue(!file.exists())
        } finally {
            directory.deleteRecursively()
        }
    }
    @Test
    fun migratesLegacyJsonWithoutChangingItsContents() {
        val directory = tempDirectory()
        try {
            val file = File(directory, "script_backups.json")
            val legacy = """[{"id":"legacy-1","createdAt":100,"label":"舊備份","reason":"manual","fileCount":1,"totalBytes":8,"files":[{"id":"file-1","name":"main.py","content":"print(1)","updatedAt":42}]}]"""
            val repository = NativeScriptBackupRepository(file)
            assertTrue(repository.replaceFromLegacyJson(legacy))
            assertEquals(legacy, repository.readRawStore())
            val loaded = repository.load()
            assertTrue(loaded is NativeScriptBackupRepository.LoadResult.Ready)
            assertEquals("舊備份", (loaded as NativeScriptBackupRepository.LoadResult.Ready).backups.single().label)
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun rejectsInvalidLegacyJsonWithoutReplacingExistingStore() {
        val directory = tempDirectory()
        try {
            val file = File(directory, "script_backups.json")
            val original = """[]"""
            file.writeText(original, Charsets.UTF_8)
            val repository = NativeScriptBackupRepository(file)
            assertTrue(!repository.replaceFromLegacyJson("{broken"))
            assertEquals(original, file.readText(Charsets.UTF_8))
        } finally {
            directory.deleteRecursively()
        }
    }

}

