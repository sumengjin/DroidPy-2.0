package org.droidpy.next.ui

import android.content.Context
import android.graphics.Typeface
import android.graphics.fonts.Font as AndroidFont
import android.graphics.fonts.FontFamily as AndroidFontFamily
import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily

/**
 * GenSenRounded TW gives Traditional Chinese a visibly different, softer
 * drawing style than Android's stock Noto CJK fallback.
 *
 * The bundled file is a CP950 subset and intentionally excludes ASCII.
 * Code surfaces build a native fallback chain: custom Traditional Chinese
 * glyphs first, Android's real monospace family for Latin/code characters.
 */
object DroidPyTypography {
    val uiFamily: FontFamily =
        FontFamily(Font(org.droidpy.next.R.font.droidpy_gensen_rounded_tw_cjk))

    fun codeTypeface(context: Context): Typeface {
        val font = AndroidFont.Builder(
            context.resources,
            org.droidpy.next.R.font.droidpy_gensen_rounded_tw_cjk
        ).build()
        val cjkFamily = AndroidFontFamily.Builder(font).build()
        return Typeface.CustomFallbackBuilder(cjkFamily)
            .setSystemFallback("monospace")
            .build()
    }

    fun codeFamily(context: Context): FontFamily = FontFamily(codeTypeface(context))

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
