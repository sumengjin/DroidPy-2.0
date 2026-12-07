package org.droidpy.next.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class WorkspaceSurfaceColorTest {
    @Test
    fun automaticTextColorMeetsNormalTextContrastOnLightAndDarkSurfaces() {
        val lightSurface = Color(0xFFFFF7FA)
        val darkSurface = Color(0xFF17131A)
        val lightText = droidPyReadableTextColor(lightSurface, Color(0xFFD18BA6))
        val darkText = droidPyReadableTextColor(darkSurface, Color(0xFF795C68))

        assertEquals(true, droidPyContrastRatio(lightText, lightSurface) >= 4.5f)
        assertEquals(true, droidPyContrastRatio(darkText, darkSurface) >= 4.5f)
    }

    @Test
    fun readableTextPreservesPreferredAccentWhenItAlreadyPasses() {
        val surface = Color(0xFF101321)
        val preferred = Color(0xFFE9ECFA)
        assertEquals(preferred, droidPyReadableTextColor(surface, preferred))
    }

    @Test
    fun defaultTransparencyUsesTheExpectedSurfaceAlpha() {
        val color = workspaceSurfaceColor(Color(0xFF20242C), 35, true)
        assertEquals(0.65f, color.alpha, 0.001f)
    }

    @Test
    fun eighteenPercentWorkspaceTransparencyMeansEightyTwoPercentPaperOpacity() {
        val color = workspaceSurfaceColor(Color(0xFF20242C), 18, true)
        assertEquals(0.82f, color.alpha, 0.001f)
    }

    @Test
    fun disabledThreeDimensionalBackgroundKeepsSurfaceOpaque() {
        val color = workspaceSurfaceColor(Color(0xFF20242C), 80, false)
        assertEquals(1f, color.alpha, 0.001f)
    }

    @Test
    fun transparencyIsClampedToItsSupportedRange() {
        assertEquals(1f, workspaceSurfaceColor(Color.Black, -10, true).alpha, 0.001f)
        assertEquals(0f, workspaceSurfaceColor(Color.Black, 120, true).alpha, 0.001f)
    }
}
