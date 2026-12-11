package org.droidpy.next

import java.io.File

/**
 * Resolves shared-storage paths according to the bridge's read/write boundary.
 * External paths may be resolved only for explicitly permitted read operations.
 * Canonical paths are checked so traversal and existing symlink escapes are rejected.
 */
internal class SdcardPathPolicy(
    storageRoot: File,
    workspaceName: String = "DroidPy"
) {
    private val root = storageRoot.absoluteFile
    private val canonicalRoot = root.canonicalFile
    private val workspace = File(root, workspaceName)
    private val canonicalWorkspace = workspace.canonicalFile

    private fun isWithin(candidate: File, parent: File): Boolean {
        val path = candidate.canonicalPath
        val parentPath = parent.canonicalPath
        return path == parentPath || path.startsWith(parentPath + File.separator)
    }

    private fun validWorkspace(): Boolean =
        canonicalWorkspace.path == workspace.absoluteFile.path &&
            canonicalWorkspace.path != canonicalRoot.path &&
            isWithin(canonicalWorkspace, canonicalRoot)

    fun isWithinWorkspace(target: File): Boolean =
        validWorkspace() && isWithin(target, canonicalWorkspace)

    fun resolve(relPath: String, allowOutsideWorkspace: Boolean = false): File? {
        return try {
            if (!validWorkspace()) return null
            val cleaned = relPath.trim().trimStart('/')
            val isWorkspacePath =
                cleaned == workspace.name || cleaned.startsWith(workspace.name + "/")
            val candidate = when {
                cleaned.isEmpty() && allowOutsideWorkspace -> root
                cleaned.isEmpty() || cleaned == workspace.name -> workspace
                isWorkspacePath -> File(root, cleaned)
                allowOutsideWorkspace -> File(root, cleaned)
                else -> return null
            }
            val canonical = candidate.canonicalFile
            if (!isWithin(canonical, canonicalRoot)) return null

            // An explicitly external read may leave DroidPy, but a path expressed
            // under DroidPy must never escape it through a symlink.
            if (isWorkspacePath || !allowOutsideWorkspace) {
                if (!isWithin(canonical, canonicalWorkspace)) return null
            }
            candidate
        } catch (_: Exception) {
            null
        }
    }
}
