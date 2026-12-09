package com.termux.view;

/** Coordinate mapping for native terminal drag and fling gestures. */
final class TerminalScrollMotionPolicy {
    private TerminalScrollMotionPolicy() {}

    /**
     * Convert Android's finger velocity into Scroller velocity.
     * For scrollback, an upward finger swipe (negative Y velocity) must move
     * the viewport toward negative transcript rows. Mouse tracking preserves
     * Termux's existing wheel-emulation direction.
     */
    /**
     * GestureDetector reports positive distanceY when the finger moves upward.
     * TerminalView.doScroll() expects negative rows to reveal older output.
     */
    static int dragRowsFromFingerDistance(float fingerDistanceY, float remainder, float lineSpacing) {
        if (lineSpacing <= 0f) return 0;
        return (int) ((-fingerDistanceY + remainder) / lineSpacing);
    }

    static float dragRemainderFromFingerDistance(
        float fingerDistanceY, float remainder, float lineSpacing, int rows
    ) {
        if (lineSpacing <= 0f) return 0f;
        return (-fingerDistanceY + remainder) - rows * lineSpacing;
    }

    static int flingVelocityY(float fingerVelocityY, float scale, boolean mouseTracking) {
        int scaledVelocity = (int) (fingerVelocityY * scale);
        return mouseTracking ? -scaledVelocity : scaledVelocity;
    }
}
