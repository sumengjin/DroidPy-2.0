package org.droidpy.next.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TerminalOutputWindowPolicyTest {
    @Test fun appendsOnlyNewOutputWhenTranscriptGrows() {
        val delta = TerminalOutputWindowPolicy.diff("older output", "older output + new")
        assertEquals(" + new", delta.appendText)
        assertFalse(delta.clearTerminal)
        assertFalse(delta.rolledWindow)
    }

    @Test fun rollingWindowPreservesHistoryAndAppendsOnlyUnseenSuffix() {
        val delta = TerminalOutputWindowPolicy.diff("0123456789", "56789ABCDE")
        assertEquals("ABCDE", delta.appendText)
        assertEquals(5, delta.overlapChars)
        assertFalse(delta.clearTerminal)
        assertTrue(delta.rolledWindow)
    }

    @Test fun explicitEmptyTranscriptIsTheOnlyClearSignal() {
        val delta = TerminalOutputWindowPolicy.diff("previous output", "")
        assertTrue(delta.clearTerminal)
        assertEquals("", delta.appendText)
    }

    @Test fun unrelatedNonEmptyReplacementNeverErasesScrollback() {
        val delta = TerminalOutputWindowPolicy.diff("old transcript", "new transcript")
        assertFalse(delta.clearTerminal)
        assertEquals("new transcript", delta.appendText)
        assertTrue(delta.rolledWindow)
    }
}
