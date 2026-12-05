package org.droidpy.next.ui

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import org.droidpy.next.R

/**
 * Shared typography for every native DroidPy screen.
 *
 * UI text deliberately follows Android's native sans-serif family. Code, terminal
 * output, diagnostics and timers use the bundled JetBrains Mono family so those
 * surfaces do not silently fall back to different generic monospace aliases.
 */
object DroidPyTypography {
    val ui: Typography = Typography(defaultFontFamily = FontFamily.SansSerif)
    val code: FontFamily = FontFamily(Font(R.font.droidpy_jetbrains_mono_regular))
}
