package org.droidpy.next.ui.layout

import org.junit.Assert.assertEquals
import org.junit.Test

class AdaptiveWorkspaceLayoutTest {
    @Test
    fun onlyWideLandscapeWithSplitEnabledUsesTwoPaneProfile() {
        assertEquals(true, shouldUseLandscapeSplit(isWide = true, splitEnabled = true, isLandscape = true))
        assertEquals(false, shouldUseLandscapeSplit(isWide = true, splitEnabled = true, isLandscape = false))
        assertEquals(false, shouldUseLandscapeSplit(isWide = false, splitEnabled = true, isLandscape = true))
        assertEquals(false, shouldUseLandscapeSplit(isWide = true, splitEnabled = false, isLandscape = true))
    }

    @Test
    fun terminalInputIsDisabledBehindTheEditorButAvailableWhenVisible() {
        assertEquals(false, shouldEnableTerminalInput(DroidPyWorkspacePane.EDITOR, splitLayout = false))
        assertEquals(true, shouldEnableTerminalInput(DroidPyWorkspacePane.TERMINAL, splitLayout = false))
        assertEquals(true, shouldEnableTerminalInput(DroidPyWorkspacePane.EDITOR, splitLayout = true))
    }

    @Test
    fun inactiveSinglePaneCannotKeepEditorFocusButSplitKeepsBothPanesFocusable() {
        assertEquals(false, shouldWorkspacePaneAcceptFocus(paneActive = false, splitLayout = false))
        assertEquals(true, shouldWorkspacePaneAcceptFocus(paneActive = true, splitLayout = false))
        assertEquals(true, shouldWorkspacePaneAcceptFocus(paneActive = false, splitLayout = true))
        assertEquals(true, shouldWorkspacePaneAcceptFocus(paneActive = true, splitLayout = true))
    }

    @Test
    fun focusIsClearedOnSinglePaneSwitchButNotOnSplitPaneSwitch() {
        assertEquals(true, shouldClearWorkspaceFocusOnPaneChange(splitLayout = false))
        assertEquals(false, shouldClearWorkspaceFocusOnPaneChange(splitLayout = true))
    }

    @Test
    fun dividerMovementUsesPaneWidthExcludingTouchHandle() {
        // A 1000px window with a 48px divider has 952px shared by both panes.
        val next = adjustedWorkspaceSplitRatio(
            currentRatio = 0.58f,
            dragDeltaPx = 95.2f,
            availablePaneWidthPx = 952f,
        )

        assertEquals(0.68f, next, 0.0001f)
    }

    @Test
    fun dividerMovementClampsToUsablePaneLimits() {
        assertEquals(
            0.75f,
            adjustedWorkspaceSplitRatio(0.68f, 500f, 952f),
            0.0001f,
        )
        assertEquals(
            0.25f,
            adjustedWorkspaceSplitRatio(0.36f, -500f, 952f),
            0.0001f,
        )
    }

    @Test
    fun invalidAvailableWidthDoesNotProduceNonFiniteRatio() {
        assertEquals(
            0.58f,
            adjustedWorkspaceSplitRatio(0.58f, 100f, 0f),
            0.0001f,
        )
        assertEquals(
            0.75f,
            adjustedWorkspaceSplitRatio(0.95f, 100f, Float.NaN),
            0.0001f,
        )
    }
}
