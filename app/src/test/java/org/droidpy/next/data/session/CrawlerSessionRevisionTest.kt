package org.droidpy.next.data.session

import org.junit.Assert.assertEquals
import org.junit.Test

class CrawlerSessionRevisionTest {
    @Test
    fun clearAllRevisionExceedsEveryPreviouslyObservableHostRevision() {
        val beforeGlobal = 0L
        val hostRevisions = listOf(1L, 0L, 7L, 3L)

        val afterClear = nextCrawlerSessionGlobalRevision(beforeGlobal, hostRevisions)

        assertEquals(8L, afterClear)
        hostRevisions.forEach { oldHostRevision ->
            assert(afterClear > beforeGlobal + oldHostRevision)
        }
    }

    @Test
    fun clearAllRevisionAccountsForExistingGlobalRevision() {
        val beforeGlobal = 12L
        val hostRevisions = listOf(1L, 4L, 2L)

        val afterClear = nextCrawlerSessionGlobalRevision(beforeGlobal, hostRevisions)

        assertEquals(17L, afterClear)
        hostRevisions.forEach { oldHostRevision ->
            assert(afterClear > beforeGlobal + oldHostRevision)
        }
    }

    @Test
    fun clearAllWithoutSavedHostsStillAdvancesGlobalRevision() {
        assertEquals(1L, nextCrawlerSessionGlobalRevision(0L, emptyList()))
        assertEquals(10L, nextCrawlerSessionGlobalRevision(9L, emptyList()))
    }
}
