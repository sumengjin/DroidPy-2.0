package org.droidpy.next.ui.settings

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TerminalScrollDiagnosticPolicyTest {
    @Test
    fun forwardsOnlyBoundedTerminalScrollEvents() {
        assertTrue(
            TerminalScrollDiagnosticPolicy.shouldForward(
                "TerminalView",
                "scroll_touch_end action=up rawMoves=18 onScrollCalls=4 rowsApplied=7"
            )
        )
        assertFalse(
            TerminalScrollDiagnosticPolicy.shouldForward(
                "TerminalView",
                "rendered terminal output must never be logged"
            )
        )
        assertFalse(
            TerminalScrollDiagnosticPolicy.shouldForward(
                "OtherView",
                "scroll_touch_end action=up rawMoves=18"
            )
        )
        assertFalse(
            TerminalScrollDiagnosticPolicy.shouldForward(
                "TerminalView",
                "scroll_touch_end " + "x".repeat(700)
            )
        )
    }
}
