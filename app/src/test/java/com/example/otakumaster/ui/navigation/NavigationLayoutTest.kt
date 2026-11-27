package com.example.otakumaster.ui.navigation

import androidx.compose.ui.unit.dp
import com.example.otakumaster.ui.navigation.adaptive.OtakuNavigationLayout
import com.example.otakumaster.ui.navigation.adaptive.OtakuNavigationLayoutConfig
import com.example.otakumaster.ui.navigation.adaptive.OtakuNavigationLayoutMode
import com.example.otakumaster.ui.navigation.adaptive.calculateNavigationLayout
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * OtakuMaster 自适应导航布局专项测试。
 *
 * 验证不同窗口宽度、高度、字体缩放及
 * 手动导航模式下的导航形式选择。
 */
class NavigationLayoutTest {

    @Test
    fun compactPhoneUsesBottomNavigation() {

        assertEquals(
            OtakuNavigationLayout.Bottom,
            calculateNavigationLayout(
                availableWidth = 280.dp,
                availableHeight = 700.dp
            )
        )
    }

    @Test
    fun normalPhoneUsesBottomNavigation() {

        assertEquals(
            OtakuNavigationLayout.Bottom,
            calculateNavigationLayout(
                availableWidth = 393.dp,
                availableHeight = 852.dp
            )
        )
    }

    @Test
    fun widthBelowMediumBreakpointUsesBottom() {

        assertEquals(
            OtakuNavigationLayout.Bottom,
            calculateNavigationLayout(
                availableWidth = 599.dp,
                availableHeight = 393.dp
            )
        )
    }

    @Test
    fun mediumLandscapeUsesRail() {

        assertEquals(
            OtakuNavigationLayout.Rail,
            calculateNavigationLayout(
                availableWidth = 600.dp,
                availableHeight = 393.dp
            )
        )
    }

    @Test
    fun mediumTallWindowUsesBottom() {

        assertEquals(
            OtakuNavigationLayout.Bottom,
            calculateNavigationLayout(
                availableWidth = 600.dp,
                availableHeight = 900.dp
            )
        )
    }

    @Test
    fun widthBelowExpandedBreakpointUsesBottomWhenTall() {

        assertEquals(
            OtakuNavigationLayout.Bottom,
            calculateNavigationLayout(
                availableWidth = 839.dp,
                availableHeight = 800.dp
            )
        )
    }

    @Test
    fun expandedWidthUsesRail() {

        assertEquals(
            OtakuNavigationLayout.Rail,
            calculateNavigationLayout(
                availableWidth = 840.dp,
                availableHeight = 800.dp
            )
        )
    }

    @Test
    fun phoneLandscapeUsesRail() {

        assertEquals(
            OtakuNavigationLayout.Rail,
            calculateNavigationLayout(
                availableWidth = 852.dp,
                availableHeight = 393.dp
            )
        )
    }

    @Test
    fun tabletPortraitUsesRail() {

        assertEquals(
            OtakuNavigationLayout.Rail,
            calculateNavigationLayout(
                availableWidth = 900.dp,
                availableHeight = 1200.dp
            )
        )
    }

    @Test
    fun tabletLandscapeUsesRail() {

        assertEquals(
            OtakuNavigationLayout.Rail,
            calculateNavigationLayout(
                availableWidth = 1280.dp,
                availableHeight = 800.dp
            )
        )
    }

    @Test
    fun insufficientHeightFallsBackToBottom() {

        assertEquals(
            OtakuNavigationLayout.Bottom,
            calculateNavigationLayout(
                availableWidth = 1280.dp,
                availableHeight = 279.dp
            )
        )
    }

    @Test
    fun minimumRailHeightIsInclusive() {

        assertEquals(
            OtakuNavigationLayout.Rail,
            calculateNavigationLayout(
                availableWidth = 840.dp,
                availableHeight = 280.dp
            )
        )
    }

    @Test
    fun compactHeightBreakpointIsExclusive() {

        assertEquals(
            OtakuNavigationLayout.Rail,
            calculateNavigationLayout(
                availableWidth = 600.dp,
                availableHeight = 479.dp
            )
        )

        assertEquals(
            OtakuNavigationLayout.Bottom,
            calculateNavigationLayout(
                availableWidth = 600.dp,
                availableHeight = 480.dp
            )
        )
    }

    @Test
    fun forcedBottomModeIsRespected() {

        assertEquals(
            OtakuNavigationLayout.Bottom,
            calculateNavigationLayout(
                availableWidth = 1280.dp,
                availableHeight = 800.dp,
                mode = OtakuNavigationLayoutMode.Bottom
            )
        )
    }

    @Test
    fun forcedRailModeIsRespectedWhenSpaceAllows() {

        assertEquals(
            OtakuNavigationLayout.Rail,
            calculateNavigationLayout(
                availableWidth = 600.dp,
                availableHeight = 900.dp,
                mode = OtakuNavigationLayoutMode.Rail
            )
        )
    }

    @Test
    fun forcedRailFallsBackWhenWidthIsInsufficient() {

        assertEquals(
            OtakuNavigationLayout.Bottom,
            calculateNavigationLayout(
                availableWidth = 393.dp,
                availableHeight = 900.dp,
                mode = OtakuNavigationLayoutMode.Rail
            )
        )
    }

    @Test
    fun forcedRailFallsBackWhenHeightIsInsufficient() {

        assertEquals(
            OtakuNavigationLayout.Bottom,
            calculateNavigationLayout(
                availableWidth = 1280.dp,
                availableHeight = 200.dp,
                mode = OtakuNavigationLayoutMode.Rail
            )
        )
    }

    @Test
    fun hiddenNavigationOverridesAllModes() {

        OtakuNavigationLayoutMode.values().forEach { mode ->

            assertEquals(
                OtakuNavigationLayout.Hidden,
                calculateNavigationLayout(
                    availableWidth = 1280.dp,
                    availableHeight = 800.dp,
                    showPrimaryNavigation = false,
                    mode = mode
                )
            )
        }
    }

    @Test
    fun largeFontIncreasesRequiredRailHeight() {

        assertEquals(
            OtakuNavigationLayout.Bottom,
            calculateNavigationLayout(
                availableWidth = 840.dp,
                availableHeight = 349.dp,
                fontScale = 1.5f
            )
        )

        assertEquals(
            OtakuNavigationLayout.Rail,
            calculateNavigationLayout(
                availableWidth = 840.dp,
                availableHeight = 350.dp,
                fontScale = 1.5f
            )
        )
    }

    @Test
    fun extraLargeFontIncreasesRequiredRailHeight() {

        assertEquals(
            OtakuNavigationLayout.Bottom,
            calculateNavigationLayout(
                availableWidth = 840.dp,
                availableHeight = 419.dp,
                fontScale = 2f
            )
        )

        assertEquals(
            OtakuNavigationLayout.Rail,
            calculateNavigationLayout(
                availableWidth = 840.dp,
                availableHeight = 420.dp,
                fontScale = 2f
            )
        )
    }

    @Test
    fun smallFontDoesNotReduceMinimumRailHeight() {

        assertEquals(
            OtakuNavigationLayout.Bottom,
            calculateNavigationLayout(
                availableWidth = 840.dp,
                availableHeight = 279.dp,
                fontScale = 0.8f
            )
        )
    }

    @Test
    fun customRailHeightIsRespected() {

        val config =
            OtakuNavigationLayoutConfig(
                minRailHeight = 400.dp
            )

        assertEquals(
            OtakuNavigationLayout.Bottom,
            calculateNavigationLayout(
                availableWidth = 1000.dp,
                availableHeight = 399.dp,
                config = config
            )
        )
    }

    @Test
    fun zeroAvailableSpaceIsSafe() {

        assertEquals(
            OtakuNavigationLayout.Bottom,
            calculateNavigationLayout(
                availableWidth = 0.dp,
                availableHeight = 0.dp
            )
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeWidthIsRejected() {

        calculateNavigationLayout(
            availableWidth = (-1).dp,
            availableHeight = 800.dp
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeHeightIsRejected() {

        calculateNavigationLayout(
            availableWidth = 840.dp,
            availableHeight = (-1).dp
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidFontScaleIsRejected() {

        calculateNavigationLayout(
            availableWidth = 840.dp,
            availableHeight = 800.dp,
            fontScale = 0f
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidBreakpointsAreRejected() {

        OtakuNavigationLayoutConfig(
            mediumWidth = 840.dp,
            expandedWidth = 600.dp
        )
    }
}