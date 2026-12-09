package com.termux.view;

/** Coordinate mapping for native terminal drag and fling gestures. */
final class TerminalScrollMotionPolicy {
    private TerminalScrollMotionPolicy() {}

    /**
     * Convert Android's finger velocity into Scroller velocity.
     * The terminal viewport uses positive row movement for the visual direction
     * expected from an upward finger swipe. Mouse tracking preserves Termux's
     * existing wheel-emulation direction.
     */
    /**
     * GestureDetector reports positive distanceY when the finger moves upward.
     * Map this to positive row movement so the terminal history follows the
     * user's expected visual scroll direction.
     */
    static int dragRowsFromFingerDistance(float fingerDistanceY, float remainder, float lineSpacing) {
        if (lineSpacing <= 0f) return 0;
        return (int) ((fingerDistanceY + remainder) / lineSpacing);
    }

    static float dragRemainderFromFingerDistance(
        float fingerDistanceY, float remainder, float lineSpacing, int rows
    ) {
        if (lineSpacing <= 0f) return 0f;
        return (fingerDistanceY + remainder) - rows * lineSpacing;
    }

    /**
     * Scroller's scrollback coordinate is measured in terminal rows, while
     * GestureDetector reports finger velocity in pixels per second. Convert
     * pixels/second to rows/second before passing it to Scroller; otherwise
     * a normal swipe can fling hundreds of rows and snap to a history boundary.
     *
     * Mouse tracking keeps its existing pixel-like wheel-emulation coordinate.
     */
    static int flingVelocityY(
        float fingerVelocityY, float scale, float lineSpacing, boolean mouseTracking
    ) {
        if (!mouseTracking && lineSpacing <= 0f) return 0;
        float velocityInScrollerUnits = fingerVelocityY * scale;
        if (!mouseTracking) velocityInScrollerUnits /= lineSpacing;
        return -(int) velocityInScrollerUnits;
    }
}
