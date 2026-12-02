package org.droidpy.next.ui.navigation

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Platform-neutral navigation state used while the legacy React workspace is
 * being migrated. It deliberately contains navigation only; editor, terminal,
 * file and crawler data remain owned by their existing repositories/runtime.
 */
enum class WorkspaceDestination { EDITOR, TERMINAL, FILES, BROWSER }
enum class WorkspaceProfile { PHONE_SINGLE, TABLET_PORTRAIT, TABLET_LANDSCAPE }
enum class WorkspaceOverlay {
    NONE, SETTINGS, WORKSPACE_FILES, FILE_BROWSER, NATIVE_TERMINAL,
    PACKAGE_MANAGER, PYTHON_ENVIRONMENT, STORAGE_MANAGER, ABOUT, UPDATER,
    SCRIPT_EXAMPLES, HELP, LOGS, UPDATE
}
enum class BackDisposition { CLOSE_OVERLAY, POP_PHONE_HISTORY, RETURN_TO_EDITOR, NOT_HANDLED }

data class WorkspaceNavigationSnapshot(
    val profile: WorkspaceProfile = WorkspaceProfile.PHONE_SINGLE,
    val phoneDestination: WorkspaceDestination = WorkspaceDestination.EDITOR,
    val tabletDestination: WorkspaceDestination = WorkspaceDestination.EDITOR,
    val splitEnabled: Boolean = true,
    val splitRatio: Float = 0.58f,
    val overlay: WorkspaceOverlay = WorkspaceOverlay.NONE,
    val phoneHistory: List<WorkspaceDestination> = emptyList()
)

/**
 * Single reducer/owner for navigation transitions. Callers publish immutable
 * snapshots to UI; all mutation is synchronized so bridge and lifecycle events
 * cannot corrupt the Back history. StateFlow makes each committed snapshot
 * observable by Compose without introducing a second UI-owned navigation copy.
 */
class WorkspaceNavigationState(initial: WorkspaceNavigationSnapshot = WorkspaceNavigationSnapshot()) {
    private val mutableSnapshot = MutableStateFlow(initial.normalized())

    /** Observable immutable snapshots for Compose and other native UI consumers. */
    val snapshots: StateFlow<WorkspaceNavigationSnapshot> = mutableSnapshot.asStateFlow()

    val snapshot: WorkspaceNavigationSnapshot
        get() = mutableSnapshot.value

    /** Restore a previously saved snapshot without creating navigation history. */
    @Synchronized
    fun restore(snapshot: WorkspaceNavigationSnapshot): WorkspaceNavigationSnapshot {
        mutableSnapshot.value = snapshot.normalized()
        return mutableSnapshot.value
    }

    @Synchronized
    fun navigatePhone(destination: WorkspaceDestination): WorkspaceNavigationSnapshot {
        val old = snapshot
        if (old.phoneDestination == destination) return old
        val history = (old.phoneHistory + old.phoneDestination).takeLast(MAX_HISTORY)
        return old.copy(phoneDestination = destination, phoneHistory = history).publish()
    }

    /** Apply a profile/rotation restoration without adding a Back-history entry. */
    @Synchronized
    fun synchronizePhone(destination: WorkspaceDestination): WorkspaceNavigationSnapshot =
        snapshot.copy(phoneDestination = destination).publish()

    @Synchronized
    fun navigateTablet(destination: WorkspaceDestination): WorkspaceNavigationSnapshot =
        snapshot.copy(tabletDestination = destination).publish()

    @Synchronized
    fun setProfile(profile: WorkspaceProfile): WorkspaceNavigationSnapshot {
        val old = snapshot
        // Reapplying the current profile must be idempotent. The JS bridge
        // synchronizes on UI changes, and a same-profile call must not rewrite
        // the active phone destination from a stale tablet destination.
        if (old.profile == profile) return old
        val next = when (profile) {
            WorkspaceProfile.TABLET_LANDSCAPE -> old.copy(
                profile = profile,
                tabletDestination = old.phoneDestination
                    .takeIf { it != WorkspaceDestination.TERMINAL }
                    ?: WorkspaceDestination.TERMINAL
            )
            WorkspaceProfile.PHONE_SINGLE, WorkspaceProfile.TABLET_PORTRAIT -> old.copy(
                profile = profile,
                phoneDestination = old.tabletDestination
            )
        }
        return next.publish()
    }

    @Synchronized
    fun setSplitEnabled(enabled: Boolean): WorkspaceNavigationSnapshot =
        snapshot.copy(splitEnabled = enabled).publish()

    @Synchronized
    fun setSplitRatio(ratio: Float): WorkspaceNavigationSnapshot =
        snapshot.copy(splitRatio = ratio).publish()

    @Synchronized
    fun showOverlay(overlay: WorkspaceOverlay): WorkspaceNavigationSnapshot =
        snapshot.copy(overlay = overlay).publish()

    @Synchronized
    fun handleBack(): BackDisposition {
        val old = snapshot
        if (old.overlay == WorkspaceOverlay.FILE_BROWSER && old.profile == WorkspaceProfile.TABLET_LANDSCAPE &&
            old.tabletDestination == WorkspaceDestination.FILES
        ) {
            mutableSnapshot.value = old.copy(
                overlay = WorkspaceOverlay.NONE,
                tabletDestination = WorkspaceDestination.EDITOR
            )
            return BackDisposition.RETURN_TO_EDITOR
        }
        if (old.overlay == WorkspaceOverlay.FILE_BROWSER && old.phoneDestination == WorkspaceDestination.FILES) {
            // The general file browser is a separate entry from project files.
            // Returning to the old FILES tab would reopen the legacy project manager
            // underneath the browser, so always return to the main editor workspace.
            mutableSnapshot.value = old.copy(
                overlay = WorkspaceOverlay.NONE,
                phoneDestination = WorkspaceDestination.EDITOR,
                phoneHistory = emptyList()
            )
            return BackDisposition.RETURN_TO_EDITOR
        }
        if (old.overlay != WorkspaceOverlay.NONE) {
            mutableSnapshot.value = old.copy(overlay = WorkspaceOverlay.NONE)
            return BackDisposition.CLOSE_OVERLAY
        }
        if (old.profile != WorkspaceProfile.TABLET_LANDSCAPE && old.phoneHistory.isNotEmpty()) {
            val previous = old.phoneHistory.last()
            mutableSnapshot.value = old.copy(
                phoneDestination = previous,
                phoneHistory = old.phoneHistory.dropLast(1)
            )
            return BackDisposition.POP_PHONE_HISTORY
        }
        if (old.profile != WorkspaceProfile.TABLET_LANDSCAPE &&
            old.phoneDestination != WorkspaceDestination.EDITOR
        ) {
            mutableSnapshot.value = old.copy(
                phoneDestination = WorkspaceDestination.EDITOR,
                phoneHistory = emptyList()
            )
            return BackDisposition.RETURN_TO_EDITOR
        }
        return BackDisposition.NOT_HANDLED
    }

    private fun WorkspaceNavigationSnapshot.publish(): WorkspaceNavigationSnapshot {
        mutableSnapshot.value = normalized()
        return mutableSnapshot.value
    }

    private fun WorkspaceNavigationSnapshot.normalized(): WorkspaceNavigationSnapshot =
        copy(
            splitRatio = splitRatio.coerceIn(MIN_SPLIT_RATIO, MAX_SPLIT_RATIO),
            phoneHistory = phoneHistory.takeLast(MAX_HISTORY)
        )

    private companion object {
        const val MAX_HISTORY = 12
        const val MIN_SPLIT_RATIO = 0.32f
        const val MAX_SPLIT_RATIO = 0.72f
    }
}
