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
    public void upwardFingerFlingMovesTowardOlderScrollback() {
        assertEquals(-500, TerminalScrollMotionPolicy.flingVelocityY(-1000f, 0.5f, false));
    }

    @Test
    public void downwardFingerFlingMovesTowardLiveBottom() {
        assertEquals(500, TerminalScrollMotionPolicy.flingVelocityY(1000f, 0.5f, false));
    }

    @Test
    public void mouseTrackingKeepsExistingWheelDirectionMapping() {
        assertEquals(500, TerminalScrollMotionPolicy.flingVelocityY(-1000f, 0.5f, true));
        assertEquals(-500, TerminalScrollMotionPolicy.flingVelocityY(1000f, 0.5f, true));
    }
}
