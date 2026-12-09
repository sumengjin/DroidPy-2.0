package org.droidpy.next.ui.settings

import android.content.Context
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.BaseInputConnection
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import android.widget.FrameLayout
import android.text.InputType
import com.termux.terminal.TerminalSession
import com.termux.view.TerminalView

/**
 * Focusable IME host around Termux's final TerminalView.
 *
 * The Termux view remains responsible for rendering, touch selection and emulator
 * callbacks. This separate Android container owns the IME connection and sends
 * committed UTF-8 input directly to the attached PTY session.
 */
class DroidPyTerminalInputHost(
    context: Context,
    val terminalView: TerminalView,
    private val sessionProvider: () -> TerminalSession?,
    private val inputDispatcher: ((String, String) -> Boolean)? = null,
    private val diagnosticLogger: ((String) -> Unit)? = null
) : FrameLayout(context) {

    init {
        isFocusable = true
        isFocusableInTouchMode = true
        isClickable = true
        setBackgroundColor(android.graphics.Color.TRANSPARENT)
        // Termux's native long-press selection calls TerminalView.requestFocus()
        // before creating its selection handles and Copy action mode. Disabling focus
        // here makes startTextSelectionMode() return early, so long-press Copy vanishes.
        // The host still owns the IME connection and reclaims focus on ordinary taps.
        terminalView.isFocusable = true
        terminalView.isFocusableInTouchMode = true
        addView(
            terminalView,
            LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )
    }

    private fun traceInput(message: String) {
        runCatching { diagnosticLogger?.invoke(message) }
    }

    /** Reclaim the IME focus after a normal terminal tap. */
    fun requestTerminalInput() {
        post {
            if (!inputEnabled || !isAttachedToWindow) return@post
            val alreadyFocused = hasFocus()
            val focusRequested = alreadyFocused || requestFocus()
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
            if (focusRequested && !alreadyFocused) imm.restartInput(this)
            val imeShowRequested = focusRequested &&
                imm.showSoftInput(this, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT)
            val pid = sessionProvider()?.getPid() ?: 0
            traceInput(
                "input_requested focusRequested=$focusRequested hostHasFocus=${hasFocus()} terminalHasFocus=${terminalView.hasFocus()} imeShowRequested=$imeShowRequested sessionReady=${pid > 0}"
            )
            Log.i(TAG, "terminal tap requested IME; focused=${hasFocus()} sessionPid=$pid")
        }
    }

    private var touchDownAtMs: Long = 0L
    private var inputEnabled: Boolean = true

    /** Enable native focus only while the terminal is a visible, interactive pane. */
    fun setInputEnabled(enabled: Boolean): Boolean {
        if (inputEnabled == enabled) return false
        val hadFocus = hasFocus() || terminalView.hasFocus()
        inputEnabled = enabled
        isFocusable = enabled
        isFocusableInTouchMode = enabled
        terminalView.isFocusable = enabled
        terminalView.isFocusableInTouchMode = enabled
        if (!enabled) {
            clearFocus()
            terminalView.clearFocus()
            if (hadFocus) {
                val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager
                imm.hideSoftInputFromWindow(windowToken, 0)
            }
        }
        traceInput(
            "policy_changed enabled=$enabled hostHasFocus=${hasFocus()} terminalHasFocus=${terminalView.hasFocus()} hadFocus=$hadFocus"
        )
        Log.i(TAG, "terminal input focus policy enabled=$enabled hostHasFocus=${hasFocus()} terminalHasFocus=${terminalView.hasFocus()}")
        return true
    }

    override fun dispatchTouchEvent(event: android.view.MotionEvent): Boolean {
        if (event.actionMasked == android.view.MotionEvent.ACTION_DOWN) {
            touchDownAtMs = event.eventTime
        }
        val handled = super.dispatchTouchEvent(event)
        if (inputEnabled && event.actionMasked == android.view.MotionEvent.ACTION_UP &&
            event.pointerCount == 1 && event.eventTime - touchDownAtMs < 500L
        ) {
            // A short tap is an input gesture. Long-press remains exclusively owned
            // by Termux selection, so Copy/Select never gets interrupted by the IME.
            requestTerminalInput()
        }
        return handled
    }

    private fun writeToPty(text: String, source: String): Boolean {
        if (inputDispatcher?.invoke(text, source) == true) return true
        val session = sessionProvider()
        if (session == null) {
            traceInput("input_rejected source=$source reason=no_session")
            Log.w(TAG, "input dropped: no attached terminal session source=$source")
            return false
        }
        val pid = session.getPid()
        if (pid <= 0) {
            traceInput("input_rejected source=$source reason=pty_not_ready")
            Log.w(TAG, "input dropped: PTY not ready pid=$pid source=$source")
            return false
        }
        val normalized = text.replace("\r\n", "\n").replace('\n', '\r')
        val bytes = normalized.toByteArray(Charsets.UTF_8)
        if (bytes.isEmpty()) return true
        session.write(bytes, 0, bytes.size)
        traceInput("pty_input_accepted source=$source chars=${text.length} bytes=${bytes.size} pid=$pid")
        Log.i(TAG, "PTY input accepted source=$source chars=${text.length} bytes=${bytes.size} pid=$pid")
        return true
    }

    // FrameLayout is not a text editor by default. Without this override Android's
    // InputMethodManager may refuse to create the IME connection even when focused.
    override fun onCheckIsTextEditor(): Boolean = true

    override fun onCreateInputConnection(outAttrs: EditorInfo): InputConnection {
        outAttrs.inputType =
            InputType.TYPE_CLASS_TEXT or
                InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD or
                InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or
                InputType.TYPE_TEXT_FLAG_MULTI_LINE
        outAttrs.imeOptions = EditorInfo.IME_FLAG_NO_FULLSCREEN
        val sessionReady = sessionProvider()?.getPid()?.let { it > 0 } == true
        traceInput("ime_connection_created sessionReady=$sessionReady hostHasFocus=${hasFocus()}")
        Log.i(TAG, "creating PTY input host connection sessionReady=$sessionReady")
        return object : BaseInputConnection(this, true) {
            override fun commitText(text: CharSequence?, newCursorPosition: Int): Boolean {
                super.commitText(text, newCursorPosition)
                val accepted = writeToPty(text?.toString().orEmpty(), "commitText")
                getEditable()?.clear()
                return accepted
            }

            override fun deleteSurroundingText(beforeLength: Int, afterLength: Int): Boolean {
                super.deleteSurroundingText(beforeLength, afterLength)
                val backspaces = beforeLength.coerceIn(0, 64)
                val forwardDeletes = afterLength.coerceIn(0, 64)
                var accepted = true
                if (backspaces > 0) accepted = writeToPty("\u007f".repeat(backspaces), "deleteSurroundingText") && accepted
                if (forwardDeletes > 0) accepted = writeToPty("\u001b[3~".repeat(forwardDeletes), "deleteSurroundingText") && accepted
                return accepted
            }

            override fun sendKeyEvent(event: KeyEvent): Boolean {
                if (event.action != KeyEvent.ACTION_DOWN) return true
                if (event.isCtrlPressed && event.keyCode == KeyEvent.KEYCODE_C) {
                    return writeToPty("\u0003", "Ctrl+C")
                }
                val text = when (event.keyCode) {
                    KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_NUMPAD_ENTER -> "\r"
                    KeyEvent.KEYCODE_DEL -> "\u007f"
                    KeyEvent.KEYCODE_FORWARD_DEL -> "\u001b[3~"
                    KeyEvent.KEYCODE_TAB -> "\t"
                    KeyEvent.KEYCODE_ESCAPE -> "\u001b"
                    else -> null
                }
                if (text != null) return writeToPty(text, "sendKeyEvent:${event.keyCode}")
                return terminalView.dispatchKeyEvent(event)
            }
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        return terminalView.dispatchKeyEvent(event) || super.dispatchKeyEvent(event)
    }

    companion object {
        private const val TAG = "DroidPyTerminalInput"
    }
}
