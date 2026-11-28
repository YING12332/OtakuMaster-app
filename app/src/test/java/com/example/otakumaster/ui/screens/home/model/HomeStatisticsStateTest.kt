package com.example.otakumaster.ui.screens.home.model

import com.example.otakumaster.data.query.LibraryStatistics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/** 仅验证统计投影及 UI 状态契约；不替代 Room 集成测试。 */
class HomeStatisticsStateTest {
    @Test
    fun zeroCountsAreValidReadyState() {
        val ready = HomeStatisticsState.Ready(LibraryStatistics(0, 0, 0))
        assertEquals(0L, ready.statistics.animeCount)
        assertNotEquals(HomeStatisticsState.Loading, ready)
        assertNotEquals(HomeStatisticsState.Error, ready)
    }

    @Test
    fun emptySeriesAreCountedIndependently() {
        assertEquals(12L, LibraryStatistics(0, 0, 12).seriesCount)
    }

    @Test
    fun allAnimeMayBeWatching() {
        assertEquals(4L, LibraryStatistics(4, 4, 0).watchingCount)
    }

    @Test
    fun countsPreserveLongRange() {
        val count = Int.MAX_VALUE.toLong() + 1L
        assertEquals(count, LibraryStatistics(count, count, count).animeCount)
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeAnimeCountRejected() {
        LibraryStatistics(-1, 0, 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeWatchingCountRejected() {
        LibraryStatistics(1, -1, 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun watchingCannotExceedAnimeCount() {
        LibraryStatistics(1, 2, 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeSeriesCountRejected() {
        LibraryStatistics(1, 0, -1)
    }

    @Test
    fun plannedAndWatchingAreIndependentSubsets() {
        val stats = LibraryStatistics(7, 4, 10, planCount = 2)
        assertEquals(2L, stats.planCount)
        assertEquals(4L, stats.watchingCount)
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativePlanCountRejected() {
        LibraryStatistics(5, 1, 0, planCount = -1)
    }

    @Test(expected = IllegalArgumentException::class)
    fun overlappingPlanAndWatchingCountsRejected() {
        LibraryStatistics(Long.MAX_VALUE, Long.MAX_VALUE, 0, planCount = 1)
    }

    @Test
    fun observationFailureRetainsRealSnapshot() {
        val stats = LibraryStatistics(7, 3, 2, planCount = 4)
        val failed = HomeStatisticsState.Ready(stats, refreshFailed = true)
        assertEquals(stats, failed.statistics)
        assertEquals(true, failed.refreshFailed)
    }
}
