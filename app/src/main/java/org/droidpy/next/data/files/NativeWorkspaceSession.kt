package org.droidpy.next.data.files

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException

/**
 * Owns the native editor's local workspace snapshot and crash-safe draft journal.
 * The snapshot writer validates the legacy-compatible format before any write;
 * malformed existing data is never silently replaced with a fresh workspace.
 */
class NativeWorkspaceSession(context: Context) {
    data class State(
        val snapshot: NativeWorkspaceSnapshot,
        val draft: NativeEditorDraft,
        val recoveredUnsavedDraft: Boolean,
        val recoveryConflict: Boolean
    )

    sealed class OpenResult {
        data class Ready(val state: State) : OpenResult()
        data class Failed(val reason: String) : OpenResult()
    }

    sealed class SaveResult {
        data class Saved(val state: State) : SaveResult()
        data object Conflict : SaveResult()
        data class Failed(val reason: String) : SaveResult()
    }

    private val appContext = context.applicationContext
    private val snapshotFile = File(
        appContext.filesDir,
        LegacyWorkspaceStorageKeys.IDE_SNAPSHOT_FILE
    )
    private val repository = NativeWorkspaceRepository(snapshotFile)
    private val draftStore = NativeEditorDraftStore(
        File(appContext.filesDir, "droidpy_editor_draft_v1.bin")
    )

    fun open(defaultContent: String, now: Long = System.currentTimeMillis()): OpenResult {
        var loaded = repository.load()
        if (loaded is NativeWorkspaceRepository.LoadResult.Missing) {
            val fileId = "droidpy-main"
            val raw = JSONObject()
                .put("schemaVersion", NativeWorkspaceSnapshot.CURRENT_SCHEMA_VERSION)
                .put(
                    "files",
                    JSONArray().put(
                        JSONObject()
                            .put("id", fileId)
                            .put("name", "main.py")
                            .put("content", defaultContent)
                            .put("updatedAt", now)
                    )
                )
                .put("activeFileId", fileId)
                .put("editorHistoryIds", JSONArray().put(fileId))
                .toString()
            if (!NativeWorkspaceSnapshotWriter.write(snapshotFile, raw)) {
                return OpenResult.Failed("無法建立本機工作區")
            }
            loaded = repository.load()
        }

        val snapshot = when (loaded) {
            is NativeWorkspaceRepository.LoadResult.Ready -> loaded.snapshot
            NativeWorkspaceRepository.LoadResult.Missing -> return OpenResult.Failed("工作區尚未建立")
            is NativeWorkspaceRepository.LoadResult.Invalid -> return OpenResult.Failed("工作區資料格式無效")
            is NativeWorkspaceRepository.LoadResult.Unavailable -> return OpenResult.Failed("無法讀取本機工作區")
        }
        val activeFile = repository.activeFile(snapshot)
            ?: return OpenResult.Failed("找不到目前的 Python 檔案")
        var draft = NativeEditorDraft.from(activeFile)
        var recovered = false
        var conflict = false

        when (val journal = draftStore.load()) {
            is NativeEditorDraftStore.LoadResult.Ready -> {
                when (NativeEditorSaveRecovery.evaluate(journal.draft, loaded)) {
                    is NativeEditorSaveRecoveryResult.Saved -> draftStore.delete()
                    NativeEditorSaveRecoveryResult.NotApplied -> {
                        draft = journal.draft
                        recovered = true
                    }
                    NativeEditorSaveRecoveryResult.Missing,
                    NativeEditorSaveRecoveryResult.Conflict,
                    NativeEditorSaveRecoveryResult.Unknown -> {
                        draft = journal.draft
                        conflict = true
                    }
                }
            }
            NativeEditorDraftStore.LoadResult.Invalid,
            is NativeEditorDraftStore.LoadResult.Unavailable -> conflict = true
            NativeEditorDraftStore.LoadResult.Missing -> Unit
        }

        return OpenResult.Ready(
            State(
                snapshot = snapshot,
                draft = draft,
                recoveredUnsavedDraft = recovered,
                recoveryConflict = conflict
            )
        )
    }

    /** Persist an unsaved editor journal without modifying the committed snapshot. */
    fun persistDraft(draft: NativeEditorDraft): Boolean {
        val active = (repository.load() as? NativeWorkspaceRepository.LoadResult.Ready)
            ?.snapshot?.activeFileId ?: return false
        if (active != draft.fileId) return false
        return draftStore.save(draft)
    }

    /** Commit the current file before switching to another file in the project. */
    fun activateFile(
        fileId: String,
        currentDraft: NativeEditorDraft,
        savedAtMillis: Long
    ): OpenResult {
        when (val saved = saveDraft(currentDraft, savedAtMillis)) {
            is SaveResult.Saved -> Unit
            SaveResult.Conflict -> return OpenResult.Failed("目前檔案版本衝突，草稿已保留")
            is SaveResult.Failed -> return OpenResult.Failed(saved.reason)
        }
        return when (val changed = repository.activateFile(fileId)) {
            is NativeWorkspaceRepository.MutationResult.Updated -> {
                draftStore.delete()
                open("")
            }
            is NativeWorkspaceRepository.MutationResult.Rejected ->
                OpenResult.Failed("找不到指定的 Python 檔案")
            is NativeWorkspaceRepository.MutationResult.InvalidSnapshot ->
                OpenResult.Failed("工作區資料驗證失敗")
            is NativeWorkspaceRepository.MutationResult.Unavailable ->
                OpenResult.Failed("無法切換 Python 檔案")
        }
    }

    /** Create a .py file after safely committing the file currently being edited. */
    fun createFile(
        requestedName: String,
        currentDraft: NativeEditorDraft,
        savedAtMillis: Long,
        initialContent: String = ""
    ): OpenResult {
        when (val saved = saveDraft(currentDraft, savedAtMillis)) {
            is SaveResult.Saved -> Unit
            SaveResult.Conflict -> return OpenResult.Failed("目前檔案版本衝突，草稿已保留")
            is SaveResult.Failed -> return OpenResult.Failed(saved.reason)
        }
        val trimmed = requestedName.trim()
        val safeName = if (trimmed.endsWith(".py", ignoreCase = true)) trimmed else "$trimmed.py"
        return when (val created = repository.createFile(safeName, initialContent, savedAtMillis)) {
            is NativeWorkspaceRepository.MutationResult.Updated -> {
                draftStore.delete()
                open("")
            }
            is NativeWorkspaceRepository.MutationResult.Rejected -> when (created.reason) {
                NativeWorkspaceRepository.MutationRejection.INVALID_NAME ->
                    OpenResult.Failed("檔案名稱無效")
                NativeWorkspaceRepository.MutationRejection.DUPLICATE_NAME ->
                    OpenResult.Failed("檔案名稱已存在")
                NativeWorkspaceRepository.MutationRejection.MISSING_FILE ->
                    OpenResult.Failed("找不到來源檔案")
                NativeWorkspaceRepository.MutationRejection.LAST_FILE ->
                    OpenResult.Failed("至少需要保留一個檔案")
            }
            is NativeWorkspaceRepository.MutationResult.InvalidSnapshot ->
                OpenResult.Failed("工作區資料驗證失敗")
            is NativeWorkspaceRepository.MutationResult.Unavailable ->
                OpenResult.Failed("無法建立 Python 檔案")
        }
    }


    /** Rename a project file after committing the active editor draft. */
    fun renameFile(
        fileId: String,
        requestedName: String,
        currentDraft: NativeEditorDraft,
        savedAtMillis: Long
    ): OpenResult {
        when (val saved = saveDraft(currentDraft, savedAtMillis)) {
            is SaveResult.Saved -> Unit
            SaveResult.Conflict -> return OpenResult.Failed("目前檔案版本衝突，草稿已保留")
            is SaveResult.Failed -> return OpenResult.Failed(saved.reason)
        }
        val trimmed = requestedName.trim()
        val safeName = if (trimmed.endsWith(".py", ignoreCase = true)) trimmed else "$trimmed.py"
        return when (val renamed = repository.renameFile(fileId, safeName, savedAtMillis)) {
            is NativeWorkspaceRepository.MutationResult.Updated -> {
                draftStore.delete()
                open("")
            }
            is NativeWorkspaceRepository.MutationResult.Rejected -> when (renamed.reason) {
                NativeWorkspaceRepository.MutationRejection.INVALID_NAME -> OpenResult.Failed("檔案名稱無效")
                NativeWorkspaceRepository.MutationRejection.DUPLICATE_NAME -> OpenResult.Failed("檔案名稱已存在")
                NativeWorkspaceRepository.MutationRejection.MISSING_FILE -> OpenResult.Failed("找不到指定的 Python 檔案")
                NativeWorkspaceRepository.MutationRejection.LAST_FILE -> OpenResult.Failed("至少需要保留一個檔案")
            }
            is NativeWorkspaceRepository.MutationResult.InvalidSnapshot ->
                OpenResult.Failed("工作區資料驗證失敗")
            is NativeWorkspaceRepository.MutationResult.Unavailable ->
                OpenResult.Failed("無法重新命名 Python 檔案")
        }
    }

    /** Delete a project file only after the current editor draft is safely committed. */
    fun deleteFile(
        fileId: String,
        currentDraft: NativeEditorDraft,
        savedAtMillis: Long
    ): OpenResult {
        when (val saved = saveDraft(currentDraft, savedAtMillis)) {
            is SaveResult.Saved -> Unit
            SaveResult.Conflict -> return OpenResult.Failed("目前檔案版本衝突，草稿已保留")
            is SaveResult.Failed -> return OpenResult.Failed(saved.reason)
        }
        return when (val deleted = repository.deleteFile(fileId)) {
            is NativeWorkspaceRepository.MutationResult.Updated -> {
                draftStore.delete()
                open("")
            }
            is NativeWorkspaceRepository.MutationResult.Rejected -> when (deleted.reason) {
                NativeWorkspaceRepository.MutationRejection.LAST_FILE ->
                    OpenResult.Failed("至少需要保留一個檔案，無法刪除最後一個檔案")
                NativeWorkspaceRepository.MutationRejection.MISSING_FILE ->
                    OpenResult.Failed("找不到指定的 Python 檔案")
                else -> OpenResult.Failed("無法刪除 Python 檔案")
            }
            is NativeWorkspaceRepository.MutationResult.InvalidSnapshot ->
                OpenResult.Failed("工作區資料驗證失敗")
            is NativeWorkspaceRepository.MutationResult.Unavailable ->
                OpenResult.Failed("無法刪除 Python 檔案")
        }
    }

    /** Commit only when the editor's original file revision still matches. */
    fun saveDraft(draft: NativeEditorDraft, savedAtMillis: Long): SaveResult {
        if (!draftStore.save(draft)) {
            return SaveResult.Failed("無法暫存編輯草稿")
        }
        return when (val result = repository.saveDraft(draft, savedAtMillis)) {
            is NativeWorkspaceRepository.SaveDraftResult.Saved -> {
                draftStore.delete()
                SaveResult.Saved(
                    State(
                        snapshot = result.snapshot,
                        draft = NativeEditorDraft.from(result.updatedFile),
                        recoveredUnsavedDraft = false,
                        recoveryConflict = false
                    )
                )
            }
            is NativeWorkspaceRepository.SaveDraftResult.Unchanged -> {
                draftStore.delete()
                val file = repository.activeFile(result.snapshot)
                    ?: return SaveResult.Failed("找不到已儲存的 Python 檔案")
                SaveResult.Saved(
                    State(
                        snapshot = result.snapshot,
                        draft = NativeEditorDraft.from(file),
                        recoveredUnsavedDraft = false,
                        recoveryConflict = false
                    )
                )
            }
            is NativeWorkspaceRepository.SaveDraftResult.Rejected -> SaveResult.Conflict
            is NativeWorkspaceRepository.SaveDraftResult.InvalidSnapshot ->
                SaveResult.Failed("工作區資料驗證失敗，草稿仍已保留")
            is NativeWorkspaceRepository.SaveDraftResult.Unavailable ->
                SaveResult.Failed("無法寫入工作區，草稿仍已保留")
        }
    }
}
