package org.droidpy.next.ui.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkspaceNavigationStateTest {
    @Test
    fun restoredSnapshotPreservesNavigationAndNormalizesInvalidValues() {
        val state = WorkspaceNavigationState()
        val restored = WorkspaceNavigationSnapshot(
            profile = WorkspaceProfile.TABLET_LANDSCAPE,
            phoneDestination = WorkspaceDestination.FILES,
            tabletDestination = WorkspaceDestination.TERMINAL,
            splitEnabled = false,
            splitRatio = 0.95f,
            overlay = WorkspaceOverlay.LOGS,
            phoneHistory = listOf(
                WorkspaceDestination.EDITOR,
                WorkspaceDestination.BROWSER
            )
        )

        val snapshot = state.restore(restored)

        assertEquals(WorkspaceProfile.TABLET_LANDSCAPE, snapshot.profile)
        assertEquals(WorkspaceDestination.FILES, snapshot.phoneDestination)
        assertEquals(WorkspaceDestination.TERMINAL, snapshot.tabletDestination)
        assertEquals(false, snapshot.splitEnabled)
        assertEquals(0.72f, snapshot.splitRatio)
        assertEquals(WorkspaceOverlay.LOGS, snapshot.overlay)
        assertEquals(
            listOf(WorkspaceDestination.EDITOR, WorkspaceDestination.BROWSER),
            snapshot.phoneHistory
        )
        assertEquals(BackDisposition.CLOSE_OVERLAY, state.handleBack())
        assertEquals(BackDisposition.NOT_HANDLED, state.handleBack())
    }

    @Test
    fun restoredHistoryIsBoundedToMostRecentEntries() {
        val state = WorkspaceNavigationState()
        val history = List(20) { WorkspaceDestination.values()[it % WorkspaceDestination.values().size] }

        state.restore(WorkspaceNavigationSnapshot(phoneHistory = history))

        assertEquals(12, state.snapshot.phoneHistory.size)
        assertEquals(history.takeLast(12), state.snapshot.phoneHistory)
    }

    @Test
    fun applyingSameProfileDoesNotRewritePhoneDestinationOrBackHistory() {
        val state = WorkspaceNavigationState(
            WorkspaceNavigationSnapshot(
                profile = WorkspaceProfile.PHONE_SINGLE,
                phoneDestination = WorkspaceDestination.FILES,
                tabletDestination = WorkspaceDestination.TERMINAL,
                phoneHistory = listOf(WorkspaceDestination.EDITOR)
            )
        )

        val snapshot = state.setProfile(WorkspaceProfile.PHONE_SINGLE)

        assertEquals(WorkspaceDestination.FILES, snapshot.phoneDestination)
        assertEquals(listOf(WorkspaceDestination.EDITOR), snapshot.phoneHistory)
        assertEquals(WorkspaceDestination.TERMINAL, snapshot.tabletDestination)
    }

    @Test
    fun phoneNavigationBuildsBoundedBackHistory() {
        val state = WorkspaceNavigationState()
        state.navigatePhone(WorkspaceDestination.FILES)
        state.navigatePhone(WorkspaceDestination.BROWSER)

        assertEquals(WorkspaceDestination.BROWSER, state.snapshot.phoneDestination)
        assertEquals(listOf(WorkspaceDestination.EDITOR, WorkspaceDestination.FILES), state.snapshot.phoneHistory)
        assertEquals(BackDisposition.POP_PHONE_HISTORY, state.handleBack())
        assertEquals(WorkspaceDestination.FILES, state.snapshot.phoneDestination)
    }

    @Test
    fun overlayConsumesBackBeforeWorkspaceHistory() {
        val state = WorkspaceNavigationState()
        state.navigatePhone(WorkspaceDestination.FILES)
        state.showOverlay(WorkspaceOverlay.SETTINGS)

        assertEquals(BackDisposition.CLOSE_OVERLAY, state.handleBack())
        assertEquals(WorkspaceOverlay.NONE, state.snapshot.overlay)
        assertEquals(WorkspaceDestination.FILES, state.snapshot.phoneDestination)
        assertEquals(BackDisposition.POP_PHONE_HISTORY, state.handleBack())
    }

    @Test
    fun profileSwitchPreservesWorkspaceAcrossTabletRotation() {
        val state = WorkspaceNavigationState()
        state.navigatePhone(WorkspaceDestination.FILES)
        state.setProfile(WorkspaceProfile.TABLET_LANDSCAPE)
        assertEquals(WorkspaceDestination.FILES, state.snapshot.tabletDestination)

        state.navigateTablet(WorkspaceDestination.TERMINAL)
        state.setProfile(WorkspaceProfile.TABLET_PORTRAIT)
        assertEquals(WorkspaceDestination.TERMINAL, state.snapshot.phoneDestination)
    }

    @Test
    fun rotationSynchronizationDoesNotPolluteBackHistory() {
        val state = WorkspaceNavigationState()
        state.navigatePhone(WorkspaceDestination.FILES)
        state.setProfile(WorkspaceProfile.TABLET_LANDSCAPE)
        state.synchronizePhone(WorkspaceDestination.FILES)

        assertEquals(listOf(WorkspaceDestination.EDITOR), state.snapshot.phoneHistory)
        assertEquals(BackDisposition.NOT_HANDLED, state.handleBack())
    }

    @Test
    fun phoneBackReturnsToEditorWhenHistoryIsEmpty() {
        val state = WorkspaceNavigationState()
        state.synchronizePhone(WorkspaceDestination.FILES)

        assertEquals(BackDisposition.RETURN_TO_EDITOR, state.handleBack())
        assertEquals(WorkspaceDestination.EDITOR, state.snapshot.phoneDestination)
        assertTrue(state.snapshot.phoneHistory.isEmpty())
        assertEquals(BackDisposition.NOT_HANDLED, state.handleBack())
    }

    @Test
    fun tabletLandscapeDoesNotReturnToPhoneEditor() {
        val state = WorkspaceNavigationState(
            WorkspaceNavigationSnapshot(
                profile = WorkspaceProfile.TABLET_LANDSCAPE,
                tabletDestination = WorkspaceDestination.FILES
            )
        )

        assertEquals(BackDisposition.NOT_HANDLED, state.handleBack())
        assertEquals(WorkspaceDestination.FILES, state.snapshot.tabletDestination)
    }

    @Test
    fun splitRatioIsClampedToUsableRange() {
        val state = WorkspaceNavigationState()
        state.setSplitRatio(0.99f)
        assertEquals(0.72f, state.snapshot.splitRatio)
        state.setSplitRatio(0.1f)
        assertEquals(0.32f, state.snapshot.splitRatio)
        assertTrue(state.snapshot.splitEnabled)
    }

    @Test
    fun tabletLandscapeDoesNotConsumePhoneBackHistory() {
        val state = WorkspaceNavigationState()
        state.navigatePhone(WorkspaceDestination.FILES)
        state.setProfile(WorkspaceProfile.TABLET_LANDSCAPE)
        assertEquals(BackDisposition.NOT_HANDLED, state.handleBack())
    }

    @Test
    fun nativeWorkspaceDestinationsAreTypedOverlaysAndConsumeBack() {
        val nativeDestinations = listOf(
            WorkspaceOverlay.WORKSPACE_FILES,
            WorkspaceOverlay.NATIVE_TERMINAL,
            WorkspaceOverlay.PACKAGE_MANAGER,
            WorkspaceOverlay.PYTHON_ENVIRONMENT,
            WorkspaceOverlay.STORAGE_MANAGER,
            WorkspaceOverlay.ABOUT,
            WorkspaceOverlay.UPDATER
        )

        nativeDestinations.forEach { destination ->
            val state = WorkspaceNavigationState()
            state.navigatePhone(WorkspaceDestination.FILES)
            state.showOverlay(destination)

            assertEquals(destination, state.snapshot.overlay)
            assertEquals(BackDisposition.CLOSE_OVERLAY, state.handleBack())
            assertEquals(WorkspaceOverlay.NONE, state.snapshot.overlay)
            assertEquals(WorkspaceDestination.FILES, state.snapshot.phoneDestination)
        }
    }

    @Test
    fun mainFilesDestinationOpensGeneralBrowserAndBackReturnsToEditor() {
        val state = WorkspaceNavigationState()
        state.restore(
            WorkspaceNavigationSnapshot(
                phoneDestination = WorkspaceDestination.FILES,
                phoneHistory = listOf(WorkspaceDestination.EDITOR, WorkspaceDestination.FILES),
                overlay = WorkspaceOverlay.FILE_BROWSER
            )
        )

        assertEquals(BackDisposition.RETURN_TO_EDITOR, state.handleBack())
        assertEquals(WorkspaceDestination.EDITOR, state.snapshot.phoneDestination)
        assertTrue(state.snapshot.phoneHistory.isEmpty())
        assertEquals(WorkspaceOverlay.NONE, state.snapshot.overlay)
    }

    @Test
    fun tabletLandscapeFilesDestinationUsesGeneralBrowserAndBackReturnsToEditor() {
        val state = WorkspaceNavigationState(
            WorkspaceNavigationSnapshot(
                profile = WorkspaceProfile.TABLET_LANDSCAPE,
                tabletDestination = WorkspaceDestination.FILES,
                overlay = WorkspaceOverlay.FILE_BROWSER
            )
        )

        assertEquals(BackDisposition.RETURN_TO_EDITOR, state.handleBack())
        assertEquals(WorkspaceDestination.EDITOR, state.snapshot.tabletDestination)
        assertEquals(WorkspaceOverlay.NONE, state.snapshot.overlay)
    }

    @Test
    fun fileBrowserOpenedFromSettingsClosesWithoutChangingWorkspaceTab() {
        val state = WorkspaceNavigationState()
        state.showOverlay(WorkspaceOverlay.FILE_BROWSER)

        assertEquals(BackDisposition.CLOSE_OVERLAY, state.handleBack())
        assertEquals(WorkspaceDestination.EDITOR, state.snapshot.phoneDestination)
        assertEquals(WorkspaceOverlay.NONE, state.snapshot.overlay)
    }

    @Test
    fun stateFlowPublishesNavigationChangesForComposeObservers() {
        val state = WorkspaceNavigationState()
        val observed = state.snapshots

        state.navigatePhone(WorkspaceDestination.FILES)
        assertEquals(WorkspaceDestination.FILES, observed.value.phoneDestination)

        state.showOverlay(WorkspaceOverlay.SETTINGS)
        assertEquals(WorkspaceOverlay.SETTINGS, observed.value.overlay)

        state.setSplitRatio(0.66f)
        assertEquals(0.66f, observed.value.splitRatio)
    }
}
