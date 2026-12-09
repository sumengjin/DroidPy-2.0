package com.termux.view;

/**
 * Pure scrollback viewport policy shared by TerminalView and unit tests.
 * A viewport at row zero follows new output; a manually scrolled viewport
 * stays anchored to the same content as rows enter the retained history.
 */
final class TerminalViewportPolicy {
    private TerminalViewportPolicy() {}

    static int preserveTopRow(int currentTopRow, int rowShift, int rowsInHistory) {
        if (currentTopRow == 0) return 0;
        int adjustedTopRow = currentTopRow - rowShift;
        int historyLimit = Math.max(0, rowsInHistory);
        return Math.max(-historyLimit, Math.min(0, adjustedTopRow));
    }
}
