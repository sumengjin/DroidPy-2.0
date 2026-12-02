package org.droidpy.next.data.files

import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/**
 * Private, bounded journal for an unsaved native editor draft.
 *
 * It is intentionally separate from the workspace snapshot: the legacy React
 * workspace remains the only source-of-truth writer. The journal is removed
 * only after a confirmed save or an explicit discard.
 */
class NativeEditorDraftStore(private val file: File) {
    sealed class LoadResult {
        data object Missing : LoadResult()
        data class Ready(val draft: NativeEditorDraft) : LoadResult()
        data object Invalid : LoadResult()
        data class Unavailable(val cause: IOException) : LoadResult()
    }

    fun load(): LoadResult {
        if (!file.exists()) return LoadResult.Missing
        return try {
            if (!file.isFile || file.length() !in HEADER_BYTES.toLong()..MAX_JOURNAL_BYTES.toLong()) {
                return LoadResult.Invalid
            }
            DataInputStream(FileInputStream(file)).use { input ->
                if (input.readInt() != MAGIC || input.readInt() != VERSION) return LoadResult.Invalid
                val updatedAt = input.readLong()
                if (updatedAt < 0L) return LoadResult.Invalid
                val fileId = input.readBoundedString(MAX_ID_BYTES) ?: return LoadResult.Invalid
                val fileName = input.readBoundedString(MAX_NAME_BYTES) ?: return LoadResult.Invalid
                val original = input.readBoundedString(MAX_CONTENT_BYTES) ?: return LoadResult.Invalid
                val content = input.readBoundedString(MAX_CONTENT_BYTES) ?: return LoadResult.Invalid
                if (input.read() != -1 || fileId.isBlank() || fileName.isBlank() || content == original) {
                    return LoadResult.Invalid
                }
                LoadResult.Ready(
                    NativeEditorDraft(
                        fileId = fileId,
                        fileName = fileName,
                        sourceUpdatedAt = updatedAt,
                        originalContent = original,
                        content = content
                    )
                )
            }
        } catch (error: IOException) {
            LoadResult.Unavailable(error)
        } catch (_: Exception) {
            LoadResult.Invalid
        }
    }

    @Synchronized
    fun save(draft: NativeEditorDraft): Boolean {
        if (!draft.isDirty) return delete()
        val id = draft.fileId.toByteArray(StandardCharsets.UTF_8)
        val name = draft.fileName.toByteArray(StandardCharsets.UTF_8)
        val original = draft.originalContent.toByteArray(StandardCharsets.UTF_8)
        val content = draft.content.toByteArray(StandardCharsets.UTF_8)
        if (draft.fileId.isBlank() || draft.fileName.isBlank() || draft.sourceUpdatedAt < 0L ||
            id.size > MAX_ID_BYTES || name.size > MAX_NAME_BYTES ||
            original.size > MAX_CONTENT_BYTES || content.size > MAX_CONTENT_BYTES) return false

        val parent = file.parentFile ?: return false
        if (!parent.exists() && !parent.mkdirs()) return false
        val temp = File(parent, file.name + ".tmp")
        return try {
            FileOutputStream(temp).use { stream ->
                DataOutputStream(stream).use { output ->
                    output.writeInt(MAGIC)
                    output.writeInt(VERSION)
                    output.writeLong(draft.sourceUpdatedAt)
                    output.writeSizedBytes(id)
                    output.writeSizedBytes(name)
                    output.writeSizedBytes(original)
                    output.writeSizedBytes(content)
                    output.flush()
                    stream.fd.sync()
                }
            }
            if (temp.length() > MAX_JOURNAL_BYTES) {
                temp.delete()
                return false
            }
            Files.move(
                temp.toPath(),
                file.toPath(),
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING
            )
            true
        } catch (_: Exception) {
            temp.delete()
            false
        }
    }

    @Synchronized
    fun delete(): Boolean = !file.exists() || file.delete()

    private fun DataInputStream.readBoundedString(maxBytes: Int): String? {
        val length = readInt()
        if (length < 0 || length > maxBytes) return null
        val bytes = ByteArray(length)
        readFully(bytes)
        return try {
            StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
                .decode(ByteBuffer.wrap(bytes))
                .toString()
        } catch (_: Exception) {
            null
        }
    }

    private fun DataOutputStream.writeSizedBytes(bytes: ByteArray) {
        writeInt(bytes.size)
        write(bytes)
    }

    companion object {
        private const val MAGIC = 0x44504531 // DPE1
        private const val VERSION = 1
        private const val HEADER_BYTES = 16
        private const val MAX_ID_BYTES = 1024
        private const val MAX_NAME_BYTES = 4096
        private const val MAX_CONTENT_BYTES = 2 * 1024 * 1024
        private const val MAX_JOURNAL_BYTES = 2 * MAX_CONTENT_BYTES + 8192
    }
}
