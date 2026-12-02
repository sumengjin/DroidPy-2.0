package org.droidpy.next.data.files

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeWorkspaceDataContractTest {
    private fun file(id: String, name: String = "$id.py") = NativePythonFile(
        id = id,
        name = name,
        content = "print(1)",
        updatedAt = 1L,
        externalPath = "DroidPy/$name"
    )

    @Test
    fun acceptsValidWorkspaceAndPreservesExternalPath() {
        val source = file("a")
        val snapshot = NativeWorkspaceSnapshot(
            files = listOf(source, file("b")),
            activeFileId = "a",
            editorHistoryIds = listOf("b", "a")
        )

        assertTrue(NativeWorkspaceDataContract.validate(snapshot).isValid)
        assertTrue(snapshot.files.first().externalPath == "DroidPy/a.py")
    }

    @Test
    fun rejectsDuplicateIdsAndMissingActiveFile() {
        val snapshot = NativeWorkspaceSnapshot(
            files = listOf(file("same"), file("same")),
            activeFileId = "missing",
            editorHistoryIds = listOf("same")
        )

        val issues = NativeWorkspaceDataContract.validate(snapshot).issues
        assertTrue(WorkspaceDataIssue.DUPLICATE_FILE_ID in issues)
        assertTrue(WorkspaceDataIssue.ACTIVE_FILE_NOT_FOUND in issues)
    }

    @Test
    fun rejectsBlankActiveFileReference() {
        val snapshot = NativeWorkspaceSnapshot(
            files = listOf(file("a")),
            activeFileId = "",
            editorHistoryIds = listOf("a")
        )
        assertTrue(
            WorkspaceDataIssue.ACTIVE_FILE_NOT_FOUND in
                NativeWorkspaceDataContract.validate(snapshot).issues
        )
    }

    @Test
    fun rejectsUnsupportedSchemaAndBrokenHistoryReferences() {
        val snapshot = NativeWorkspaceSnapshot(
            schemaVersion = 99,
            files = listOf(file("a")),
            activeFileId = "a",
            editorHistoryIds = listOf("missing")
        )

        val issues = NativeWorkspaceDataContract.validate(snapshot).issues
        assertTrue(WorkspaceDataIssue.UNSUPPORTED_SCHEMA in issues)
        assertTrue(WorkspaceDataIssue.HISTORY_FILE_NOT_FOUND in issues)
    }

    @Test
    fun rejectsBackupCountMismatchWithoutChangingInput() {
        val files = listOf(file("a"))
        val backup = NativeScriptBackup(
            id = "backup-1",
            createdAt = 10L,
            label = "Before migration",
            reason = NativeBackupReason.MANUAL,
            fileCount = 2,
            totalBytes = 8L,
            files = files
        )

        assertFalse(NativeWorkspaceDataContract.validate(backup).isValid)
        assertTrue(backup.files === files)
        assertTrue(backup.files.single().content == "print(1)")
    }

    @Test
    fun utf8ByteCountMatchesLegacyBlobSizeForMultilingualContent() {
        val files = listOf(
            NativePythonFile("ascii", "a.py", "print('ok')", 1L),
            NativePythonFile("unicode", "b.py", "print('繁體中文')", 2L)
        )
        val expected = files.sumOf { it.content.toByteArray(Charsets.UTF_8).size.toLong() }
        assertTrue(NativeWorkspaceDataContract.calculateUtf8Bytes(files) == expected)
        assertTrue(NativeWorkspaceDataContract.calculateUtf8Bytes(files) > files.sumOf { it.content.length.toLong() })
    }

    @Test
    fun rejectsBackupSizeThatDoesNotMatchUtf8Content() {
        val backup = NativeScriptBackup(
            id = "backup-1",
            createdAt = 10L,
            label = "Snapshot",
            reason = NativeBackupReason.MANUAL,
            fileCount = 1,
            totalBytes = 999L,
            files = listOf(file("a"))
        )
        assertTrue(
            WorkspaceDataIssue.BACKUP_SIZE_MISMATCH in
                NativeWorkspaceDataContract.validate(backup).issues
        )
    }

    @Test
    fun rejectsNegativeBackupSize() {
        val backup = NativeScriptBackup(
            id = "backup-1",
            createdAt = 10L,
            label = "Snapshot",
            reason = NativeBackupReason.PRE_RESTORE,
            fileCount = 1,
            totalBytes = -1L,
            files = listOf(file("a"))
        )

        assertTrue(
            WorkspaceDataIssue.INVALID_BACKUP_SIZE in
                NativeWorkspaceDataContract.validate(backup).issues
        )
    }
}
