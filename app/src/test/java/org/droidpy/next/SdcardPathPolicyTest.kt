package org.droidpy.next

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.nio.file.Files

class SdcardPathPolicyTest {
    private fun fixture(): Pair<java.io.File, java.io.File> {
        val root = Files.createTempDirectory("droidpy-storage").toFile()
        val workspace = java.io.File(root, "DroidPy").apply { mkdirs() }
        return root to workspace
    }

    @Test fun externalPathsAreReadableOnlyWhenExplicitlyAllowed() {
        val (root, _) = fixture()
        val policy = SdcardPathPolicy(root)
        assertNull(policy.resolve("Download/input.py", allowOutsideWorkspace = false))
        assertEquals(
            java.io.File(root, "Download/input.py"),
            policy.resolve("Download/input.py", allowOutsideWorkspace = true)
        )
    }

    @Test fun workspacePathsRemainWritableAndTraversalIsRejected() {
        val (root, _) = fixture()
        val policy = SdcardPathPolicy(root)
        assertNotNull(policy.resolve("DroidPy/project/main.py"))
        assertNull(policy.resolve("DroidPy/../../Download/erase.txt"))
        assertNull(policy.resolve("../Download/erase.txt", allowOutsideWorkspace = true))
    }

    @Test fun symlinkInsideWorkspaceCannotEscapeToExternalStorage() {
        val (root, workspace) = fixture()
        val outside = java.io.File(root, "Download").apply { mkdirs() }
        Files.createSymbolicLink(
            java.io.File(workspace, "outside").toPath(),
            outside.toPath()
        )
        val policy = SdcardPathPolicy(root)
        assertNull(policy.resolve("DroidPy/outside/secret.txt"))
        assertNull(policy.resolve("DroidPy/outside/secret.txt", allowOutsideWorkspace = true))
    }

    @Test fun symlinkedWorkspaceRootIsRejected() {
        val root = Files.createTempDirectory("droidpy-storage").toFile()
        val outside = java.io.File(root, "other").apply { mkdirs() }
        Files.createSymbolicLink(java.io.File(root, "DroidPy").toPath(), outside.toPath())
        assertNull(SdcardPathPolicy(root).resolve("DroidPy/file.txt"))
    }
}
