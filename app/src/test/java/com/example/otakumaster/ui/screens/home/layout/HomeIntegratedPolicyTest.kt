package com.example.otakumaster.ui.screens.home.layout

import com.example.otakumaster.ui.screens.home.model.HomeView
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Test

/** D5-E/F：纯布局与拖动决策；实际 Compose 测量和手势仍需设备验证。 */
class HomeIntegratedPolicyTest {
    @Test fun exactWidthFits() = assertTrue(useThreeStatisticsColumns(316, 100, 8))
    @Test fun onePixelShortStacks() = assertFalse(useThreeStatisticsColumns(315, 100, 8))
    @Test fun zeroWidthStacks() = assertFalse(useThreeStatisticsColumns(0, 100, 8))
    @Test fun largeTextStacks() = assertFalse(useThreeStatisticsColumns(390, 180, 8))
    @Test fun wideWindowFits() = assertTrue(useThreeStatisticsColumns(900, 180, 8))
    @Test fun noIntegerOverflow() = assertFalse(useThreeStatisticsColumns(Int.MAX_VALUE, Int.MAX_VALUE, Int.MAX_VALUE))
    @Test(expected = IllegalArgumentException::class) fun negativeWidthRejected() { useThreeStatisticsColumns(-1, 100, 8) }
    @Test(expected = IllegalArgumentException::class) fun negativeCardRejected() { useThreeStatisticsColumns(100, -1, 8) }
    @Test(expected = IllegalArgumentException::class) fun negativeGapRejected() { useThreeStatisticsColumns(100, 20, -1) }
    @Test fun slowLeftDrag() = assertEquals(HomeView.Library, resolveHomeViewAfterDrag(.49f, 0f))
    @Test fun slowRightDrag() = assertEquals(HomeView.Memories, resolveHomeViewAfterDrag(.51f, 0f))
    @Test fun midpoint() = assertEquals(HomeView.Memories, resolveHomeViewAfterDrag(.5f, 0f))
    @Test fun positiveFling() = assertEquals(HomeView.Memories, resolveHomeViewAfterDrag(.1f, 2f))
    @Test fun negativeFling() = assertEquals(HomeView.Library, resolveHomeViewAfterDrag(.9f, -2f))
    @Test fun invalidPosition() = assertEquals(HomeView.Library, resolveHomeViewAfterDrag(Float.NaN, 0f))
    @Test fun invalidVelocityUsesPosition() = assertEquals(HomeView.Memories, resolveHomeViewAfterDrag(.8f, Float.NaN))
    @Test fun clampsBelowZero() = assertEquals(HomeView.Library, resolveHomeViewAfterDrag(-1f, 0f))
    @Test fun clampsAboveOne() = assertEquals(HomeView.Memories, resolveHomeViewAfterDrag(2f, 0f))

    @Test fun ordinaryPortraitAlsoScrollsSharedHeader() {
        val info = calculateHomeLayout(390.dp, 800.dp, config = homeSharedHeaderConfig(false))
        assertTrue(shouldScrollSharedHeader(info))
    }
    @Test fun shortWindowAlwaysScrollsSharedHeader() {
        val info = calculateHomeLayout(760.dp, 440.dp, config = homeSharedHeaderConfig(false))
        assertTrue(shouldScrollSharedHeader(info))
    }
    @Test fun measuredHeaderAboveFractionScrolls() {
        val info = calculateHomeLayout(390.dp, 800.dp, config = homeSharedHeaderConfig(false), measuredHeaderHeight = 400.dp)
        assertTrue(shouldScrollSharedHeader(info))
    }
    @Test fun measuredHeaderWithinBudgetStillScrolls() {
        val info = calculateHomeLayout(390.dp, 800.dp, config = homeSharedHeaderConfig(true), measuredHeaderHeight = 300.dp)
        assertTrue(shouldScrollSharedHeader(info))
    }
    @Test fun largeFontShortWindowScrolls() {
        val info = calculateHomeLayout(390.dp, 600.dp, fontScale = 2f, config = homeSharedHeaderConfig(false))
        assertTrue(shouldScrollSharedHeader(info))
    }
    @Test fun enablingMemoriesDoesNotIncreaseEstimate() {
        val withSwitch = homeSharedHeaderConfig(true)
        val withoutSwitch = homeSharedHeaderConfig(false)
        assertEquals(withSwitch.standardHeaderEstimatedHeight, withoutSwitch.standardHeaderEstimatedHeight)
        assertEquals(withSwitch.expandedHeaderEstimatedHeight, withoutSwitch.expandedHeaderEstimatedHeight)
    }

    @Test fun switchingUsesOriginalTotalHeight() {
        val without = resolveHomeTopRegionBudget(180, 96, 56, 4, false)
        val with = resolveHomeTopRegionBudget(180, 96, 56, 4, true)
        assertEquals(180, without.totalHeight)
        assertEquals(without.totalHeight, with.totalHeight)
        assertEquals(180, without.cardHeight)
        assertEquals(120, with.cardHeight)
    }

    @Test fun exceptionalLargeFontExpandsBothBudgetsEqually() {
        val without = resolveHomeTopRegionBudget(50, 96, 56, 4, false)
        val with = resolveHomeTopRegionBudget(50, 96, 56, 4, true)
        assertEquals(156, with.totalHeight)
        assertEquals(without.totalHeight, with.totalHeight)
        assertEquals(96, with.cardHeight)
    }

    @Test fun zeroBudgetIsSafe() {
        assertEquals(HomeTopRegionBudget(0, 0), resolveHomeTopRegionBudget(0, 0, 0, 0, true))
    }

    @Test(expected = IllegalArgumentException::class) fun negativeHeaderBudgetRejected() {
        resolveHomeTopRegionBudget(-1, 20, 10, 0, false)
    }

    @Test(expected = IllegalArgumentException::class) fun overflowingHeaderBudgetRejected() {
        resolveHomeTopRegionBudget(0, Int.MAX_VALUE, 1, 0, true)
    }
}
