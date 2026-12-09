package com.termux.view;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class TerminalScrollMotionPolicyTest {
    @Test
    public void mapsScrollbackRowsToPhysicalScrollerPixels() {
        assertEquals(-360, TerminalScrollMotionPolicy.flingScrollPositionPx(-10, 36f));
        assertEquals(360, TerminalScrollMotionPolicy.flingScrollPositionPx(10, 36f));
    }

    @Test
    public void preservesPhysicalFingerVelocityForScrollerDeceleration() {
        assertEquals(1080, TerminalScrollMotionPolicy.flingVelocityY(-1080f, 1f, false));
        assertEquals(-1080, TerminalScrollMotionPolicy.flingVelocityY(1080f, 1f, false));
    }

    @Test
    public void convertsFlingPixelDeltasToRowsAndKeepsFractionalRemainder() {
        int firstRows = TerminalScrollMotionPolicy.flingDeltaRowsFromPixelDistance(50, 0f, 36f);
        float remainder = TerminalScrollMotionPolicy.flingRemainderFromPixelDistance(
            50, 0f, 36f, firstRows
        );
        assertEquals(1, firstRows);
        assertEquals(14f, remainder, 0.001f);

        int secondRows = TerminalScrollMotionPolicy.flingDeltaRowsFromPixelDistance(30, remainder, 36f);
        float secondRemainder = TerminalScrollMotionPolicy.flingRemainderFromPixelDistance(
            30, remainder, 36f, secondRows
        );
        assertEquals(1, secondRows);
        assertEquals(8f, secondRemainder, 0.001f);
    }

    @Test
    public void safelyIgnoresInvalidLineSpacing() {
        assertEquals(0, TerminalScrollMotionPolicy.flingScrollPositionPx(-10, 0f));
        assertEquals(0, TerminalScrollMotionPolicy.flingDeltaRowsFromPixelDistance(50, 0f, 0f));
    }
}
