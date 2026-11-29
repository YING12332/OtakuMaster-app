package com.example.otakumaster.ui.screens.home.search

import com.example.otakumaster.core.search.SearchDocumentBuilder
import com.example.otakumaster.core.search.SearchRange
import com.example.otakumaster.core.search.pinyin.PinyinProvider
import com.example.otakumaster.data.query.HomeSearchRecord
import com.example.otakumaster.ui.screens.home.model.AnimeStatusTab
import com.example.otakumaster.ui.screens.home.model.HomeLibrarySort
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class HomeSearchEngineTest {
    private val index = HomeSearchIndex(SearchDocumentBuilder(PinyinProvider { cp ->
        when (cp) {
            '夏'.code -> listOf("xia")
            '日'.code -> listOf("ri")
            '重'.code -> listOf("zhong")
            '现'.code -> listOf("xian")
            else -> emptyList()
        }
    }))
    private fun row(id: String, title: String, status: String = "plan", series: String? = null,
                    name: String? = null, created: Long = 1, updated: Long = created) =
        HomeSearchRecord(id, title, status, series, name, created, updated)
    private suspend fun result(rows: List<HomeSearchRecord>, raw: String = "",
                               tab: AnimeStatusTab = AnimeStatusTab.ALL, folded: Boolean = false,
                               sort: HomeLibrarySort = HomeLibrarySort.Recent) =
        HomeSearchEngine.search(index.prepare(rows), HomeSearchRequest.fromRaw(raw, tab, folded, sort))

    @Test fun normalizedRequestsHaveSameIdentity() {
        assertEquals(HomeSearchRequest.fromRaw("Fate"), HomeSearchRequest.fromRaw(" ＦＡＴＥ "))
        assertFalse(HomeSearchRequest.fromRaw("fs") == HomeSearchRequest.fromRaw("f s"))
    }
    @Test fun pinyinAndHighlightsPreserveOriginalRecord() = runBlocking {
        val rows = listOf(row("1", "夏日重现"), row("2", "Fate/stay night"))
        val r = result(rows, "cx")
        val item = r.items.single() as HomeSearchItem.Anime
        assertEquals(rows[0], item.record)
        assertEquals(listOf(SearchRange(2, 4)), item.highlightRanges)
        assertEquals(listOf("anime_2"), result(rows, "a").items.map { it.key })
    }
    @Test fun duplicateTitlesRemainIndependent() = runBlocking {
        val r = result(listOf(row("b", "夏日重现"), row("a", "夏日重现")), "xrcx")
        assertEquals(listOf("anime_a", "anime_b"), r.items.map { it.key })
        assertEquals(2, r.animeCount)
        assertEquals(2, r.groupCount)
    }
    @Test fun categoryAndKeywordAreIntersected() = runBlocking {
        val rows = listOf(row("1", "Fate", "plan"), row("2", "Fate", "watching"), row("3", "Other"))
        val r = result(rows, "fate", AnimeStatusTab.PLAN)
        assertEquals(3, r.libraryCount)
        assertEquals(2, r.categoryCount)
        assertEquals(listOf("anime_1"), r.items.map { it.key })
        assertEquals(listOf("anime_2"), result(rows, "fate", AnimeStatusTab.WATCHING).items.map { it.key })
    }
    @Test fun distinguishesThreeEmptyReasons() = runBlocking {
        assertEquals(HomeSearchEmptyReason.LibraryEmpty, result(emptyList(), "x").emptyReason)
        val rows = listOf(row("1", "Fate"))
        assertEquals(HomeSearchEmptyReason.CategoryEmpty, result(rows, "x", AnimeStatusTab.DROPPED).emptyReason)
        assertEquals(HomeSearchEmptyReason.NoMatchingResults, result(rows, "x").emptyReason)
        assertNull(result(rows).emptyReason)
    }
    @Test fun countsGroupsEvenWhenUnfolded() = runBlocking {
        val rows = listOf(row("1", "Fate A", series = "s"), row("2", "Fate B", series = "s"),
            row("3", "Fate C", series = " "), row("4", "Fate D"))
        val r = result(rows, "fate")
        assertEquals(4, r.items.size)
        assertEquals(4, r.animeCount)
        assertEquals(3, r.groupCount)
    }
    @Test fun aggregationOnlyIncludesMatchingMembers() = runBlocking {
        val rows = listOf(row("1", "Fate A", series = "s", name = "系列", created = 2),
            row("2", "Fate B", series = "s", name = "系列", created = 3),
            row("3", "Other", series = "s", name = "系列", created = 99),
            row("4", "Fate C", status = "watching", series = "s", name = "系列"))
        val r = result(rows, "fate", AnimeStatusTab.PLAN, true)
        assertEquals(2, r.animeCount)
        assertEquals(1, r.groupCount)
        val group = r.items.single() as HomeSearchItem.Series
        assertEquals(2, group.count)
        assertEquals(3L, group.latestCreatedAt)
        assertEquals("系列", group.seriesName)
        assertTrue(group.highlightRanges.isEmpty())
    }
    @Test fun missingSeriesAndBlankSeriesFollowLegacyRules() = runBlocking {
        val r = result(listOf(row("1", "A", series = "missing"), row("2", "B", series = " ")), folded = true)
        val group = r.items.first { it is HomeSearchItem.Series } as HomeSearchItem.Series
        assertEquals("未命名系列", group.seriesName)
        assertEquals(2, r.groupCount)
        assertTrue(r.items.any { it.key == "anime_2" })
    }
    @Test fun seriesNameDoesNotExpandSearchScope() = runBlocking {
        val r = result(listOf(row("1", "Other", series = "s", name = "Fate")), "fate", folded = true)
        assertEquals(0, r.animeCount)
    }
    @Test fun timeSortUsesEffectiveUpdatedAtNotCreatedAt() = runBlocking {
        val rows = listOf(row("1", "B", created = 99, updated = 1), row("2", "A", created = 1, updated = 9))
        assertEquals(listOf("anime_2", "anime_1"), result(rows).items.map { it.key })
        assertEquals(listOf("anime_1", "anime_2"), result(rows, sort = HomeLibrarySort.Oldest).items.map { it.key })
    }
    @Test fun foldedTimeSortUsesFirstMatchingMember() = runBlocking {
        val rows = listOf(row("1", "Fate A", series = "s", updated = 1), row("2", "Fate B", series = "s", updated = 10),
            row("3", "Fate C", updated = 5), row("4", "Other", series = "s", updated = 100))
        assertEquals(listOf("series_s", "anime_3"), result(rows, "fate", folded = true).items.map { it.key })
        val other = rows.map { if (it.id == "1") it.copy(effectiveUpdatedAt = 7) else it }
        assertEquals(listOf("anime_3", "series_s"), result(other, "fate", folded = true, sort = HomeLibrarySort.Oldest).items.map { it.key })
    }
    @Test fun nameSortRespectsDisplayNameAndAsciiCase() = runBlocking {
        val rows = listOf(row("1", "A", series = "s", name = "Zulu"), row("2", "b"), row("3", "C"))
        assertEquals(listOf("anime_1", "anime_2", "anime_3"), result(rows, sort = HomeLibrarySort.NameAscending).items.map { it.key })
        assertEquals(listOf("anime_3", "anime_2", "anime_1"), result(rows, sort = HomeLibrarySort.NameDescending).items.map { it.key })
        assertEquals(listOf("anime_2", "anime_3", "series_s"), result(rows, folded = true, sort = HomeLibrarySort.NameAscending).items.map { it.key })
        assertEquals(listOf("series_s", "anime_3", "anime_2"), result(rows, folded = true, sort = HomeLibrarySort.NameDescending).items.map { it.key })
    }
    @Test fun noRelevanceReorderingAndStableTie() = runBlocking {
        val rows = listOf(row("z", "fs", updated = 1), row("b", "Fate/stay night", updated = 9), row("a", "Foo/stuff", updated = 9))
        assertEquals(listOf("anime_a", "anime_b", "anime_z"), result(rows, "fs").items.map { it.key })
    }
    @Test fun nonFoldedNameUsesUnicodeScalarOrder() = runBlocking {
        val rows = listOf(row("1", "😀"), row("2", "\uE000"))
        assertEquals(listOf("anime_2", "anime_1"), result(rows, sort = HomeLibrarySort.NameAscending).items.map { it.key })
    }
    @Test fun blankQueryDoesNotHighlight() = runBlocking {
        val r = result(listOf(row("1", "Fate")), " \u3000 ")
        assertEquals(1, r.animeCount)
        assertTrue(r.items.single().highlightRanges.isEmpty())
    }
}
