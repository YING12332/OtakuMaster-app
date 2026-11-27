package com.example.otakumaster.ui.adaptive

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * OtakuMaster 自适应布局基础设施单元测试。
 *
 * 测试窗口分类、窗口信息、自适应间距、
 * 内容宽度、网格计算及分栏布局计算。
 *
 * 所有测试均针对纯计算逻辑，
 * 不依赖 Android Activity、数据库或 Compose UI 渲染。
 */
class OtakuAdaptiveLayoutTest {

    // ========================================================
    // 窗口宽度分类
    // ========================================================

    @Test
    fun widthBelow600_isCompact() {
        assertEquals(
            OtakuWindowWidthClass.Compact,
            calculateWindowWidthClass(599.dp)
        )
    }

    @Test
    fun widthAt600_isMedium() {
        assertEquals(
            OtakuWindowWidthClass.Medium,
            calculateWindowWidthClass(600.dp)
        )
    }

    @Test
    fun widthBelow840_isMedium() {
        assertEquals(
            OtakuWindowWidthClass.Medium,
            calculateWindowWidthClass(839.dp)
        )
    }

    @Test
    fun widthAt840_isExpanded() {
        assertEquals(
            OtakuWindowWidthClass.Expanded,
            calculateWindowWidthClass(840.dp)
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativeWindowWidth_isRejected() {
        calculateWindowWidthClass((-1).dp)
    }

    @Test(expected = IllegalArgumentException::class)
    fun infiniteWindowWidth_isRejected() {
        calculateWindowWidthClass(Dp.Infinity)
    }

    // ========================================================
    // 窗口高度分类
    // ========================================================

    @Test
    fun heightBelow480_isCompact() {
        assertEquals(
            OtakuWindowHeightClass.Compact,
            calculateWindowHeightClass(479.dp)
        )
    }

    @Test
    fun heightAt480_isMedium() {
        assertEquals(
            OtakuWindowHeightClass.Medium,
            calculateWindowHeightClass(480.dp)
        )
    }

    @Test
    fun heightBelow900_isMedium() {
        assertEquals(
            OtakuWindowHeightClass.Medium,
            calculateWindowHeightClass(899.dp)
        )
    }

    @Test
    fun heightAt900_isExpanded() {
        assertEquals(
            OtakuWindowHeightClass.Expanded,
            calculateWindowHeightClass(900.dp)
        )
    }

    // ========================================================
    // 窗口信息
    // ========================================================

    @Test
    fun portraitWindow_hasCorrectShape() {
        val window = OtakuWindowInfo(
            width = 393.dp,
            height = 852.dp
        )

        assertTrue(window.isPortrait)
        assertFalse(window.isLandscape)
        assertFalse(window.isSquare)
    }

    @Test
    fun landscapeWindow_hasCorrectShape() {
        val window = OtakuWindowInfo(
            width = 852.dp,
            height = 393.dp
        )

        assertTrue(window.isLandscape)
        assertFalse(window.isPortrait)
    }

    @Test
    fun largeFontThreshold_isInclusive() {
        val window = OtakuWindowInfo(
            width = 393.dp,
            height = 852.dp,
            fontScale = 1.5f
        )

        assertTrue(window.isLargeFont)
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidFontScale_isRejected() {
        OtakuWindowInfo(
            width = 393.dp,
            height = 852.dp,
            fontScale = 0f
        )
    }

    // ========================================================
    // 自适应间距
    // ========================================================

    @Test
    fun compactPhone_usesCompactHorizontalSpacing() {
        val spacing = calculateAdaptiveSpacing(
            OtakuWindowInfo(
                width = 393.dp,
                height = 852.dp
            )
        )

        assertEquals(16.dp, spacing.pageHorizontal)
        assertEquals(16.dp, spacing.pageVertical)
        assertEquals(12.dp, spacing.gridItemGap)
    }

    @Test
    fun landscapeWindow_usesReducedVerticalSpacing() {
        val spacing = calculateAdaptiveSpacing(
            OtakuWindowInfo(
                width = 800.dp,
                height = 400.dp
            )
        )

        assertEquals(24.dp, spacing.pageHorizontal)
        assertEquals(8.dp, spacing.pageVertical)
        assertEquals(16.dp, spacing.sectionGap)
    }

    @Test
    fun expandedWindow_usesExpandedHorizontalSpacing() {
        val spacing = calculateAdaptiveSpacing(
            OtakuWindowInfo(
                width = 1280.dp,
                height = 1000.dp
            )
        )

        assertEquals(32.dp, spacing.pageHorizontal)
        assertEquals(24.dp, spacing.pageVertical)
        assertEquals(24.dp, spacing.paneGap)
    }

    // ========================================================
    // 内容最大宽度
    // ========================================================

    @Test
    fun phoneContent_subtractsHorizontalPadding() {
        val width = calculateAdaptiveContentWidth(
            availableWidth = 360.dp,
            contentWidth = OtakuContentWidth.Standard,
            horizontalPadding = 16.dp
        )

        assertEquals(328.dp, width)
    }

    @Test
    fun readingContent_respectsMaximumWidth() {
        val width = calculateAdaptiveContentWidth(
            availableWidth = 1200.dp,
            contentWidth = OtakuContentWidth.Reading,
            horizontalPadding = 32.dp
        )

        assertEquals(680.dp, width)
    }

    @Test
    fun fullContent_hasNoAdditionalWidthLimit() {
        val width = calculateAdaptiveContentWidth(
            availableWidth = 1600.dp,
            contentWidth = OtakuContentWidth.Full,
            horizontalPadding = 32.dp
        )

        assertEquals(1536.dp, width)
    }

    @Test
    fun narrowContent_neverProducesNegativeWidth() {
        val width = calculateAdaptiveContentWidth(
            availableWidth = 20.dp,
            horizontalPadding = 16.dp
        )

        assertEquals(0.dp, width)
    }

    // ========================================================
    // 自适应网格
    // ========================================================

    @Test
    fun standardGrid_onPhone_hasTwoColumns() {
        val layout = calculateAdaptiveGridLayout(
            availableWidth = 361.dp,
            density = OtakuGridDensity.Standard,
            horizontalGap = 12.dp
        )

        assertEquals(2, layout.columns)

        assertEquals(
            174.5f,
            layout.itemWidth.value,
            0.01f
        )
    }

    @Test
    fun exactGridThreshold_hasTwoColumns() {
        val layout = calculateAdaptiveGridLayout(
            availableWidth = 324.dp,
            minItemWidth = 156.dp,
            horizontalGap = 12.dp
        )

        assertEquals(2, layout.columns)
    }

    @Test
    fun belowGridThreshold_hasOneColumn() {
        val layout = calculateAdaptiveGridLayout(
            availableWidth = 323.dp,
            minItemWidth = 156.dp,
            horizontalGap = 12.dp
        )

        assertEquals(1, layout.columns)
    }

    @Test
    fun emptyWidthGrid_stillHasOneColumn() {
        val layout = calculateAdaptiveGridLayout(
            availableWidth = 0.dp
        )

        assertEquals(1, layout.columns)
        assertEquals(0.dp, layout.itemWidth)
    }

    @Test
    fun veryWideGrid_respectsMaximumColumns() {
        val layout = calculateAdaptiveGridLayout(
            availableWidth = 3000.dp,
            density = OtakuGridDensity.Standard
        )

        assertEquals(6, layout.columns)
    }

    @Test
    fun largeFontGrid_reducesColumnsWhenNecessary() {
        val layout = calculateAdaptiveGridLayout(
            availableWidth = 361.dp,
            density = OtakuGridDensity.Standard,
            horizontalGap = 12.dp,
            fontScale = 1.5f
        )

        assertEquals(1, layout.columns)
    }

    @Test
    fun smallFont_doesNotReduceMinimumItemWidth() {
        val width = calculateGridMinItemWidth(
            minItemWidth = 156.dp,
            fontScale = 0.85f
        )

        assertEquals(156.dp, width)
    }

    @Test
    fun largeFont_increasesMinimumItemWidth() {
        val width = calculateGridMinItemWidth(
            minItemWidth = 156.dp,
            fontScale = 1.5f
        )

        assertEquals(
            202.8f,
            width.value,
            0.01f
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidMaximumColumns_isRejected() {
        calculateAdaptiveGridLayout(
            availableWidth = 600.dp,
            maxColumns = 0
        )
    }

    // ========================================================
    // 单栏及双栏布局
    // ========================================================

    @Test
    fun compactWindow_usesSinglePane() {
        val layout = calculateAdaptivePaneLayout(
            availableWidth = 393.dp,
            availableHeight = 852.dp
        )

        assertTrue(layout.isSinglePane)
    }

    @Test
    fun expandedWindow_usesDualPane() {
        val layout = calculateAdaptivePaneLayout(
            availableWidth = 1000.dp,
            availableHeight = 800.dp
        )

        assertTrue(layout.isDualPane)
    }

    @Test
    fun compactHeight_fallsBackToSinglePane() {
        val layout = calculateAdaptivePaneLayout(
            availableWidth = 1200.dp,
            availableHeight = 400.dp
        )

        assertTrue(layout.isSinglePane)
    }

    @Test
    fun forcedSinglePane_ignoresAvailableWidth() {
        val layout = calculateAdaptivePaneLayout(
            availableWidth = 1600.dp,
            availableHeight = 1000.dp,
            mode = OtakuPaneLayoutMode.SinglePane
        )

        assertTrue(layout.isSinglePane)
    }

    @Test
    fun preferredDualPane_respectsMinimumWidths() {
        val layout = calculateAdaptivePaneLayout(
            availableWidth = 500.dp,
            availableHeight = 800.dp,
            mode = OtakuPaneLayoutMode.DualPane
        )

        assertTrue(layout.isSinglePane)
    }

    @Test
    fun preferredDualPane_canBypassAutomaticBreakpoint() {
        val layout = calculateAdaptivePaneLayout(
            availableWidth = 700.dp,
            availableHeight = 800.dp,
            mode = OtakuPaneLayoutMode.DualPane
        )

        assertTrue(layout.isDualPane)
    }

    @Test
    fun dualPane_usesAllAvailableWidth() {
        val layout = calculateAdaptivePaneLayout(
            availableWidth = 1000.dp,
            availableHeight = 800.dp,
            paneGap = 24.dp
        )

        assertEquals(
            390.4f,
            layout.primaryWidth.value,
            0.01f
        )

        assertEquals(
            585.6f,
            layout.secondaryWidth.value,
            0.01f
        )

        assertEquals(
            1000f,
            layout.primaryWidth.value +
                    layout.secondaryWidth.value +
                    layout.paneGap.value,
            0.01f
        )
    }

    @Test
    fun smallPrimaryFraction_respectsPrimaryMinimum() {
        val layout = calculateAdaptivePaneLayout(
            availableWidth = 1000.dp,
            availableHeight = 800.dp,
            config = OtakuPaneLayoutConfig(
                primaryFraction = 0.1f
            )
        )

        assertEquals(
            280f,
            layout.primaryWidth.value,
            0.01f
        )
    }

    @Test
    fun largePrimaryFraction_respectsSecondaryMinimum() {
        val layout = calculateAdaptivePaneLayout(
            availableWidth = 1000.dp,
            availableHeight = 800.dp,
            config = OtakuPaneLayoutConfig(
                primaryFraction = 0.9f
            )
        )

        assertEquals(
            320f,
            layout.secondaryWidth.value,
            0.01f
        )
    }

    @Test
    fun largeFont_canTriggerSinglePaneFallback() {
        val layout = calculateAdaptivePaneLayout(
            availableWidth = 840.dp,
            availableHeight = 800.dp,
            fontScale = 2f
        )

        assertTrue(layout.isSinglePane)
    }

    @Test(expected = IllegalArgumentException::class)
    fun invalidPrimaryFraction_isRejected() {
        OtakuPaneLayoutConfig(
            primaryFraction = 1f
        )
    }
}