package org.droidpy.next.ui

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily

/**
 * Explicit, bundled typography. UI copy uses Noto Sans TC; code surfaces use
 * Noto Sans Mono CJK TC so Traditional Chinese glyphs are monospaced and do
 * not depend on a device manufacturer's fallback font.
 *
 * Font files are downloaded by the app preBuild task from notofonts/noto-cjk.
 */
object DroidPyTypography {
    val uiFamily: FontFamily = FontFamily(Font(org.droidpy.next.R.font.droidpy_noto_sans_tc_regular))
    val code: FontFamily = FontFamily(Font(org.droidpy.next.R.font.droidpy_noto_sans_mono_cjk_tc_regular))

    private fun androidx.compose.ui.text.TextStyle.withDroidPyFont() =
        copy(fontFamily = uiFamily)

    val ui: Typography = Typography().let { base ->
        base.copy(
            displayLarge = base.displayLarge.withDroidPyFont(),
            displayMedium = base.displayMedium.withDroidPyFont(),
            displaySmall = base.displaySmall.withDroidPyFont(),
            headlineLarge = base.headlineLarge.withDroidPyFont(),
            headlineMedium = base.headlineMedium.withDroidPyFont(),
            headlineSmall = base.headlineSmall.withDroidPyFont(),
            titleLarge = base.titleLarge.withDroidPyFont(),
            titleMedium = base.titleMedium.withDroidPyFont(),
            titleSmall = base.titleSmall.withDroidPyFont(),
            bodyLarge = base.bodyLarge.withDroidPyFont(),
            bodyMedium = base.bodyMedium.withDroidPyFont(),
            bodySmall = base.bodySmall.withDroidPyFont(),
            labelLarge = base.labelLarge.withDroidPyFont(),
            labelMedium = base.labelMedium.withDroidPyFont(),
            labelSmall = base.labelSmall.withDroidPyFont(),
        )
    }
}
