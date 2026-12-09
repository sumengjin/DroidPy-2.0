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
    static int flingVelocityY(float fingerVelocityY, float scale, boolean mouseTracking) {
        int scaledVelocity = (int) (fingerVelocityY * scale);
        return mouseTracking ? -scaledVelocity : scaledVelocity;
    }
}
