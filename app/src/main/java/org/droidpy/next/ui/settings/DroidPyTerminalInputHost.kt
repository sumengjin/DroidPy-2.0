package org.droidpy.next.ui.settings

import android.content.Context
import android.util.Log
import android.view.KeyEvent
import android.view.MotionEvent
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

    /**
     * Reclaim the actual Android input focus after a normal terminal tap.
     *
     * TerminalView is focusable for Termux selection mode, so it can remain the
     * focused child even while this parent reports hasFocus() == true. The IME
     * connection, however, belongs to this host. Transfer focus to the host
     * before asking InputMethodManager to show the keyboard.
     */
    fun requestTerminalInput() {
        post {
            if (!inputEnabled || !isAttachedToWindow) return@post

            val terminalWasFocused = terminalView.isFocused
            if (terminalWasFocused) terminalView.clearFocus()

            val focusRequested = isFocused || requestFocus()
            val hostIsFocused = isFocused
            val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as android.view.inputmethod.InputMethodManager

            if (focusRequested && hostIsFocused) {
                // Rebuild the connection for the view that actually owns the PTY
                // InputConnection. Show on the next UI-queue turn so Android has
                // time to query onCreateInputConnection() after the focus transfer.
                imm.restartInput(this)
                post {
                    if (!inputEnabled || !isAttachedToWindow || !isFocused || !hasWindowFocus()) {
                        traceInput(
                            "ime_show_skipped enabled=$inputEnabled attached=$isAttachedToWindow hostIsFocused=$isFocused windowHasFocus=${hasWindowFocus()}"
                        )
                        return@post
                    }
                    val imeShowRequested = imm.showSoftInput(
                        this,
                        android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT
                    )
                    val pid = sessionProvider()?.getPid() ?: 0
                    traceInput(
                        "input_requested focusRequested=$focusRequested hostIsFocused=$isFocused terminalIsFocused=${terminalView.isFocused} hostHasFocus=${hasFocus()} windowHasFocus=${hasWindowFocus()} imeShowRequested=$imeShowRequested sessionReady=${pid > 0}"
                    )
                    Log.i(TAG, "terminal tap requested IME; hostFocused=$isFocused windowFocused=${hasWindowFocus()} sessionPid=$pid")
                }
            } else {
                val pid = sessionProvider()?.getPid() ?: 0
                traceInput(
                    "input_requested focusRequested=$focusRequested hostIsFocused=$hostIsFocused terminalIsFocused=${terminalView.isFocused} hostHasFocus=${hasFocus()} windowHasFocus=${hasWindowFocus()} imeShowRequested=false sessionReady=${pid > 0}"
                )
            }
        }
    }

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

    private fun writeToPty(text: String, source: String): Boolean {
        val forwardedToActiveProcess = inputDispatcher?.invoke(text, source) == true
        if (forwardedToActiveProcess) {
            val byteCount = text.toByteArray(Charsets.UTF_8).size
            traceInput(
                "pty_input_accepted route=active_python_process source=$source chars=${text.length} bytes=$byteCount"
            )
            return true
        }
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

    /**
     * The terminal owns vertical scroll gestures. Compose workspace containers may
     * otherwise intercept a drag and send ACTION_CANCEL to the embedded AndroidView,
     * which suppresses the terminal's fling and discards sub-line drag remainder.
     */
    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        val action = event.actionMasked
        if (action == MotionEvent.ACTION_DOWN) {
            // Disallow interception from the AndroidView parent chain for this gesture.
            // This keeps terminal scrolling/selection gestures inside Termux TerminalView.
            parent?.requestDisallowInterceptTouchEvent(true)
        }

        val handled = super.dispatchTouchEvent(event)

        if (action == MotionEvent.ACTION_CANCEL) {
            traceInput("touch_stream_cancelled owner=terminal reason=parent_or_system_cancel")
            parent?.requestDisallowInterceptTouchEvent(false)
        } else if (action == MotionEvent.ACTION_UP) {
            parent?.requestDisallowInterceptTouchEvent(false)
        }
        return handled
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        return terminalView.dispatchKeyEvent(event) || super.dispatchKeyEvent(event)
    }

    companion object {
        private const val TAG = "DroidPyTerminalInput"
    }
}
