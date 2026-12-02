package org.droidpy.next.data.files

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LegacyWorkspaceSnapshotReaderTest {
    @Test
    fun readsWorkspaceAndPreservesExternalPathAndHistory() {
        val raw = """{
            "files":[
                {"id":"f1","name":"main.py","content":"print('你好')","updatedAt":123,"externalPath":"shared/main.py"},
                {"id":"f2","name":"utils.py","content":"def helper(): pass","updatedAt":456}
            ],
            "activeFileId":"f2",
            "editorHistoryIds":["f1","f2"]
        }"""

        val result = LegacyWorkspaceSnapshotReader.read(raw)
        assertTrue(result is LegacyWorkspaceReadResult.Valid)
        val snapshot = (result as LegacyWorkspaceReadResult.Valid).snapshot
        assertEquals("f2", snapshot.activeFileId)
        assertEquals(listOf("f1", "f2"), snapshot.editorHistoryIds)
        assertEquals("shared/main.py", snapshot.files.first().externalPath)
        assertEquals(123L, snapshot.files.first().updatedAt)
        assertTrue(NativeWorkspaceDataContract.validate(snapshot).isValid)
    }

    @Test
    fun defaultsMissingActiveFileAndHistoryToFirstFile() {
        val result = LegacyWorkspaceSnapshotReader.read(
            """{"files":[{"id":"first","name":"main.py","content":"print(1)"}]}"""
        )

        assertTrue(result is LegacyWorkspaceReadResult.Valid)
        val snapshot = (result as LegacyWorkspaceReadResult.Valid).snapshot
        assertEquals("first", snapshot.activeFileId)
        assertEquals(listOf("first"), snapshot.editorHistoryIds)
        assertEquals(0L, snapshot.files.single().updatedAt)
    }

    @Test
    fun reportsMissingWorkspaceWithoutInventingFiles() {
        assertTrue(
            LegacyWorkspaceSnapshotReader.read("") is LegacyWorkspaceReadResult.MissingWorkspace
        )
        assertTrue(
            LegacyWorkspaceSnapshotReader.read("""{"settings":{}}""")
                is LegacyWorkspaceReadResult.MissingWorkspace
        )
        assertTrue(
            LegacyWorkspaceSnapshotReader.read("""{"files":[]}""")
                is LegacyWorkspaceReadResult.MissingWorkspace
        )
    }

    @Test
    fun rejectsMalformedJsonAndNonArrayFiles() {
        val malformed = LegacyWorkspaceSnapshotReader.read("""{"files":""")
        assertEquals(
            LegacyWorkspaceReadResult.Reason.INVALID_JSON,
            (malformed as LegacyWorkspaceReadResult.Invalid).reason
        )

        val wrongType = LegacyWorkspaceSnapshotReader.read("""{"files":{}}""")
        assertEquals(
            LegacyWorkspaceReadResult.Reason.MISSING_FILES,
            (wrongType as LegacyWorkspaceReadResult.Invalid).reason
        )
    }

    @Test
    fun rejectsInvalidFileRowsAndFieldTypes() {
        val nonObject = LegacyWorkspaceSnapshotReader.read("""{"files":[null]}""")
        assertEquals(
            LegacyWorkspaceReadResult.Reason.INVALID_FILE_ENTRY,
            (nonObject as LegacyWorkspaceReadResult.Invalid).reason
        )

        val wrongIdType = LegacyWorkspaceSnapshotReader.read(
            """{"files":[{"id":7,"name":"main.py","content":"print(1)"}]}"""
        )
        assertEquals(
            LegacyWorkspaceReadResult.Reason.INVALID_FILE_ENTRY,
            (wrongIdType as LegacyWorkspaceReadResult.Invalid).reason
        )
    }

    @Test
    fun rejectsBrokenActiveAndHistoryReferences() {
        val missingActive = LegacyWorkspaceSnapshotReader.read(
            """{"files":[{"id":"f1","name":"main.py","content":"x"}],"activeFileId":"missing"}"""
        )
        assertEquals(
            LegacyWorkspaceReadResult.Reason.INVALID_WORKSPACE_REFERENCES,
            (missingActive as LegacyWorkspaceReadResult.Invalid).reason
        )

        val invalidHistory = LegacyWorkspaceSnapshotReader.read(
            """{"files":[{"id":"f1","name":"main.py","content":"x"}],"editorHistoryIds":["missing"]}"""
        )
        assertEquals(
            LegacyWorkspaceReadResult.Reason.INVALID_WORKSPACE_REFERENCES,
            (invalidHistory as LegacyWorkspaceReadResult.Invalid).reason
        )

        val wrongHistoryType = LegacyWorkspaceSnapshotReader.read(
            """{"files":[{"id":"f1","name":"main.py","content":"x"}],"editorHistoryIds":"f1"}"""
        )
        assertEquals(
            LegacyWorkspaceReadResult.Reason.INVALID_HISTORY,
            (wrongHistoryType as LegacyWorkspaceReadResult.Invalid).reason
        )
    }
}
