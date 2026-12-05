package org.droidpy.next.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import org.droidpy.next.ui.DroidPyTypography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class DroidPyDimensions(
    val compact: androidx.compose.ui.unit.Dp = 4.dp,
    val small: androidx.compose.ui.unit.Dp = 8.dp,
    val medium: androidx.compose.ui.unit.Dp = 12.dp,
    val standard: androidx.compose.ui.unit.Dp = 16.dp,
    val roomy: androidx.compose.ui.unit.Dp = 20.dp,
    val large: androidx.compose.ui.unit.Dp = 24.dp,
    val extraLarge: androidx.compose.ui.unit.Dp = 32.dp,
    val touchTarget: androidx.compose.ui.unit.Dp = 48.dp,
    val comfortableTouchTarget: androidx.compose.ui.unit.Dp = 52.dp,
)

@Immutable
data class DroidPyMotion(
    val shortMillis: Int = 120,
    val standardMillis: Int = 220,
    val longMillis: Int = 320,
)

val DroidPySpace = DroidPyDimensions()
val DroidPyMotionTokens = DroidPyMotion()

/** Shared alpha mapping for native workspace paper surfaces. */
fun workspaceSurfaceColor(
    surface: Color,
    workspaceTransparency: Int,
    enable3dBg: Boolean,
): Color = surface.copy(
    alpha = if (enable3dBg) 1f - workspaceTransparency.coerceIn(0, 100) / 100f else 1f
)



// WCAG 2.1 contrast helpers shared by every native surface and text role.
// Callers drawing over translucent/3D surfaces should pass the *composited*
// visible background, not the uncomposited glass tint.
private fun linearChannel(value: Float): Float =
    if (value <= 0.04045f) value / 12.92f else Math.pow(((value + 0.055f) / 1.055f).toDouble(), 2.4).toFloat()

private fun relativeLuminance(color: Color): Float =
    0.2126f * linearChannel(color.red) +
        0.7152f * linearChannel(color.green) +
        0.0722f * linearChannel(color.blue)

fun droidPyContrastRatio(foreground: Color, background: Color): Float {
    val a = relativeLuminance(foreground)
    val b = relativeLuminance(background)
    val lighter = maxOf(a, b)
    val darker = minOf(a, b)
    return (lighter + 0.05f) / (darker + 0.05f)
}

/** Returns an opaque foreground meeting the requested contrast where possible. */
fun droidPyReadableTextColor(
    background: Color,
    preferred: Color,
    minimumContrast: Float = 4.5f,
): Color {
    val bg = background.copy(alpha = 1f)
    val candidate = preferred.copy(alpha = 1f)
    if (droidPyContrastRatio(candidate, bg) >= minimumContrast) return candidate

    val black = Color.Black
    val white = Color.White
    val target = if (droidPyContrastRatio(black, bg) >= droidPyContrastRatio(white, bg)) black else white
    var low = 0f
    var high = 1f
    repeat(18) {
        val amount = (low + high) * 0.5f
        val mixed = Color(
            red = candidate.red + (target.red - candidate.red) * amount,
            green = candidate.green + (target.green - candidate.green) * amount,
            blue = candidate.blue + (target.blue - candidate.blue) * amount,
            alpha = 1f,
        )
        if (droidPyContrastRatio(mixed, bg) >= minimumContrast) high = amount else low = amount
    }
    return Color(
        red = candidate.red + (target.red - candidate.red) * high,
        green = candidate.green + (target.green - candidate.green) * high,
        blue = candidate.blue + (target.blue - candidate.blue) * high,
        alpha = 1f,
    )
}

private fun bestOnColor(background: Color): Color =
    if (droidPyContrastRatio(Color.Black, background) >= droidPyContrastRatio(Color.White, background)) {
        Color.Black
    } else {
        Color.White
    }
private val DroidPyShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private data class ThemePalette(
    val primary: Color,
    val secondary: Color,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val outline: Color,
    val dark: Boolean = false,
)

private val palettes = mapOf(
    "rose" to ThemePalette(Color(0xFFB94F78), Color(0xFFE6A0B7), Color(0xFFFFF7FA), Color(0xFFFFFBFC), Color(0xFFF6E5EC), Color(0xFF35212A), Color(0xFF795C68), Color(0xFFD7B9C5)),
    "peony" to ThemePalette(Color(0xFF9C426D), Color(0xFFD98BAE), Color(0xFFFFF6FA), Color(0xFFFFFBFD), Color(0xFFF3E2EA), Color(0xFF321D29), Color(0xFF765667), Color(0xFFD5B6C5)),
    "champagne" to ThemePalette(Color(0xFF8A6635), Color(0xFFC6A36B), Color(0xFFFAF7F0), Color(0xFFFFFCF6), Color(0xFFF0E9DB), Color(0xFF30291E), Color(0xFF706553), Color(0xFFD0C4AD)),
    "lavender" to ThemePalette(Color(0xFF7656A5), Color(0xFFB39AD8), Color(0xFFFAF7FF), Color(0xFFFFFBFF), Color(0xFFECE5F5), Color(0xFF292235), Color(0xFF665B76), Color(0xFFC9BDD9)),
    "matcha" to ThemePalette(Color(0xFF557A45), Color(0xFF9BB783), Color(0xFFF7FAF3), Color(0xFFFCFFF8), Color(0xFFE7EEDF), Color(0xFF263022), Color(0xFF5E6C57), Color(0xFFC1CCB8)),
    "milktea" to ThemePalette(Color(0xFF8B6047), Color(0xFFC69A79), Color(0xFFFAF6F2), Color(0xFFFFFBF7), Color(0xFFF0E5DC), Color(0xFF33251E), Color(0xFF746055), Color(0xFFD1BFB2)),
    "sky" to ThemePalette(Color(0xFF287A9B), Color(0xFF80BBD0), Color(0xFFF3FAFD), Color(0xFFFAFDFF), Color(0xFFE0EFF5), Color(0xFF1C2C34), Color(0xFF526B76), Color(0xFFB6CDD7)),
    "berry" to ThemePalette(Color(0xFFD18BB5), Color(0xFF9C78C5), Color(0xFF19121F), Color(0xFF241A2B), Color(0xFF38283F), Color(0xFFF6EAF5), Color(0xFFD0B9D2), Color(0xFF65516C), true),
    "rosegold" to ThemePalette(Color(0xFFC18A83), Color(0xFFB78C70), Color(0xFF171416), Color(0xFF211B1D), Color(0xFF34282B), Color(0xFFF5E9E9), Color(0xFFD0B9BA), Color(0xFF665254), true),
    "moonrose" to ThemePalette(Color(0xFFD18BA6), Color(0xFF9C7898), Color(0xFF17131A), Color(0xFF211B25), Color(0xFF352A3A), Color(0xFFF5EAF1), Color(0xFFD0BAC8), Color(0xFF665363), true),
    "aurorapink" to ThemePalette(Color(0xFFD875A8), Color(0xFF9A83C9), Color(0xFF1B1420), Color(0xFF251C2C), Color(0xFF3B2B43), Color(0xFFF8EAF4), Color(0xFFD5BED0), Color(0xFF6B5369), true),
    "starry" to ThemePalette(Color(0xFF9B8BE8), Color(0xFF6CA9D9), Color(0xFF101321), Color(0xFF191E30), Color(0xFF292F46), Color(0xFFE9ECFA), Color(0xFFB9C0DC), Color(0xFF515A78), true),
    "dark" to ThemePalette(Color(0xFF10B981), Color(0xFFF59E0B), Color(0xFF0B0F17), Color(0xFF121826), Color(0xFF1A2232), Color(0xFFE9EEF6), Color(0xFFB6C0CF), Color(0xFF3B465A), true),
    "light" to ThemePalette(Color(0xFF087F5B), Color(0xFF9A5B00), Color(0xFFF7F9FC), Color(0xFFFFFFFF), Color(0xFFE9EEF5), Color(0xFF17202D), Color(0xFF465366), Color(0xFF8793A5)),
)

private fun paletteFor(themeId: String, systemDark: Boolean): ThemePalette =
    palettes[themeId] ?: palettes[if (systemDark) "dark" else "light"]!!

/** Returns whether Android system-bar icons should use a light foreground. */
fun isDroidPyDarkPalette(themeId: String): Boolean =
    palettes[themeId]?.dark ?: (themeId == "dark")

@Composable
fun DroidPyTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    themeId: String? = null,
    content: @Composable () -> Unit,
) {
    val palette = if (themeId == null) {
        paletteFor(if (darkTheme) "dark" else "light", darkTheme)
    } else {
        paletteFor(themeId, darkTheme)
    }
    // Resolve all semantic text/accent tokens centrally. This keeps every
    // Compose component readable across the complete theme catalogue.
    val primary = droidPyReadableTextColor(palette.background, palette.primary)
    val secondary = droidPyReadableTextColor(palette.background, palette.secondary)
    val surfaceText = droidPyReadableTextColor(palette.surface, palette.onSurface)
    val variantText = droidPyReadableTextColor(palette.surface, palette.onSurfaceVariant)
    val colors = if (palette.dark) {
        darkColorScheme(
            primary = primary,
            onPrimary = bestOnColor(primary),
            secondary = secondary,
            onSecondary = bestOnColor(secondary),
            background = palette.background,
            onBackground = droidPyReadableTextColor(palette.background, palette.onSurface),
            surface = palette.surface,
            onSurface = surfaceText,
            surfaceVariant = palette.surfaceVariant,
            onSurfaceVariant = droidPyReadableTextColor(palette.surfaceVariant, variantText),
            outline = palette.outline,
            outlineVariant = palette.outline.copy(alpha = 0.65f),
            secondaryContainer = palette.surfaceVariant,
            onSecondaryContainer = droidPyReadableTextColor(palette.surfaceVariant, surfaceText),
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = bestOnColor(primary),
            secondary = secondary,
            onSecondary = bestOnColor(secondary),
            background = palette.background,
            onBackground = droidPyReadableTextColor(palette.background, palette.onSurface),
            surface = palette.surface,
            onSurface = surfaceText,
            surfaceVariant = palette.surfaceVariant,
            onSurfaceVariant = droidPyReadableTextColor(palette.surfaceVariant, variantText),
            outline = palette.outline,
            outlineVariant = palette.outline.copy(alpha = 0.75f),
            secondaryContainer = palette.surfaceVariant,
            onSecondaryContainer = droidPyReadableTextColor(palette.surfaceVariant, surfaceText),
        )
    }
    MaterialTheme(
        colorScheme = colors,
        typography = DroidPyTypography.ui,
        shapes = DroidPyShapes,
        content = content,
    )
}
