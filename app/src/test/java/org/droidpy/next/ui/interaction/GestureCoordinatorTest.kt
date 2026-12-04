package org.droidpy.next.ui.interaction

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GestureCoordinatorTest {
    @Test
    fun androidSystemBackEdgesAreReservedFromWorkspaceSwipes() {
        assertTrue(GesturePolicy.isSystemBackEdge(12f, 1000f, 24f))
        assertTrue(GesturePolicy.isSystemBackEdge(988f, 1000f, 24f))
        assertFalse(GesturePolicy.isSystemBackEdge(500f, 1000f, 24f))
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
