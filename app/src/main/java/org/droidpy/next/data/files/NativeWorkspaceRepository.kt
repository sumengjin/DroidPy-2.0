package org.droidpy.next.data.files

import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID

/**
 * Native workspace repository.
 *
 * The legacy snapshot remains the compatibility format, but native code can
 * now commit a single editor draft without asking the WebView to perform the
 * write. Unknown root/file fields are preserved so older app state is not
 * discarded during the staged ownership migration.
 */
class NativeWorkspaceRepository(
    private val snapshotFile: File
) {
    sealed class LoadResult {
        data object Missing : LoadResult()
        data class Ready(val snapshot: NativeWorkspaceSnapshot) : LoadResult()
        data class Invalid(val reason: LegacyWorkspaceReadResult.Reason) : LoadResult()
        data class Unavailable(val cause: IOException) : LoadResult()
    }

    sealed class SaveDraftResult {
        data class Saved(
            val snapshot: NativeWorkspaceSnapshot,
            val rawJson: String,
            val updatedFile: NativePythonFile
        ) : SaveDraftResult()
        data class Unchanged(
            val snapshot: NativeWorkspaceSnapshot,
            val rawJson: String
        ) : SaveDraftResult()
        data class Rejected(val decision: NativeEditorSaveDecision) : SaveDraftResult()
        data class InvalidSnapshot(val reason: LegacyWorkspaceReadResult.Reason) : SaveDraftResult()
        data class Unavailable(val cause: IOException) : SaveDraftResult()
    }

    enum class MutationRejection { INVALID_NAME, DUPLICATE_NAME, MISSING_FILE, LAST_FILE }

    sealed class MutationResult {
        data class Updated(val snapshot: NativeWorkspaceSnapshot, val rawJson: String) : MutationResult()
        data class Rejected(val reason: MutationRejection) : MutationResult()
        data class InvalidSnapshot(val reason: LegacyWorkspaceReadResult.Reason) : MutationResult()
        data class Unavailable(val cause: IOException) : MutationResult()
    }

    fun load(): LoadResult {
        if (!snapshotFile.exists()) return LoadResult.Missing
        val raw = try {
            snapshotFile.readText(Charsets.UTF_8)
        } catch (error: IOException) {
            return LoadResult.Unavailable(error)
        }
        return loadJson(raw)
    }

    fun loadJson(raw: String): LoadResult {
        if (raw.isBlank()) return LoadResult.Missing
        return when (val parsed = LegacyWorkspaceSnapshotReader.read(raw)) {
            LegacyWorkspaceReadResult.MissingWorkspace -> LoadResult.Missing
            is LegacyWorkspaceReadResult.Invalid -> LoadResult.Invalid(parsed.reason)
            is LegacyWorkspaceReadResult.Valid -> LoadResult.Ready(parsed.snapshot)
        }
    }

    /**
     * Applies an editor draft only when its original file revision still
     * matches. The complete legacy JSON document is retained, with only the
     * selected file's content and updatedAt fields changed.
     */
    fun saveDraft(draft: NativeEditorDraft, savedAtMillis: Long): SaveDraftResult =
        synchronized(snapshotFile.absolutePath.intern()) {
            if (!snapshotFile.exists()) {
                return@synchronized SaveDraftResult.Rejected(NativeEditorSaveDecision.Missing)
            }

            val raw = try {
                snapshotFile.readText(Charsets.UTF_8)
            } catch (error: IOException) {
                return@synchronized SaveDraftResult.Unavailable(error)
            }

            val current = when (val loaded = loadJson(raw)) {
                is LoadResult.Ready -> loaded.snapshot
                is LoadResult.Invalid -> return@synchronized SaveDraftResult.InvalidSnapshot(loaded.reason)
                is LoadResult.Unavailable -> return@synchronized SaveDraftResult.Unavailable(loaded.cause)
                LoadResult.Missing -> return@synchronized SaveDraftResult.Rejected(NativeEditorSaveDecision.Missing)
            }

            when (val decision = NativeEditorSaveContract.evaluate(draft, current.files, savedAtMillis)) {
                NativeEditorSaveDecision.Unchanged ->
                    return@synchronized SaveDraftResult.Unchanged(current, raw)
                is NativeEditorSaveDecision.Ready -> {
                    val root = try {
                        JSONObject(raw)
                    } catch (_: JSONException) {
                        return@synchronized SaveDraftResult.InvalidSnapshot(
                            LegacyWorkspaceReadResult.Reason.INVALID_JSON
                        )
                    }
                    val jsonFiles = root.optJSONArray("files")
                        ?: return@synchronized SaveDraftResult.InvalidSnapshot(
                            LegacyWorkspaceReadResult.Reason.MISSING_FILES
                        )
                    var matchingIndex = -1
                    for (index in 0 until jsonFiles.length()) {
                        val item = jsonFiles.optJSONObject(index) ?: continue
                        if (item.optString("id") == decision.updatedFile.id) {
                            if (matchingIndex >= 0) {
                                return@synchronized SaveDraftResult.Rejected(NativeEditorSaveDecision.Conflict)
                            }
                            matchingIndex = index
                        }
                    }
                    if (matchingIndex < 0) {
                        return@synchronized SaveDraftResult.Rejected(NativeEditorSaveDecision.Missing)
                    }

                    jsonFiles.getJSONObject(matchingIndex)
                        .put("content", decision.updatedFile.content)
                        .put("updatedAt", decision.updatedFile.updatedAt)
                    root.put("files", jsonFiles)
                    val nextJson = root.toString()
                    val nextSnapshot = when (val verified = loadJson(nextJson)) {
                        is LoadResult.Ready -> verified.snapshot
                        is LoadResult.Invalid -> return@synchronized SaveDraftResult.InvalidSnapshot(verified.reason)
                        is LoadResult.Unavailable -> return@synchronized SaveDraftResult.Unavailable(verified.cause)
                        LoadResult.Missing -> return@synchronized SaveDraftResult.InvalidSnapshot(
                            LegacyWorkspaceReadResult.Reason.MISSING_FILES
                        )
                    }

                    try {
                        writeAtomically(nextJson)
                    } catch (error: IOException) {
                        return@synchronized SaveDraftResult.Unavailable(error)
                    }
                    SaveDraftResult.Saved(nextSnapshot, nextJson, decision.updatedFile)
                }
                else -> SaveDraftResult.Rejected(decision)
            }
        }

    /** Makes an existing project file active and records bounded editor history. */
    fun activateFile(fileId: String, sourceJson: String? = null): MutationResult =
        mutateSnapshot(sourceJson) { root, files ->
            val exists = (0 until files.length()).any {
                files.optJSONObject(it)?.optString("id") == fileId
            }
            if (!exists) return@mutateSnapshot MutationResult.Rejected(MutationRejection.MISSING_FILE)

            root.put("activeFileId", fileId)
            val previous = root.optJSONArray("editorHistoryIds") ?: org.json.JSONArray()
            val historyIds = mutableListOf<String>()
            for (index in 0 until previous.length()) {
                val id = previous.optString(index)
                if (id != fileId && (0 until files.length()).any {
                        files.optJSONObject(it)?.optString("id") == id
                    }) {
                    historyIds += id
                }
            }
            val history = org.json.JSONArray()
            historyIds.takeLast(11).forEach(history::put)
            history.put(fileId)
            root.put("editorHistoryIds", history)
            null
        }

    /** Creates a project file in the native-owned snapshot and makes it active. */
    fun createFile(name: String, content: String = "", updatedAtMillis: Long, sourceJson: String? = null): MutationResult =
        mutateSnapshot(sourceJson) { root, files ->
            val safeName = name.trim()
            if (!isValidFileName(safeName)) return@mutateSnapshot MutationResult.Rejected(MutationRejection.INVALID_NAME)
            if ((0 until files.length()).any { files.optJSONObject(it)?.optString("name").equals(safeName, ignoreCase = true) }) {
                return@mutateSnapshot MutationResult.Rejected(MutationRejection.DUPLICATE_NAME)
            }
            val id = UUID.randomUUID().toString()
            files.put(JSONObject()
                .put("id", id)
                .put("name", safeName)
                .put("content", content)
                .put("updatedAt", updatedAtMillis))
            root.put("files", files)
            root.put("activeFileId", id)
            val history = root.optJSONArray("editorHistoryIds") ?: org.json.JSONArray()
            history.put(id)
            root.put("editorHistoryIds", history)
            null
        }

    /** Renames only the workspace entry; unknown file metadata is retained. */
    fun renameFile(fileId: String, name: String, updatedAtMillis: Long, sourceJson: String? = null): MutationResult =
        mutateSnapshot(sourceJson) { root, files ->
            val safeName = name.trim()
            if (!isValidFileName(safeName)) return@mutateSnapshot MutationResult.Rejected(MutationRejection.INVALID_NAME)
            if ((0 until files.length()).any { index ->
                    val item = files.optJSONObject(index)
                    item != null && item.optString("id") != fileId && item.optString("name").equals(safeName, ignoreCase = true)
                }) return@mutateSnapshot MutationResult.Rejected(MutationRejection.DUPLICATE_NAME)
            val item = (0 until files.length()).mapNotNull(files::optJSONObject).firstOrNull { it.optString("id") == fileId }
                ?: return@mutateSnapshot MutationResult.Rejected(MutationRejection.MISSING_FILE)
            item.put("name", safeName).put("updatedAt", updatedAtMillis)
            root.put("files", files)
            null
        }

    /** Removes a project entry and repairs active/history references atomically. */
    fun deleteFile(fileId: String, sourceJson: String? = null): MutationResult =
        mutateSnapshot(sourceJson) { root, files ->
            val index = (0 until files.length()).firstOrNull { files.optJSONObject(it)?.optString("id") == fileId }
                ?: return@mutateSnapshot MutationResult.Rejected(MutationRejection.MISSING_FILE)
            if (files.length() <= 1) return@mutateSnapshot MutationResult.Rejected(MutationRejection.LAST_FILE)
            val remaining = org.json.JSONArray()
            for (i in 0 until files.length()) if (i != index) remaining.put(files.getJSONObject(i))
            root.put("files", remaining)
            val fallbackId = remaining.getJSONObject(0).optString("id")
            if (root.optString("activeFileId") == fileId) root.put("activeFileId", fallbackId)
            val oldHistory = root.optJSONArray("editorHistoryIds") ?: org.json.JSONArray()
            val history = org.json.JSONArray()
            for (i in 0 until oldHistory.length()) {
                val id = oldHistory.optString(i)
                if (id != fileId && (0 until remaining.length()).any { remaining.optJSONObject(it)?.optString("id") == id }) history.put(id)
            }
            root.put("editorHistoryIds", history)
            null
        }

    private fun isValidFileName(name: String): Boolean =
        name.isNotBlank() && name.length <= 128 && name != "." && name != ".." &&
            name.none { it == '/' || it == '\\' || it.isISOControl() }

    /** All workspace mutations share one lock, validation pass and atomic commit. */
    private fun mutateSnapshot(
        sourceJson: String? = null,
        mutation: (JSONObject, org.json.JSONArray) -> MutationResult?
    ): MutationResult = synchronized(snapshotFile.absolutePath.intern()) {
        if (sourceJson == null && !snapshotFile.exists()) return@synchronized MutationResult.Unavailable(IOException("Workspace snapshot is missing"))
        val raw = sourceJson ?: try { snapshotFile.readText(Charsets.UTF_8) }
        catch (error: IOException) { return@synchronized MutationResult.Unavailable(error) }
        val root = try { JSONObject(raw) }
        catch (_: JSONException) { return@synchronized MutationResult.InvalidSnapshot(LegacyWorkspaceReadResult.Reason.INVALID_JSON) }
        val files = root.optJSONArray("files")
            ?: return@synchronized MutationResult.InvalidSnapshot(LegacyWorkspaceReadResult.Reason.MISSING_FILES)
        when (val loaded = loadJson(raw)) {
            is LoadResult.Invalid -> return@synchronized MutationResult.InvalidSnapshot(loaded.reason)
            is LoadResult.Unavailable -> return@synchronized MutationResult.Unavailable(loaded.cause)
            is LoadResult.Ready -> Unit
            LoadResult.Missing -> return@synchronized MutationResult.InvalidSnapshot(LegacyWorkspaceReadResult.Reason.MISSING_FILES)
        }
        mutation(root, files)?.let { return@synchronized it }
        val nextJson = root.toString()
        val nextSnapshot = when (val verified = loadJson(nextJson)) {
            is LoadResult.Ready -> verified.snapshot
            is LoadResult.Invalid -> return@synchronized MutationResult.InvalidSnapshot(verified.reason)
            is LoadResult.Unavailable -> return@synchronized MutationResult.Unavailable(verified.cause)
            LoadResult.Missing -> return@synchronized MutationResult.InvalidSnapshot(LegacyWorkspaceReadResult.Reason.MISSING_FILES)
        }
        try { writeAtomically(nextJson) }
        catch (error: IOException) { return@synchronized MutationResult.Unavailable(error) }
        MutationResult.Updated(nextSnapshot, nextJson)
    }

    private fun writeAtomically(content: String) {
        val parent = snapshotFile.parentFile
            ?: throw IOException("Workspace snapshot has no parent directory")
        if (!parent.exists() && !parent.mkdirs()) {
            throw IOException("Unable to create workspace snapshot directory")
        }
        val temporary = File(parent, ".${snapshotFile.name}.${System.nanoTime()}.tmp")
        try {
            FileOutputStream(temporary).use { output ->
                output.write(content.toByteArray(Charsets.UTF_8))
                output.flush()
                output.fd.sync()
            }
            if (!temporary.renameTo(snapshotFile)) {
                throw IOException("Unable to atomically replace workspace snapshot")
            }
        } finally {
            if (temporary.exists()) temporary.delete()
        }
    }

    fun findFile(snapshot: NativeWorkspaceSnapshot, fileId: String): NativePythonFile? =
        snapshot.files.firstOrNull { it.id == fileId }

    fun activeFile(snapshot: NativeWorkspaceSnapshot): NativePythonFile? =
        findFile(snapshot, snapshot.activeFileId)

    fun historyFiles(snapshot: NativeWorkspaceSnapshot): List<NativePythonFile> {
        val byId = snapshot.files.associateBy { it.id }
        return snapshot.editorHistoryIds.mapNotNull(byId::get)
    }
}
