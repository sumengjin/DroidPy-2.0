package org.droidpy.next.ui.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class NativeUpdaterRepositoryTest {
    @Test
    fun normalizesReleaseTags() {
        assertEquals("1.2.34", NativeUpdaterRepository.normalizeVersion("v1.2.34"))
        assertEquals("2.0.0", NativeUpdaterRepository.normalizeVersion("V2.0.0-rc.1"))
    }

    @Test
    fun comparesNumericVersionSegments() {
        assertEquals(1, NativeUpdaterRepository.compareVersions("1.2.10", "1.2.9"))
        assertEquals(-1, NativeUpdaterRepository.compareVersions("1.9.9", "1.10.0"))
        assertEquals(0, NativeUpdaterRepository.compareVersions("v1.2.0", "1.2"))
    }
}
