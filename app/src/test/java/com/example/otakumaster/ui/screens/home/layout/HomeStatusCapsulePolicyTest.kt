package com.example.otakumaster.ui.screens.home.layout

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeStatusCapsulePolicyTest {
    @Test fun exactFitNeedsNoScroll() {
        val m = calculateHomeStatusCapsuleMetrics(246, 48, 3)
        assertEquals(0, m.maxScrollPx)
        assertEquals(48, m.itemWidthPx)
        assertEquals(3f, m.itemLeftPx(0), 0f)
        assertEquals(195f, m.itemLeftPx(4), 0f)
    }
    @Test fun wideViewportDistributesSlots() {
        val m = calculateHomeStatusCapsuleMetrics(267, 48, 3)
        assertEquals(52, m.itemWidthPx)
        assertEquals(267, m.contentWidthPx)
        assertEquals(3.5f, m.edgePaddingPx, 0f)
        assertEquals(211.5f, m.itemLeftPx(4), 0f)
    }
    @Test fun narrowViewportKeepsMinimumSlot() {
        val m = calculateHomeStatusCapsuleMetrics(154, 48, 3)
        assertEquals(246, m.contentWidthPx)
        assertEquals(92, m.maxScrollPx)
        assertEquals(48, m.itemWidthPx)
    }
    @Test fun scaledFontUsesLargerMinimum() {
        val m = calculateHomeStatusCapsuleMetrics(267, 72, 3)
        assertEquals(72, m.itemWidthPx)
        assertEquals(99, m.maxScrollPx)
    }
    @Test fun zeroViewportIsSafe() {
        val m = calculateHomeStatusCapsuleMetrics(0, 48, 3)
        assertEquals(246, m.maxScrollPx)
        assertTrue(homeStatusRevealOffset(m, 4, 0) in 0..246)
    }
    @Test fun lastItemRevealsAtRightEdge() {
        val m = calculateHomeStatusCapsuleMetrics(154, 48, 3)
        assertEquals(92, homeStatusRevealOffset(m, 4, 0))
    }
    @Test fun firstItemRevealsAtLeftEdge() {
        val m = calculateHomeStatusCapsuleMetrics(154, 48, 3)
        assertEquals(0, homeStatusRevealOffset(m, 0, 92))
    }
    @Test fun alreadyVisibleItemDoesNotRecenter() {
        val m = calculateHomeStatusCapsuleMetrics(154, 48, 3)
        assertEquals(20, homeStatusRevealOffset(m, 1, 20))
    }
    @Test fun tinyViewportCentersTargetWithinBounds() {
        val m = calculateHomeStatusCapsuleMetrics(20, 48, 3)
        assertEquals(113, homeStatusRevealOffset(m, 2, 0))
    }
    @Test fun edgeSpeedIsZeroInMiddle() {
        assertEquals(0f, homeStatusEdgeVelocity(80f, 154f, 22f, 520f), 0f)
    }
    @Test fun edgeSpeedHasExpectedDirectionAndCap() {
        assertEquals(-520f, homeStatusEdgeVelocity(-10f, 154f, 22f, 520f), 0f)
        assertEquals(520f, homeStatusEdgeVelocity(180f, 154f, 22f, 520f), 0f)
        assertEquals(-260f, homeStatusEdgeVelocity(11f, 154f, 22f, 520f), .001f)
    }
    @Test fun overlappingEdgeZonesShrinkForTinyViewport() {
        assertEquals(0f, homeStatusEdgeVelocity(10f, 20f, 22f, 520f), 0f)
        assertEquals(0f, homeStatusEdgeVelocity(0f, 0f, 22f, 520f), 0f)
    }
}
