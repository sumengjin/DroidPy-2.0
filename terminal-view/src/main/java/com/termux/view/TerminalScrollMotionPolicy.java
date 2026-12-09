package com.termux.view;

/** Coordinate mapping for native terminal drag and fling gestures. */
final class TerminalScrollMotionPolicy {
    private TerminalScrollMotionPolicy() {}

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

    /** Scroller runs in physical pixels; scrollback rows are mapped at the frame boundary. */
    static int flingScrollPositionPx(int topRow, float lineSpacing) {
        if (lineSpacing <= 0f) return 0;
        return Math.round(topRow * lineSpacing);
    }

    /** Keep scrollback velocity in pixels/second; mouse-wheel emulation keeps its inverted mapping. */
    static int flingVelocityY(float fingerVelocityY, float scale, boolean mouseTracking) {
        int scaledVelocity = (int) (fingerVelocityY * scale);
        return mouseTracking ? -scaledVelocity : scaledVelocity;
    }

    static int flingDeltaRowsFromPixelDistance(
        int pixelDistance, float remainder, float lineSpacing
    ) {
        if (lineSpacing <= 0f) return 0;
        return (int) ((pixelDistance + remainder) / lineSpacing);
    }

    static float flingRemainderFromPixelDistance(
        int pixelDistance, float remainder, float lineSpacing, int rows
    ) {
        if (lineSpacing <= 0f) return 0f;
        return (pixelDistance + remainder) - rows * lineSpacing;
    }
}
