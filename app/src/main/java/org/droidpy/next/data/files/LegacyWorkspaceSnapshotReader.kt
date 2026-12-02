package org.droidpy.next.data.files

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/**
 * Read-only adapter for the JSON snapshot currently written by MainActivity.
 *
 * It extracts only workspace fields. Settings, Termux credentials, crawler
 * sessions and package state remain owned by the existing snapshot flow.
 * This class never writes, repairs, deletes or migrates the source JSON.
 */
sealed class LegacyWorkspaceReadResult {
    data object MissingWorkspace : LegacyWorkspaceReadResult()
    data class Valid(val snapshot: NativeWorkspaceSnapshot) : LegacyWorkspaceReadResult()
    data class Invalid(val reason: Reason) : LegacyWorkspaceReadResult()

    enum class Reason {
        INVALID_JSON,
        INVALID_ROOT,
        MISSING_FILES,
        INVALID_FILE_ENTRY,
        INVALID_HISTORY,
        INVALID_WORKSPACE_REFERENCES,
        UNSUPPORTED_SCHEMA
    }
}

object LegacyWorkspaceSnapshotReader {
    fun read(rawJson: String): LegacyWorkspaceReadResult {
        if (rawJson.isBlank()) return LegacyWorkspaceReadResult.MissingWorkspace

        val root = try {
            JSONObject(rawJson)
        } catch (_: JSONException) {
            return LegacyWorkspaceReadResult.Invalid(
                LegacyWorkspaceReadResult.Reason.INVALID_JSON
            )
        }

        return try {
            decodeWorkspace(root)
        } catch (_: JSONException) {
            LegacyWorkspaceReadResult.Invalid(
                LegacyWorkspaceReadResult.Reason.INVALID_ROOT
            )
        } catch (_: IllegalArgumentException) {
            LegacyWorkspaceReadResult.Invalid(
                LegacyWorkspaceReadResult.Reason.INVALID_ROOT
            )
        }
    }

    private fun decodeWorkspace(root: JSONObject): LegacyWorkspaceReadResult {
        val schemaVersion = when (val rawVersion = root.opt("schemaVersion")) {
            is Number -> rawVersion.toInt()
            JSONObject.NULL, null -> NativeWorkspaceSnapshot.CURRENT_SCHEMA_VERSION
            else -> return LegacyWorkspaceReadResult.Invalid(
                LegacyWorkspaceReadResult.Reason.UNSUPPORTED_SCHEMA
            )
        }
        if (schemaVersion != NativeWorkspaceSnapshot.CURRENT_SCHEMA_VERSION) {
            return LegacyWorkspaceReadResult.Invalid(
                LegacyWorkspaceReadResult.Reason.UNSUPPORTED_SCHEMA
            )
        }
        val rawFiles = root.opt("files")
        if (rawFiles == null || rawFiles === JSONObject.NULL) {
            return LegacyWorkspaceReadResult.MissingWorkspace
        }
        if (rawFiles !is JSONArray) {
            return LegacyWorkspaceReadResult.Invalid(
                LegacyWorkspaceReadResult.Reason.MISSING_FILES
            )
        }

        val files = ArrayList<NativePythonFile>(rawFiles.length())
        for (index in 0 until rawFiles.length()) {
            val item = rawFiles.optJSONObject(index)
                ?: return LegacyWorkspaceReadResult.Invalid(
                    LegacyWorkspaceReadResult.Reason.INVALID_FILE_ENTRY
                )

            val id = item.opt("id")
            val name = item.opt("name")
            val content = item.opt("content")
            if (id !is String || id.isBlank() || name !is String || name.isBlank() || content !is String) {
                return LegacyWorkspaceReadResult.Invalid(
                    LegacyWorkspaceReadResult.Reason.INVALID_FILE_ENTRY
                )
            }

            val updatedAt = when (val timestamp = item.opt("updatedAt")) {
                is Number -> timestamp.toLong()
                JSONObject.NULL, null -> 0L
                else -> return LegacyWorkspaceReadResult.Invalid(
                    LegacyWorkspaceReadResult.Reason.INVALID_FILE_ENTRY
                )
            }
            val externalPath = when (val path = item.opt("externalPath")) {
                is String -> path
                JSONObject.NULL, null -> null
                else -> return LegacyWorkspaceReadResult.Invalid(
                    LegacyWorkspaceReadResult.Reason.INVALID_FILE_ENTRY
                )
            }

            files += NativePythonFile(
                id = id,
                name = name,
                content = content,
                updatedAt = updatedAt,
                externalPath = externalPath
            )
        }

        if (files.isEmpty()) return LegacyWorkspaceReadResult.MissingWorkspace

        val activeFileId = when (val active = root.opt("activeFileId")) {
            is String -> active
            JSONObject.NULL, null -> files.first().id
            else -> return LegacyWorkspaceReadResult.Invalid(
                LegacyWorkspaceReadResult.Reason.INVALID_WORKSPACE_REFERENCES
            )
        }

        val history = when (val rawHistory = root.opt("editorHistoryIds")) {
            is JSONArray -> {
                val ids = ArrayList<String>(rawHistory.length())
                for (index in 0 until rawHistory.length()) {
                    val id = rawHistory.opt(index)
                    if (id !is String) {
                        return LegacyWorkspaceReadResult.Invalid(
                            LegacyWorkspaceReadResult.Reason.INVALID_HISTORY
                        )
                    }
                    ids += id
                }
                ids
            }
            JSONObject.NULL, null -> listOf(activeFileId).filter { it.isNotBlank() }
            else -> return LegacyWorkspaceReadResult.Invalid(
                LegacyWorkspaceReadResult.Reason.INVALID_HISTORY
            )
        }

        val snapshot = NativeWorkspaceSnapshot(
            files = files,
            activeFileId = activeFileId,
            editorHistoryIds = history
        )
        val validation = NativeWorkspaceDataContract.validate(snapshot)
        if (!validation.isValid) {
            val reason = if (WorkspaceDataIssue.UNSUPPORTED_SCHEMA in validation.issues) {
                LegacyWorkspaceReadResult.Reason.UNSUPPORTED_SCHEMA
            } else {
                LegacyWorkspaceReadResult.Reason.INVALID_WORKSPACE_REFERENCES
            }
            return LegacyWorkspaceReadResult.Invalid(reason)
        }

        return LegacyWorkspaceReadResult.Valid(snapshot)
    }
}
