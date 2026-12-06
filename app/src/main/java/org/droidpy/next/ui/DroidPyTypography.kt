package org.droidpy.next.ui

import android.content.Context
import android.graphics.Typeface
import android.widget.TextView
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

    // Resolve the same themed default Typeface Android gives a native TextView.
    // This honors the device's selected system font and any platform theme overlay,
    // rather than assuming that the generic "sans-serif" alias is the active face.
    fun resolveTerminalTypeface(context: Context): Typeface =
        TextView(context).typeface ?: Typeface.DEFAULT

    val terminalFamily: FontFamily = FontFamily.SansSerif

    // Source code remains fixed-width for editing and code-oriented surfaces.
    val codeTypeface: Typeface = Typeface.MONOSPACE
    val codeFamily: FontFamily = FontFamily.Monospace
}
