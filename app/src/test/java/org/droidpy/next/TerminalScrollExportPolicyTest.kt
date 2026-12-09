package org.droidpy.next

import org.junit.Assert.assertTrue
import org.junit.Test

class TerminalScrollExportPolicyTest {
    @Test
    fun keepsTerminalScrollDiagnosticsInExport() {
        val line = "[18:42:10.123] [INFO] [TerminalScroll] [v1265] scroll_touch_end action=up rawMoves=18 onScrollCalls=4 rowsApplied=7"
        val exported = DroidPyLogStore.sanitizeForExport(line)
        assertTrue(exported.contains("[TerminalScroll]"))
        assertTrue(exported.contains("scroll_touch_end"))
    }
}
