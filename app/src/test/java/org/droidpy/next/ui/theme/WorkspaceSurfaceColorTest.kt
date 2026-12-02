package org.droidpy.next.ui.theme

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class WorkspaceSurfaceColorTest {
    @Test
    fun defaultTransparencyUsesTheExpectedSurfaceAlpha() {
        val color = workspaceSurfaceColor(Color(0xFF20242C), 35, true)
        assertEquals(0.65f, color.alpha, 0.001f)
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
