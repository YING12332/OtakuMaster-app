package com.example.otakumaster.ui.screens.home.layout

import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Test

/** D5-E/F：纯布局决策；实际 Compose 测量和手势仍需设备验证。 */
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

    @Test fun ordinaryPortraitAlsoScrollsSharedHeader() {
        val info = calculateHomeLayout(390.dp, 800.dp, config = homeSharedHeaderConfig())
        assertTrue(shouldScrollSharedHeader(info))
    }
    @Test fun shortWindowAlwaysScrollsSharedHeader() {
        val info = calculateHomeLayout(760.dp, 440.dp, config = homeSharedHeaderConfig())
        assertTrue(shouldScrollSharedHeader(info))
    }
    @Test fun measuredHeaderAboveFractionScrolls() {
        val info = calculateHomeLayout(390.dp, 800.dp, config = homeSharedHeaderConfig(), measuredHeaderHeight = 400.dp)
        assertTrue(shouldScrollSharedHeader(info))
    }
    @Test fun measuredHeaderWithinBudgetStillScrolls() {
        val info = calculateHomeLayout(390.dp, 800.dp, config = homeSharedHeaderConfig(), measuredHeaderHeight = 300.dp)
        assertTrue(shouldScrollSharedHeader(info))
    }
    @Test fun largeFontShortWindowScrolls() {
        val info = calculateHomeLayout(390.dp, 600.dp, fontScale = 2f, config = homeSharedHeaderConfig())
        assertTrue(shouldScrollSharedHeader(info))
    }
}
