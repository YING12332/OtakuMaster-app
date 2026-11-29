package com.example.otakumaster.ui.screens.home.layout

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** C-R1：输入法仅缩短真实内容区，不改变既有页面视觉模式。 */
class HomeImeLayoutPolicyTest {
    @Test
    fun keyboardKeepsStandardVisualGeometry() {
        val before = calculateHomeLayout(393.dp, 720.dp)
        val during = calculateHomeLayout(393.dp, 320.dp, modeReferenceHeight = 720.dp)
        assertEquals(HomeLayoutMode.Standard, during.mode)
        assertEquals(before.horizontalPadding, during.horizontalPadding)
        assertEquals(before.sectionSpacing, during.sectionSpacing)
        assertEquals(before.gridSpacing, during.gridSpacing)
        assertTrue(during.showSupportingHeader)
    }

    @Test
    fun keyboardUsesActualHeightForScrollableHeaderDecision() {
        val during = calculateHomeLayout(393.dp, 120.dp, modeReferenceHeight = 720.dp)
        assertEquals(120.dp, during.availableHeight)
        assertEquals(0.dp, during.estimatedRemainingContentHeight)
        assertTrue(during.hasScrollableHeader)
    }

    @Test
    fun genuineCompactWindowKeepsCompactMode() {
        val during = calculateHomeLayout(393.dp, 200.dp, modeReferenceHeight = 380.dp)
        assertEquals(HomeLayoutMode.CompactHeight, during.mode)
        assertFalse(during.showSupportingHeader)
    }

    @Test
    fun keyboardKeepsExpandedMode() {
        val during = calculateHomeLayout(900.dp, 300.dp, modeReferenceHeight = 700.dp)
        assertEquals(HomeLayoutMode.Expanded, during.mode)
        assertEquals(24.dp, during.horizontalPadding)
    }

    @Test
    fun defaultPolicyStillUsesActualWindowHeight() {
        assertEquals(HomeLayoutMode.CompactHeight, calculateHomeLayout(393.dp, 320.dp).mode)
        assertEquals(HomeLayoutMode.Standard, calculateHomeLayout(393.dp, 720.dp).mode)
    }
}
