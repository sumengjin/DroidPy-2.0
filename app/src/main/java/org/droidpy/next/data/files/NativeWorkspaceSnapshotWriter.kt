package org.droidpy.next.data.files

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Validated, crash-safe writer for the legacy-compatible workspace snapshot.
 *
 * The full document is intentionally retained: settings, runtime configuration,
 * crawler state and unknown legacy fields are not reconstructed or discarded.
 */
object NativeWorkspaceSnapshotWriter {
    const val MAX_SNAPSHOT_BYTES = 8 * 1024 * 1024

    fun write(target: File, rawJson: String): Boolean {
        val bytes = rawJson.toByteArray(Charsets.UTF_8)
        if (bytes.isEmpty() || bytes.size > MAX_SNAPSHOT_BYTES) return false
        if (LegacyWorkspaceSnapshotReader.read(rawJson) !is LegacyWorkspaceReadResult.Valid) return false

        val parent = target.parentFile ?: return false
        if (!parent.exists() && !parent.mkdirs()) return false
        val temporary = File(parent, ".${target.name}.${System.nanoTime()}.tmp")
        return try {
            FileOutputStream(temporary).use { output ->
                output.write(bytes)
                output.flush()
                output.fd.sync()
            }
            Files.move(
                temporary.toPath(),
                target.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING
            )
            true
        } catch (_: Exception) {
            false
        } finally {
            if (temporary.exists()) temporary.delete()
        }
    }
}
