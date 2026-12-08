package org.droidpy.next.ui.interaction

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GestureCoordinatorTest {
    @Test
    fun doubleBackExitRequiresTwoPressesWithinWindowAndResetsAfterExit() {
        val gate = DoubleBackExitGate(timeoutMs = 2_000L)
        assertFalse(gate.registerBack(10_000L))
        assertTrue(gate.registerBack(11_500L))
        assertFalse(gate.registerBack(12_000L))
        assertFalse(gate.registerBack(14_100L))
        assertTrue(gate.registerBack(15_000L))
    }

    @Test
    fun explicitResetCancelsPendingDoubleBackExit() {
        val gate = DoubleBackExitGate()
        assertFalse(gate.registerBack(100L))
        gate.reset()
        assertFalse(gate.registerBack(200L))
        assertTrue(gate.registerBack(300L))
    }

    @Test
    fun androidSystemBackEdgesAreReservedFromWorkspaceSwipes() {
        assertTrue(GesturePolicy.isSystemBackEdge(12f, 1000f, 24f))
        assertTrue(GesturePolicy.isSystemBackEdge(988f, 1000f, 24f))
        assertFalse(GesturePolicy.isSystemBackEdge(500f, 1000f, 24f))
    }

    @Test
    fun workspaceNavigationRejectsBothSystemBackEdgesAndNarrowTargets() {
        assertFalse(GesturePolicy.canStartWorkspaceNavigation(12f, 1000f, 24f))
        assertFalse(GesturePolicy.canStartWorkspaceNavigation(988f, 1000f, 24f))
        assertFalse(GesturePolicy.canStartWorkspaceNavigation(12f, 40f, 24f))
        assertTrue(GesturePolicy.canStartWorkspaceNavigation(500f, 1000f, 24f))
    }

    @Test
    fun phoneWorkspaceNavigationIsControlledOnlyByBottomNavigation() {
        assertFalse(GesturePolicy.allowsWorkspaceNavigationSwipe(isWide = false, useLandscapeSplit = false))
        assertFalse(GesturePolicy.allowsWorkspaceNavigationSwipe(isWide = false, useLandscapeSplit = true))
        assertTrue(GesturePolicy.allowsWorkspaceNavigationSwipe(isWide = true, useLandscapeSplit = false))
        assertFalse(GesturePolicy.allowsWorkspaceNavigationSwipe(isWide = true, useLandscapeSplit = true))
    }

    @Test
    fun gestureAxisLocksOnlyAfterSharedSlop() {
        assertEquals(GestureAxis.UNDETERMINED, resolveGestureAxis(6f, 5f, 10f))
        assertEquals(GestureAxis.HORIZONTAL, resolveGestureAxis(14f, 4f, 10f))
        assertEquals(GestureAxis.VERTICAL, resolveGestureAxis(3f, 12f, 10f))
    }

    @Test
    fun sameOwnerCannotAcquireTheSameGestureTwice() {
        val coordinator = GestureCoordinator()
        assertTrue(coordinator.tryAcquire(GestureOwner.EDITOR_CONTENT))
        assertFalse(coordinator.tryAcquire(GestureOwner.EDITOR_CONTENT))
        assertTrue(coordinator.owns(GestureOwner.EDITOR_CONTENT))
    }

    @Test
    fun overlayPreemptsDividerAndDividerCannotReleaseOverlay() {
        val coordinator = GestureCoordinator()
        assertTrue(coordinator.tryAcquire(GestureOwner.TABLET_DIVIDER))
        assertTrue(coordinator.tryAcquire(GestureOwner.OVERLAY))
        coordinator.release(GestureOwner.TABLET_DIVIDER)
        assertEquals(GestureOwner.OVERLAY, coordinator.activeOwner)
    }

    @Test
    fun lowerPriorityGestureCannotStealEditorOwnership() {
        val coordinator = GestureCoordinator()
        assertTrue(coordinator.tryAcquire(GestureOwner.EDITOR_CONTENT))
        assertFalse(coordinator.tryAcquire(GestureOwner.WORKSPACE_NAVIGATION))
        assertEquals(GestureOwner.EDITOR_CONTENT, coordinator.activeOwner)
    }

    @Test
    fun dividerAndSymbolStripSharePriorityAndCannotStealEachOther() {
        val coordinator = GestureCoordinator()
        assertTrue(coordinator.tryAcquire(GestureOwner.EDITOR_SYMBOL_STRIP))
        assertFalse(coordinator.tryAcquire(GestureOwner.TABLET_DIVIDER))
        assertTrue(coordinator.owns(GestureOwner.EDITOR_SYMBOL_STRIP))
    }

    @Test
    fun releaseOnlyClearsTheCurrentOwner() {
        val coordinator = GestureCoordinator()
        assertTrue(coordinator.tryAcquire(GestureOwner.TERMINAL_CONTENT))
        coordinator.release(GestureOwner.EDITOR_CONTENT)
        assertEquals(GestureOwner.TERMINAL_CONTENT, coordinator.activeOwner)
        coordinator.release(GestureOwner.TERMINAL_CONTENT)
        assertEquals(null, coordinator.activeOwner)
    }

    @Test
    fun cancellationAlwaysClearsOwnership() {
        val coordinator = GestureCoordinator()
        assertTrue(coordinator.tryAcquire(GestureOwner.EDITOR_SYMBOL_STRIP))
        coordinator.cancelAll()
        assertEquals(null, coordinator.activeOwner)
    }
}
