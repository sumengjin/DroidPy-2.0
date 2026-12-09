package org.droidpy.next.ui.settings

/**
 * Computes the incremental part of a bounded terminal-output transcript.
 *
 * The workspace keeps only its latest 120,000 characters. When that window
 * advances, the new value no longer starts with the previous value; that is
 * normal streaming, not a request to erase Termux's scrollback.
 */
internal data class TerminalOutputDelta(
    val appendText: String,
    val clearTerminal: Boolean,
    val rolledWindow: Boolean,
    val overlapChars: Int
)

internal object TerminalOutputWindowPolicy {
    fun diff(previous: String, current: String): TerminalOutputDelta {
        if (current == previous) return TerminalOutputDelta("", false, false, previous.length)
        if (current.startsWith(previous)) {
            return TerminalOutputDelta(current.substring(previous.length), false, false, previous.length)
        }
        if (current.isEmpty()) {
            return TerminalOutputDelta("", previous.isNotEmpty(), false, 0)
        }

        val overlap = longestSuffixPrefixOverlap(previous, current)
        return TerminalOutputDelta(
            appendText = current.substring(overlap),
            clearTerminal = false,
            rolledWindow = true,
            overlapChars = overlap
        )
    }

    /** KMP matching keeps the rolling-window comparison linear in transcript size. */
    private fun longestSuffixPrefixOverlap(previous: String, current: String): Int {
        if (previous.isEmpty() || current.isEmpty()) return 0
        val prefix = IntArray(current.length)
        var matched = 0
        for (i in 1 until current.length) {
            while (matched > 0 && current[i] != current[matched]) matched = prefix[matched - 1]
            if (current[i] == current[matched]) matched++
            prefix[i] = matched
        }

        matched = 0
        val start = maxOf(0, previous.length - current.length)
        for (i in start until previous.length) {
            val character = previous[i]
            while (matched > 0 && (matched == current.length || character != current[matched])) {
                matched = prefix[matched - 1]
            }
            if (character == current[matched]) matched++
            if (matched == current.length && i < previous.length - 1) {
                matched = prefix[matched - 1]
            }
        }
        return matched
    }
}
