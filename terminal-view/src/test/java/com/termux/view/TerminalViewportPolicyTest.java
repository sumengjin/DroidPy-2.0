package com.termux.view;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class TerminalViewportPolicyTest {
    @Test
    public void viewportAtBottomContinuesFollowingOutput() {
        assertEquals(0, TerminalViewportPolicy.preserveTopRow(0, 12, 500));
    }

    @Test
    public void manuallyScrolledViewportStaysAnchoredWhenOutputAddsRows() {
        assertEquals(-32, TerminalViewportPolicy.preserveTopRow(-20, 12, 500));
    }

    @Test
    public void viewportDoesNotMoveWhenNoRowsEnterHistory() {
        assertEquals(-20, TerminalViewportPolicy.preserveTopRow(-20, 0, 500));
    }

    @Test
    public void viewportIsClampedWhenOldHistoryFallsOutOfBuffer() {
        assertEquals(-40, TerminalViewportPolicy.preserveTopRow(-35, 20, 40));
    }

    @Test
    public void viewportNeverMovesBelowBottomRow() {
        assertEquals(0, TerminalViewportPolicy.preserveTopRow(-2, -20, 100));
    }
    @Test
    public void upwardFingerFlingUsesTheSameDirectionAsDrag() {
        assertEquals(16, TerminalScrollMotionPolicy.flingVelocityY(-1000f, 0.5f, 30f, false));
    }

    @Test
    public void downwardFingerFlingUsesTheSameDirectionAsDrag() {
        assertEquals(-16, TerminalScrollMotionPolicy.flingVelocityY(1000f, 0.5f, 30f, false));
    }

    @Test
    public void upwardFingerDragMovesTowardOlderScrollback() {
        assertEquals(4, TerminalScrollMotionPolicy.dragRowsFromFingerDistance(120f, 0f, 30f));
    }

    @Test
    public void downwardFingerDragMovesTowardLiveBottom() {
        assertEquals(-4, TerminalScrollMotionPolicy.dragRowsFromFingerDistance(-120f, 0f, 30f));
    }

    @Test
    public void dragRemainderAccumulatesSubRowMovementWithoutLosingDirection() {
        float remainder = TerminalScrollMotionPolicy.dragRemainderFromFingerDistance(12f, 0f, 30f, 0);
        assertEquals(12f, remainder, 0.001f);
        assertEquals(1, TerminalScrollMotionPolicy.dragRowsFromFingerDistance(20f, remainder, 30f));
    }

    @Test
    public void mouseTrackingKeepsExistingWheelDirectionMapping() {
        assertEquals(500, TerminalScrollMotionPolicy.flingVelocityY(-1000f, 0.5f, 30f, true));
        assertEquals(-500, TerminalScrollMotionPolicy.flingVelocityY(1000f, 0.5f, 30f, true));
    }
}
