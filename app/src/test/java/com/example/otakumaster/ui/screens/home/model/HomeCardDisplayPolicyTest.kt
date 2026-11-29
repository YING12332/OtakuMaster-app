package com.example.otakumaster.ui.screens.home.model

import org.junit.Assert.*
import org.junit.Test

class HomeCardDisplayPolicyTest {
    @Test fun gridEpisodeSuppressesAllTags() {
        assertEquals(HomeCardDetails("第12集"), homeCardDetails(12, listOf("奇幻", "战斗"), false, false))
    }
    @Test fun gridPositiveEpisodeWithoutTags() {
        assertEquals(HomeCardDetails("第1集"), homeCardDetails(1, emptyList(), false, false))
    }
    @Test fun gridZeroNullNegativeEpisodesShowTags() {
        for (episode in listOf(0, null, -1, Int.MIN_VALUE)) {
            assertEquals(HomeCardDetails(inlineTags = listOf("奇幻")),
                homeCardDetails(episode, listOf("奇幻"), false, false))
        }
    }
    @Test fun gridEmptyTagsDoNotCreateExtraContent() {
        assertEquals(HomeCardDetails(), homeCardDetails(0, listOf("", "  ", "\t"), false, false))
    }
    @Test fun listShowsEpisodeAndTagsTogether() {
        assertEquals(HomeCardDetails("第12集", separateTags = listOf("奇幻", "战斗")),
            homeCardDetails(12, listOf("奇幻", "战斗"), true, false))
    }
    @Test fun listInvalidEpisodeStillShowsTags() {
        assertEquals(HomeCardDetails(separateTags = listOf("标签")),
            homeCardDetails(null, listOf(" 标签 "), true, false))
    }
    @Test fun maximumEpisodeIsNotConvertedToTotalEpisodes() {
        assertEquals("第2147483647集", homeCardDetails(Int.MAX_VALUE, emptyList(), false, false).episodeText)
    }
    @Test fun seriesNeverInheritsMemberMetadata() {
        for (listMode in listOf(true, false)) assertEquals(HomeCardDetails(),
            homeCardDetails(12, listOf("成员标签"), listMode, true))
    }
    @Test fun tagCleaningPreservesOrderAndSource() {
        val source = mutableListOf("  奇幻 ", "", "战斗", "奇幻")
        val result = homeCardDetails(0, source, false, false)
        assertEquals(listOf("奇幻", "战斗", "奇幻"), result.inlineTags)
        assertEquals(listOf("  奇幻 ", "", "战斗", "奇幻"), source)
    }
    @Test fun fitsTwoTagsAndOverflow() {
        assertEquals(HomeTagFit(2, 3), fitHomeTags(listOf(25, 20), 5, 71, 4) { 18 })
    }
    @Test fun keepsMoreActualTagsBeforeOverflow() {
        assertEquals(HomeTagFit(2), fitHomeTags(listOf(25, 20), 5, 50, 4) { 18 })
    }
    @Test fun narrowSpaceFitsFirstOnlyWithOptionalOverflow() {
        assertEquals(HomeTagFit(1, 4), fitHomeTags(listOf(25, 40), 5, 48, 4) { 18 })
        assertEquals(HomeTagFit(1), fitHomeTags(listOf(25, 40), 5, 28, 4) { 18 })
    }
    @Test fun noOrphanOverflowOrLaterTagWhenFirstDoesNotFit() {
        assertEquals(HomeTagFit(0), fitHomeTags(listOf(50, 10), 4, 20, 4) { 10 })
        assertEquals(HomeTagFit(0), fitHomeTags(listOf(20), 3, 0, 4) { 10 })
    }
    @Test fun listCanFitThreeAndNoOverflowWhenAllVisible() {
        assertEquals(HomeTagFit(3), fitHomeTags(listOf(20, 20, 20), 3, 68, 4) { error("unexpected marker") })
    }
    @Test fun overflowCountUsesOnlyActualVisibleTags() {
        assertEquals(HomeTagFit(3, 97), fitHomeTags(listOf(10, 10, 10), 100, 70, 4) { n ->
            assertEquals(97, n); 20
        })
    }
}
