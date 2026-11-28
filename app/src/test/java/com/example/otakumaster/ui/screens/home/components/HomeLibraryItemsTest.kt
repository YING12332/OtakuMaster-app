package com.example.otakumaster.ui.screens.home.components

import com.example.otakumaster.data.db.entities.AnimeEntity
import com.example.otakumaster.data.query.AnimeSortField
import com.example.otakumaster.data.query.SortDirection
import com.example.otakumaster.ui.screens.home.model.HomeLibrarySort
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

/** 真实纯 Kotlin 分组函数；输入顺序模拟 Repository 已按时间/名称排序的结果。 */
class HomeLibraryItemsTest {
    private fun anime(id: String, title: String, seriesId: String? = null, createdAt: Long = 1) =
        AnimeEntity(id = id, title = title, currentStatus = "plan", seriesId = seriesId, createdAt = createdAt)

    private val a = anime("a", "z-last", "series", 1)
    private val b = anime("b", "alpha", null, 999)
    private val c = anime("c", "x-member", "series", 2)
    private val d = anime("d", "Gamma", "  ", 100)
    private val sortedByUpdate = listOf(a, b, c, d)

    @Test fun allSortModesMapToExistingQueryFields() {
        assertEquals(AnimeSortField.CREATED_AT, HomeLibrarySort.Recent.field)
        assertEquals(SortDirection.DESC, HomeLibrarySort.Recent.direction)
        assertEquals(SortDirection.ASC, HomeLibrarySort.Oldest.direction)
        assertEquals(AnimeSortField.TITLE, HomeLibrarySort.NameAscending.field)
        assertEquals(SortDirection.ASC, HomeLibrarySort.NameAscending.direction)
        assertEquals(SortDirection.DESC, HomeLibrarySort.NameDescending.direction)
    }

    @Test fun unfoldedPreservesRepositoryOrdering() = runBlocking {
        val result = buildHomeListItems(sortedByUpdate, false, HomeLibrarySort.Recent) { error("不应查询系列名") }
        assertEquals(listOf("anime_a", "anime_b", "anime_c", "anime_d"), result.map { it.key })
    }

    @Test fun recentGroupUsesFirstMatchingMemberInUpdateOrder() = runBlocking {
        val result = buildHomeListItems(sortedByUpdate, true, HomeLibrarySort.Recent) { "Beta" }
        assertEquals(listOf("series_series", "anime_b", "anime_d"), result.map { it.key })
        assertEquals(2, (result.first() as HomeListItem.Series).count)
    }

    @Test fun oldestGroupUsesFirstMatchingMemberInAscendingUpdateOrder() = runBlocking {
        val result = buildHomeListItems(sortedByUpdate.reversed(), true, HomeLibrarySort.Oldest) { "Beta" }
        assertEquals(listOf("anime_d", "series_series", "anime_b"), result.map { it.key })
    }

    @Test fun ascendingGroupSortUsesVisibleSeriesTitle() = runBlocking {
        val result = buildHomeListItems(sortedByUpdate, true, HomeLibrarySort.NameAscending) { "Beta" }
        assertEquals(listOf("alpha", "Beta", "Gamma"), result.map { it.displayTitle })
    }

    @Test fun descendingGroupSortUsesVisibleSeriesTitle() = runBlocking {
        val result = buildHomeListItems(sortedByUpdate, true, HomeLibrarySort.NameDescending) { "Beta" }
        assertEquals(listOf("Gamma", "Beta", "alpha"), result.map { it.displayTitle })
    }

    @Test fun missingSeriesNameDoesNotLoseMembers() = runBlocking {
        val result = buildHomeListItems(listOf(a, c), true, HomeLibrarySort.Recent) { null }
        assertEquals("未命名系列", result.single().displayTitle)
        assertEquals(2, (result.single() as HomeListItem.Series).count)
    }

    @Test fun emptyResultDoesNotQuerySeries() = runBlocking {
        assertTrue(buildHomeListItems(emptyList(), true, HomeLibrarySort.NameAscending) { error("不应查询") }.isEmpty())
    }
}
