package com.example.otakumaster.ui.screens.home.search

import com.example.otakumaster.core.search.SearchDocumentBuilder
import com.example.otakumaster.core.search.pinyin.PinyinProvider
import com.example.otakumaster.data.query.HomeSearchRecord
import com.example.otakumaster.data.query.SortDirection
import com.example.otakumaster.ui.screens.home.model.*
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test

class HomeSortFilterTest {
    private val builder = SearchDocumentBuilder(PinyinProvider { cp ->
        when (cp) {
            '啊'.code -> listOf("a")
            '不'.code -> listOf("bu")
            '夏'.code -> listOf("xia")
            '日'.code -> listOf("ri")
            '重'.code -> listOf("zhong", "chong")
            '现'.code -> listOf("xian")
            else -> emptyList()
        }
    })
    private val index = HomeSearchIndex(builder)
    private fun row(id: String, title: String = id, added: Long = 1, updated: Long = added,
                    trace: Long? = null, tags: List<String> = emptyList(), status: String = "plan",
                    series: String? = null, seriesName: String? = series) =
        HomeSearchRecord(id, title, status, series, seriesName, added, updated, tags = tags, latestTraceAt = trace)
    private suspend fun result(rows: List<HomeSearchRecord>, sort: HomeLibrarySort = HomeLibrarySort.Recent,
                               filter: HomeTagFilter = HomeTagFilter.of(), folded: Boolean = false,
                               keyword: String = "", tab: AnimeStatusTab = AnimeStatusTab.ALL) =
        HomeSearchEngine.search(index.prepare(rows), HomeSearchRequest.fromRaw(keyword, tab, folded, sort, filter))

    @Test fun mixedInitialsAndEnglishTieInBothDirections() = runBlocking {
        val titles = listOf("不不不", "abc", "啊不啊", "bbb", "不啊不", "啊啊啊", "aaa")
        val rows = titles.mapIndexed { i, title -> row(i.toString(), title) }
        assertEquals(listOf("aaa", "啊啊啊", "啊不啊", "abc", "不啊不", "bbb", "不不不"),
            result(rows, HomeLibrarySort.NameAscending).items.map { it.displayTitle })
        assertEquals(listOf("bbb", "不不不", "不啊不", "abc", "啊不啊", "aaa", "啊啊啊"),
            result(rows, HomeLibrarySort.NameDescending).items.map { it.displayTitle })
    }
    @Test fun mixedTitlePreservesEnglishAndPunctuation() {
        assertEquals("fate/bbb", HomeNameKey.from(builder.build("ＦＡＴＥ/不不不")).letters)
        assertEquals("aaa", HomeNameKey.from(builder.build("ＡＡＡ")).letters)
        assertEquals("xrzx", HomeNameKey.from(builder.build("夏日重现")).letters)
        assertEquals("未知", HomeNameKey.from(builder.build("未知")).letters)
    }
    @Test fun equalNameUsesStableIdInBothDirections() = runBlocking {
        val rows = listOf(row("z", "AAA"), row("a", "aaa"))
        for (sort in listOf(HomeLibrarySort.NameAscending, HomeLibrarySort.NameDescending))
            assertEquals(listOf("anime_a", "anime_z"), result(rows, sort).items.map { it.key })
    }
    @Test fun seriesDisplayNamesUseSameComparator() = runBlocking {
        val rows = listOf(row("1", "Z", series = "s", seriesName = "啊啊啊"), row("2", "aaa"), row("3", "B"))
        assertEquals(listOf("aaa", "啊啊啊", "B"), result(rows, HomeLibrarySort.NameAscending, folded = true).items.map { it.displayTitle })
        assertEquals(listOf("B", "aaa", "啊啊啊"), result(rows, HomeLibrarySort.NameDescending, folded = true).items.map { it.displayTitle })
    }
    @Test fun allEightSortsAndNullTraceLast() = runBlocking {
        val rows = listOf(row("a", "B", 10, 30, null), row("b", "C", 30, 20, 5), row("c", "A", 20, 10, 15))
        val expected = mapOf(HomeLibrarySort.Recent to "abc", HomeLibrarySort.Oldest to "cba",
            HomeLibrarySort.AddedRecent to "bca", HomeLibrarySort.AddedOldest to "acb",
            HomeLibrarySort.NameAscending to "cab", HomeLibrarySort.NameDescending to "bac",
            HomeLibrarySort.TraceRecent to "cba", HomeLibrarySort.TraceOldest to "bca")
        for ((sort, order) in expected) {
            assertEquals(order.map { "anime_$it" }, result(rows, sort).items.map { it.key })
            assertEquals(sort, HomeLibrarySort.of(sort.basis, sort.direction))
        }
    }
    @Test fun tagsExactAndOrAndStatusKeywordIntersection() = runBlocking {
        val rows = listOf(row("a", "Fate", tags = listOf("校园", "恋爱")), row("b", "Fate Zero", tags = listOf("校园")),
            row("c", "Fate", tags = listOf("恋爱"), status = "watching"), row("d", "Fate", tags = listOf("非校园")), row("e", "Other", tags = listOf("恋爱", "校园")))
        val all = HomeTagFilter.of(listOf("校园", "恋爱"))
        val any = all.withMode(HomeTagMatchMode.Any)
        assertEquals(2, result(rows, filter = all).animeCount)
        assertEquals(4, result(rows, filter = any).animeCount)
        assertEquals(listOf("anime_a"), result(rows, filter = all, keyword = "fate", tab = AnimeStatusTab.PLAN).items.map { it.key })
        assertEquals(listOf("anime_a", "anime_b"), result(rows, filter = any, keyword = "fate", tab = AnimeStatusTab.PLAN).items.map { it.key })
        assertEquals(4, result(rows, filter = any, tab = AnimeStatusTab.PLAN).categoryCount)
    }
    @Test fun filterChangesMatchCountNotFullSeriesMembership() = runBlocking {
        val rows = listOf(row("1", "啊啊啊", tags = listOf("A"), series = "s"), row("2", "aaa", tags = listOf("A"), series = "s"), row("3", "bbb", series = "s"))
        for (sort in listOf(HomeLibrarySort.NameAscending, HomeLibrarySort.NameDescending)) {
            val r = result(rows, sort, HomeTagFilter.of(listOf("A")), folded = true)
            val group = r.items.single() as HomeSearchItem.Series
            assertEquals(2, r.animeCount); assertEquals(3, group.totalCount)
            assertEquals(listOf("aaa", "啊啊啊", "bbb"), group.members.map { it.anime.displayTitle })
            assertEquals(listOf(true, true, false), group.members.map { it.matchesRequest })
        }
    }
    @Test fun searchRelevanceStillOverridesNameAndTrace() = runBlocking {
        val rows = listOf(row("1", "Fate", trace = 1), row("2", "Fate Zero", trace = 100), row("3", "The Fate", trace = 200))
        for (sort in HomeLibrarySort.entries) assertEquals(listOf("anime_1", "anime_2", "anime_3"), result(rows, sort, keyword = "fate").items.map { it.key })
    }
    @Test fun sameTimeSeriesUsesBestMatchingMemberAndNotHiddenTrace() = runBlocking {
        val rows = listOf(row("1", trace = null, tags = listOf("A"), series = "s"), row("2", trace = 99, series = "s"), row("3", trace = 10, tags = listOf("A")))
        for (sort in listOf(HomeLibrarySort.TraceRecent, HomeLibrarySort.TraceOldest))
            assertEquals(listOf("anime_3", "series_s"), result(rows, sort, HomeTagFilter.of(listOf("A")), true).items.map { it.key })
    }
    @Test fun nameKeysReuseOnTraceAndTagChangesAndPruneRename() = runBlocking {
        val r = row("1", "啊啊啊", series = "s", seriesName = "不不不")
        val old = index.prepare(listOf(r))
        val updated = index.prepare(listOf(r.copy(tags = listOf("A"), latestTraceAt = 1)), old)
        assertTrue(old.nameKeys.getValue(r.title) === updated.nameKeys.getValue(r.title))
        assertTrue(old.nameKeys.getValue("不不不") === updated.nameKeys.getValue("不不不"))
        val renamed = index.prepare(listOf(r.copy(title = "aaa", seriesName = "bbb")), updated)
        assertEquals(setOf("aaa", "bbb"), renamed.nameKeys.keys)
    }
    @Test fun emptyFilterModeDoesNotChangeQueryAndTagOrderIrrelevant() {
        assertEquals(HomeSearchRequest.fromRaw(), HomeSearchRequest.fromRaw(filter = HomeTagFilter.of(mode = HomeTagMatchMode.Any)))
        assertEquals(HomeTagFilter.of(listOf("B", "A", "A")), HomeTagFilter.of(listOf("A", "B")))
        assertEquals(HomeTagFilter.of(listOf("A")), HomeTagFilter.restore(listOf("A", 123, " "), "invalid"))
    }
    @Test fun tagCountsDeduplicateWithinWorkAndSortByCountThenName() {
        assertEquals(listOf(HomeTagOption("A", 2), HomeTagOption("B", 1), HomeTagOption("C", 1)),
            homeTagOptions(listOf(listOf("A", "A", "C"), listOf("A", "B", ""))))
    }
    @Test fun applyingCombinedRequestDoesNotResubscribeOrPrepareAgain() = runBlocking {
        val flow = MutableStateFlow(listOf(row("a", tags = listOf("A")), row("b")))
        var subscriptions = 0
        var prepares = 0
        val controller = HomeSearchController(this, { subscriptions++; flow }, { rows, previous ->
            prepares++; index.prepare(rows, previous)
        }, HomeSearchRequest.fromRaw())
        try {
            withTimeout(5000) { controller.state.filterIsInstance<HomeSearchUiState.Ready>().first() }
            val request = HomeSearchRequest.fromRaw(sort = HomeLibrarySort.TraceRecent,
                filter = HomeTagFilter.of(listOf("A")))
            controller.updateRequest(request)
            val ready = withTimeout(5000) { controller.state.filterIsInstance<HomeSearchUiState.Ready>().first { it.request == request } }
            assertEquals(1, ready.result.animeCount)
            assertEquals(1, subscriptions); assertEquals(1, prepares)
        } finally { controller.close() }
    }
}
