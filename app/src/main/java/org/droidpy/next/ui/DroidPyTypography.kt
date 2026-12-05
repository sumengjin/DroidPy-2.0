package org.droidpy.next.ui

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import org.droidpy.next.R

/**
 * Shared typography resources for native DroidPy screens.
 *
 * Material 3 Typography in the project's Compose BOM does not expose a
 * defaultFontFamily constructor parameter. Keep its supported platform-default
 * text styles here, and use the bundled JetBrains Mono family explicitly for
 * code-oriented surfaces.
 */
object DroidPyTypography {
    val ui: Typography = Typography()
    val code: FontFamily = FontFamily(Font(R.font.droidpy_jetbrains_mono_regular))
}
