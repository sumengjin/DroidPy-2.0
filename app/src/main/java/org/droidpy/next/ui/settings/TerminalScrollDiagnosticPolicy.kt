package org.droidpy.next.ui.settings

/**
 * Only forward the TerminalView's numeric scroll diagnostics.
 * Terminal input, rendered text, clipboard content and other callbacks stay private.
 */
internal object TerminalScrollDiagnosticPolicy {
    fun shouldForward(tag: String, message: String): Boolean =
        tag == "TerminalView" &&
            message.startsWith("scroll_") &&
            message.length <= 600
}
