package org.droidpy.next.ui

import android.content.Context
import android.graphics.Typeface
import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.FontFamily

/**
 * Use Android's built-in typefaces only. This keeps the APK free of bundled
 * font assets and lets each device use its own system font implementation.
 */
object DroidPyTypography {
    val ui: Typography = Typography().let { base ->
        fun androidx.compose.ui.text.TextStyle.systemSans() =
            copy(fontFamily = FontFamily.SansSerif)

        base.copy(
            displayLarge = base.displayLarge.systemSans(),
            displayMedium = base.displayMedium.systemSans(),
            displaySmall = base.displaySmall.systemSans(),
            headlineLarge = base.headlineLarge.systemSans(),
            headlineMedium = base.headlineMedium.systemSans(),
            headlineSmall = base.headlineSmall.systemSans(),
            titleLarge = base.titleLarge.systemSans(),
            titleMedium = base.titleMedium.systemSans(),
            titleSmall = base.titleSmall.systemSans(),
            bodyLarge = base.bodyLarge.systemSans(),
            bodyMedium = base.bodyMedium.systemSans(),
            bodySmall = base.bodySmall.systemSans(),
            labelLarge = base.labelLarge.systemSans(),
            labelMedium = base.labelMedium.systemSans(),
            labelSmall = base.labelSmall.systemSans(),
        )
    }

    // A terminal is a fixed-cell grid, not a prose surface. Keep Latin glyphs
    // monospaced so narrow and wide letters cannot create visual gaps between cells.
    // Android supplies the device's CJK fallback for Chinese glyphs.
    /**
     * Load the bundled Traditional Chinese terminal face. Sarasa Term uses a
     * true two-cell CJK design alongside one-cell Latin glyphs, so Termux's
     * existing WcWidth grid no longer has to horizontally stretch fallback glyphs.
     * Keep the system monospace fallback for local/debug builds where CI assets
     * have not been provisioned.
     */
    fun resolveTerminalTypeface(context: Context): Typeface =
        runCatching {
            Typeface.createFromAsset(context.assets, "fonts/SarasaTermTC-Regular.ttf")
        }.getOrElse { Typeface.MONOSPACE }

    val terminalFamily: FontFamily = FontFamily.Monospace

    // Source code remains fixed-width for editing and code-oriented surfaces.
    val codeTypeface: Typeface = Typeface.MONOSPACE
    val codeFamily: FontFamily = FontFamily.Monospace
}
