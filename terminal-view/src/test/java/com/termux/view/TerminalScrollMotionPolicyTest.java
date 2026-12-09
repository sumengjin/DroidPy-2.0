package com.termux.view;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class TerminalScrollMotionPolicyTest {
    @Test
    public void convertsFingerPixelsPerSecondToRowsPerSecond() {
        assertEquals(30, TerminalScrollMotionPolicy.flingVelocityY(-1080f, 1f, 36f, false));
        assertEquals(-30, TerminalScrollMotionPolicy.flingVelocityY(1080f, 1f, 36f, false));
    }

    @Test
    public void preservesMouseTrackingVelocityMapping() {
        assertEquals(1080, TerminalScrollMotionPolicy.flingVelocityY(-1080f, 1f, 36f, true));
        assertEquals(-1080, TerminalScrollMotionPolicy.flingVelocityY(1080f, 1f, 36f, true));
    }

    @Test
    public void safelyIgnoresInvalidLineSpacingForScrollbackFling() {
        assertEquals(0, TerminalScrollMotionPolicy.flingVelocityY(-1080f, 1f, 0f, false));
    }
}
