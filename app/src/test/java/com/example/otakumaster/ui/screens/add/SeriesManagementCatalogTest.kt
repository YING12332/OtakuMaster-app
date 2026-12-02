package com.example.otakumaster.ui.screens.add

import com.example.otakumaster.core.search.SearchDocumentBuilder
import com.example.otakumaster.core.search.pinyin.PinyinProvider
import com.example.otakumaster.data.query.SeriesManagementRecord
import org.junit.Test
import java.util.concurrent.CancellationException

class SeriesManagementCatalogTest {
    private val readings = mapOf('物' to "wu", '语' to "yu", '系' to "xi", '列' to "lie", '刀' to "dao", '剑' to "jian")
    private val builder = SearchDocumentBuilder(PinyinProvider { cp -> readings[cp.toChar()]?.let { listOf(it) }.orEmpty() })
    private fun row(id: String, name: String = id, time: Long = 0, count: Int = 0) = SeriesManagementRecord(id, name, time, count)
    private fun catalog(vararg rows: SeriesManagementRecord) = SeriesManagementCatalog.build(rows.toList(), builder)
    private fun SeriesManagementCatalog.ids(query: String = "", empty: Boolean = false, sort: SeriesManageSort = SeriesManageSort.Time,
        asc: Boolean = false) = search(query, empty, sort, asc).map { it.id }

    @Test fun allThreeSortsAndStableTies() {
        val c = catalog(row("z", "AIR", 8, 1), row("a", "Fate", 8, 3), row("b", "物语", 2, 3), row("c", "刀剑", 0, 0))
        check(c.ids() == listOf("a", "z", "b", "c"))
        check(c.ids(asc = true) == listOf("c", "b", "a", "z"))
        check(c.ids(sort = SeriesManageSort.Count) == listOf("a", "b", "z", "c"))
        check(c.ids(sort = SeriesManageSort.Count, asc = true) == listOf("c", "z", "a", "b"))
        check(c.ids(sort = SeriesManageSort.Name, asc = true) == listOf("z", "c", "a", "b"))
        check(c.ids(sort = SeriesManageSort.Name) == listOf("b", "a", "c", "z"))
    }
    @Test fun queryAndEmptyFilterCombineWithoutChangingSort() {
        val c = catalog(row("a", "物语系列", 5, 2), row("b", "物语", 7), row("c", "Fate", 9))
        check(c.ids("wy") == listOf("b", "a"))
        check(c.ids("wuyu", empty = true) == listOf("b"))
        check(c.ids("wyxl", empty = true).isEmpty())
        check(c.ids("FATE") == listOf("c"))
        check(c.ids(empty = true) == listOf("c", "b"))
        check(c.size == 3)
    }
    @Test fun exactNamesUseWholeLibraryAndExcludeOnlySelf() {
        val c = catalog(row("a", "Fate%_", 1, 4), row("b", "Fate%_"), row("c", "物语"))
        check(c.containsExact(" Fate%_ "))
        check(c.containsExact("Fate%_", "a"))
        check(!c.containsExact("物语", "c"))
        check(!c.containsExact("fate%_") && !c.containsExact("wy"))
        check(c.ids("%") == listOf("a", "b"))
    }
    @Test fun renamingDoesNotMoveTimeSortedRow() {
        val rows = listOf(row("a", "AIR", 1), row("b", "Fate", 3))
        check(SeriesManagementCatalog.build(rows, builder).ids() == SeriesManagementCatalog.build(rows.map {
            if (it.id == "a") it.copy(name = "Z") else it
        }, builder).ids())
    }
    @Test fun noCandidateLimitAndEmptyLibrary() {
        val c = SeriesManagementCatalog.build((1..400).map { row("s$it", "Series $it", it.toLong()) }, builder)
        check(c.ids().size == 400 && c.ids().first() == "s400")
        check(c.ids("Series 400").single() == "s400")
        check(catalog().ids().isEmpty() && catalog().size == 0)
    }
    @Test fun directBrowseMatchesIndexedResultsForEveryTimeAndCountOrder() {
        val rows = listOf(row("z", "物语", 8, 1), row("a", "Fate", 8, 3), row("b", "物语", 2, 3),
            row("c", "刀剑", 0, 0), row("d", "AIR", 0, 0))
        val c = SeriesManagementCatalog.build(rows, builder)
        for (sort in listOf(SeriesManageSort.Time, SeriesManageSort.Count)) {
            for (asc in listOf(true, false)) for (onlyEmpty in listOf(true, false)) {
                check(SeriesManagementCatalog.browse(rows, onlyEmpty, sort, asc) == c.search("", onlyEmpty, sort, asc))
            }
        }
        check(SeriesManagementCatalog.browse(emptyList(), false, SeriesManageSort.Time, false).isEmpty())
    }
    @Test fun directBrowseSupportsCancellationAndRejectsNameOrder() {
        val rows = (1..100).map { row("s$it", time = it.toLong()) }
        var calls = 0
        check(runCatching { SeriesManagementCatalog.browse(rows, false, SeriesManageSort.Time, false) {
            if (++calls == 10) throw CancellationException()
        } }.exceptionOrNull() is CancellationException)
        check(runCatching { SeriesManagementCatalog.browse(rows, false, SeriesManageSort.Name, false) }.exceptionOrNull() is IllegalArgumentException)
    }
    @Test fun indexAndSearchCancellation() {
        val rows = (1..30).map { row("s$it") }
        var calls = 0
        check(runCatching { SeriesManagementCatalog.build(rows, builder) { if (++calls == 10) throw CancellationException() } }.exceptionOrNull() is CancellationException)
        val c = SeriesManagementCatalog.build(rows, builder)
        calls = 0
        check(runCatching { c.search("s", false, SeriesManageSort.Time, false) { if (++calls == 10) throw CancellationException() } }.exceptionOrNull() is CancellationException)
    }
}
