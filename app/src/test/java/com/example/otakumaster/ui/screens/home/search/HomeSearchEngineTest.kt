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
            '飞'.code -> listOf("fei")
            '安'.code -> listOf("an")
            '宁'.code -> listOf("ning")
            '饭'.code -> listOf("fan")
            else -> emptyList()
        }
    }))
    private fun row(id: String, title: String, status: String = "plan", series: String? = null,
                    name: String? = series, created: Long = 1, updated: Long = created) =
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
    @Test fun missingSeriesAndBlankSeriesAreStandalone() = runBlocking {
        val r = result(listOf(row("1", "A", series = "missing", name = null), row("2", "B", series = " ")), folded = true)
        assertEquals(listOf("anime_1", "anime_2"), r.items.map { it.key })
        assertEquals(2, r.groupCount)
        assertEquals(0, r.seriesCount)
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
    @Test fun relevanceReorderingAndStableTie() = runBlocking {
        val rows = listOf(row("z", "fs", updated = 1), row("b", "Fate/stay night", updated = 9), row("a", "Foo/stuff", updated = 9))
        assertEquals(listOf("anime_z", "anime_a", "anime_b"), result(rows, "fs").items.map { it.key })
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
    @Test fun singleLetterLiteralRankingBeforeUserSort() = runBlocking {
        val rows = listOf(row("1", "Angels of death", updated = 99), row("2", "Fate", updated = 1),
            row("3", "fx战士", updated = 5), row("4", "F", updated = 0), row("5", "飞安宁", updated = 100))
        assertEquals(listOf("anime_4", "anime_3", "anime_2", "anime_1"), result(rows, "f").items.map { it.key })
        assertEquals(listOf("anime_4", "anime_2", "anime_3", "anime_1"), result(rows, "Ｆ", sort = HomeLibrarySort.Oldest).items.map { it.key })
        assertEquals(listOf("anime_4", "anime_2", "anime_3", "anime_1"), result(rows, "f", sort = HomeLibrarySort.NameAscending).items.map { it.key })
        assertEquals(listOf("anime_4", "anime_3", "anime_2", "anime_1"), result(rows, "f", sort = HomeLibrarySort.NameDescending).items.map { it.key })
        assertEquals(listOf("anime_5", "anime_1", "anime_3", "anime_2", "anime_4"), result(rows).items.map { it.key })
    }
    @Test fun literalThenFullPinyinThenInitials() = runBlocking {
        val rows = listOf(row("1", "飞安宁", updated = 100), row("2", "Fate Angel Night", updated = 99),
            row("3", "饭", updated = 98), row("4", "The fan", updated = 97), row("5", "Fan club", updated = 1), row("6", "FAN", updated = 0))
        assertEquals(listOf("anime_6", "anime_5", "anime_4", "anime_3", "anime_2", "anime_1"), result(rows, "fan").items.map { it.key })
    }
    @Test fun foldedGroupUsesBestMatchingMemberAndAllMatchingMemberTime() = runBlocking {
        val rows = listOf(row("1", "F", series = "s", name = "Zulu", updated = 1),
            row("2", "The F", series = "s", name = "Zulu", updated = 100),
            row("3", "F", series = "t", name = "Alpha", updated = 50), row("4", "Fate", updated = 200),
            row("5", "Other", series = "t", name = "Alpha", updated = 999))
        assertEquals(listOf("series_s", "series_t", "anime_4"), result(rows, "f", folded = true).items.map { it.key })
        assertEquals(listOf("series_s", "series_t", "anime_4"), result(rows, "f", folded = true, sort = HomeLibrarySort.Oldest).items.map { it.key })
        val r = result(rows, "f", folded = true, sort = HomeLibrarySort.NameAscending)
        assertEquals(listOf("series_t", "series_s", "anime_4"), r.items.map { it.key })
        assertEquals(listOf("series_s", "series_t", "anime_4"), result(rows, "f", folded = true, sort = HomeLibrarySort.NameDescending).items.map { it.key })
        assertEquals(4, r.animeCount); assertEquals(3, r.groupCount)
        assertEquals(2, (r.items[1] as HomeSearchItem.Series).count)
        assertTrue(r.items[1].highlightRanges.isEmpty())
    }
    @Test fun excludedCategoryMemberCannotPromoteSeries() = runBlocking {
        val rows = listOf(row("1", "F", "watching", "s", "S", updated = 999),
            row("2", "The F", "plan", "s", "S", updated = 100), row("3", "Fate", "plan", updated = 1))
        assertEquals(listOf("anime_3", "series_s"), result(rows, "f", AnimeStatusTab.PLAN, true).items.map { it.key })
    }
    @Test fun pinyinPrefixBeforeInternalForEveryUserSort() = runBlocking {
        val rows = listOf(row("a", "灼眼的夏娜", updated = 100), row("b", "夏日重现", updated = 1),
            row("c", "夏日", updated = 2), row("d", "The xia", updated = 0))
        for (sort in listOf(HomeLibrarySort.Recent, HomeLibrarySort.Oldest,
                HomeLibrarySort.NameAscending, HomeLibrarySort.NameDescending)) {
            val keys = result(rows, "xia", sort = sort).items.map { it.key }
            assertEquals("anime_d", keys.first())
            assertEquals(setOf("anime_b", "anime_c"), keys.subList(1, 3).toSet())
            assertEquals("anime_a", keys.last())
        }
        assertEquals(listOf("anime_d", "anime_c", "anime_b", "anime_a"), result(rows, "xia").items.map { it.key })
        assertEquals(listOf("anime_d", "anime_b", "anime_c", "anime_a"),
            result(rows, "xia", sort = HomeLibrarySort.Oldest).items.map { it.key })
        assertEquals(listOf("anime_a", "anime_c", "anime_b", "anime_d"), result(rows).items.map { it.key })
    }
    @Test fun foldedSeriesInheritsBestEligiblePrefixWithoutChangingMemberCount() = runBlocking {
        val rows = listOf(row("1", "夏日重现", "watching", "s", "Z", updated = 1),
            row("2", "灼眼的夏娜", "plan", "s", "Z", updated = 100),
            row("3", "夏日", "plan", updated = 2), row("4", "Other", "plan", "s", "Z", updated = 999))
        val all = result(rows, "xia", folded = true)
        assertEquals(listOf("series_s", "anime_3"), all.items.map { it.key })
        assertEquals(2, (all.items.first() as HomeSearchItem.Series).count)
        val plan = result(rows, "xia", AnimeStatusTab.PLAN, true)
        assertEquals(listOf("anime_3", "series_s"), plan.items.map { it.key })
        assertEquals(1, (plan.items.last() as HomeSearchItem.Series).count)
    }
    @Test fun completeMembersAreNotLimitedByCategoryOrKeyword() = runBlocking {
        val rows = listOf(row("1", "Fate", series = "s", updated = 1),
            row("2", "Fate Zero", series = "s", updated = 100),
            row("3", "Other", status = "watching", series = "s", updated = 999),
            row("4", "Different", status = "unknown", series = "s"),
            row("5", "Other series", series = "t"))
        val r = result(rows, "fate", AnimeStatusTab.PLAN, true)
        val g = r.items.single() as HomeSearchItem.Series
        assertEquals(2, r.animeCount); assertEquals(1, r.seriesCount)
        assertEquals(2, g.count); assertEquals(4, g.totalCount)
        assertEquals("2/4 部", g.countLabel)
        assertEquals(HomeSeriesDistribution(2, 1, 0, 0, 1), g.distribution)
        assertEquals(listOf("1", "2", "3", "4"), g.members.map { it.anime.record.id })
        assertEquals(listOf(true, true, false, false), g.members.map { it.matchesRequest })
        assertTrue(g.members[0].anime.highlightRanges.isNotEmpty())
        assertTrue(g.members[2].anime.highlightRanges.isEmpty())
        assertEquals(setOf("s", "t"), r.validSeriesIds)
    }
    @Test fun completeSeriesDistributionAndMemberSortUseCurrentSnapshot() = runBlocking {
        val rows = listOf(row("a", "Z", "plan", "s", updated = 10),
            row("b", "A", "completed", "s", updated = 5), row("c", "M", "dropped", "s", updated = 1))
        val snapshot = index.prepare(rows)
        for ((sort, order) in listOf(HomeLibrarySort.Recent to listOf("a", "b", "c"),
            HomeLibrarySort.Oldest to listOf("c", "b", "a"), HomeLibrarySort.NameAscending to listOf("b", "c", "a"),
            HomeLibrarySort.NameDescending to listOf("a", "c", "b"))) {
            val g = HomeSearchEngine.search(snapshot, HomeSearchRequest.fromRaw(folded = true, sort = sort)).items.single() as HomeSearchItem.Series
            assertEquals(order, g.members.map { it.anime.record.id })
            assertEquals(HomeSeriesDistribution(1, 0, 1, 1), g.distribution)
            assertEquals("共 3 部", g.countLabel)
        }
        val changed = index.prepare(rows.take(2).map { it.copy(currentStatus = "watching") }, snapshot)
        val g = HomeSearchEngine.search(changed, HomeSearchRequest.fromRaw(folded = true)).items.single() as HomeSearchItem.Series
        assertEquals(2, g.totalCount); assertEquals(HomeSeriesDistribution(watching = 2), g.distribution)
        assertEquals(3, snapshot.seriesById.getValue("s").distribution.total)
        assertTrue(snapshot.entries[0].document === changed.entries[0].document)
    }
    @Test fun singleMemberAndUnmatchedSeriesAreCountedCorrectly() = runBlocking {
        val r = result(listOf(row("1", "Fate", series = "s"), row("2", "Other", series = "t"), row("3", "Fate")), "fate", folded = true)
        assertEquals(2, r.animeCount); assertEquals(2, r.groupCount); assertEquals(1, r.seriesCount)
        val g = r.items.filterIsInstance<HomeSearchItem.Series>().single()
        assertEquals(1, g.totalCount); assertEquals(1, g.members.size)
        assertEquals(setOf("s", "t"), r.validSeriesIds)
    }
}
