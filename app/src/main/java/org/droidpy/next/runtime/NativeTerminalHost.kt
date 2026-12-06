package org.droidpy.next.runtime

import com.termux.terminal.TerminalSession
import com.termux.terminal.TerminalSessionClient
import org.droidpy.next.EmbeddedTermuxBridge

/**
 * Terminal-specific capabilities exposed by the native runtime system.
 * The UI may render the Termux session, but it does not own the bridge.
 */
interface NativeTerminalHost {
    fun createSession(client: TerminalSessionClient): TerminalSession?
    fun registerPid(session: TerminalSession, pid: Int)
    fun writeActivePythonInput(text: String): Boolean
    fun logDiagnostic(tag: String, message: String)
    fun finishSession(session: TerminalSession)
}

internal class BridgeNativeTerminalHost(
    private val bridge: EmbeddedTermuxBridge
) : NativeTerminalHost {
    override fun createSession(client: TerminalSessionClient): TerminalSession? =
        bridge.createNativeTerminalSession(client)

    override fun registerPid(session: TerminalSession, pid: Int) =
        bridge.registerNativeTerminalPid(session, pid)

    override fun writeActivePythonInput(text: String): Boolean =
        bridge.writeActivePythonInput(text)

    override fun logDiagnostic(tag: String, message: String) =
        bridge.logDiagnostic(tag, message)

    override fun finishSession(session: TerminalSession) =
        bridge.finishNativeTerminalSession(session)
}
