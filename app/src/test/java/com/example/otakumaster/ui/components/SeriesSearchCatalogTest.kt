package com.example.otakumaster.ui.components

import com.example.otakumaster.core.search.SearchDocumentBuilder
import com.example.otakumaster.core.search.pinyin.PinyinProvider
import com.example.otakumaster.data.db.entities.AnimeSeriesEntity
import org.junit.Test
import java.util.concurrent.CancellationException

class SeriesSearchCatalogTest {
    private val readings = mapOf('物' to "wu", '语' to "yu", '系' to "xi", '列' to "lie",
        '刀' to "dao", '剑' to "jian", '神' to "shen", '域' to "yu")
    private val builder = SearchDocumentBuilder(PinyinProvider { cp -> readings[cp.toChar()]?.let { listOf(it) }.orEmpty() })
    private fun row(id: String, name: String = id, time: Long = 0, deleted: Boolean = false) =
        AnimeSeriesEntity(id = id, name = name, createdAt = time, isDeleted = deleted)
    private fun build(vararg rows: AnimeSeriesEntity) = SeriesSearchCatalog.build(rows.toList(), builder)

    @Test fun allCandidatesUseCreatedAtDescendingAndStableIdTies() {
        val rows = listOf(row("z", time = 5), row("b", time = 9), row("a", time = 9), row("old", time = 0))
        val expected = listOf("a", "b", "z", "old")
        check(SeriesSearchCatalog.build(rows, builder).search("").map { it.id } == expected)
        check(SeriesSearchCatalog.build(rows.reversed(), builder).search("").map { it.id } == expected)
    }
    @Test fun selectionLookupCannotReorderOrFilterList() {
        val catalog = build(row("new", time = 10), row("old"), row("middle", time = 5))
        val before = catalog.search("")
        check(catalog.active("old")?.id == "old")
        check(catalog.active("middle")?.id == "middle")
        check(catalog.search("") == before)
        check(catalog.active(null) == null && catalog.active("missing") == null)
    }
    @Test fun fullPinyinInitialsAndLiteralSearchRetainTimeOrder() {
        val catalog = build(row("w1", "物语系列", 5), row("w2", "物语", 1), row("d", "刀剑神域系列", 9), row("f", "Fate 系列", 0))
        check(catalog.search("wy").map { it.id } == listOf("w1", "w2"))
        check(catalog.search("wuyu").map { it.id } == listOf("w1", "w2"))
        check(catalog.search("wyxl").map { it.id } == listOf("w1"))
        check(catalog.search("dj").single().id == "d")
        check(catalog.search("FATE").single().id == "f")
        check(catalog.search("系列").map { it.id } == listOf("d", "w1", "f"))
    }
    @Test fun duplicateDetectionUsesExactTrimmedNameNotSearchSemantics() {
        val catalog = build(row("one", "Fate%_"), row("two", "物语系列"))
        check(!catalog.canCreate("  ") && !catalog.canCreate(" Fate%_ "))
        check(catalog.canCreate("fate%_") && catalog.canCreate("Fate") && catalog.canCreate("wy"))
        check(catalog.search("%").single().id == "one")
        check(catalog.search("_").single().id == "one")
    }
    @Test fun deletedSeriesAreNotSearchableOrDuplicate() {
        val catalog = build(row("dead", "旧系列", deleted = true), row("active", "新系列"))
        check(catalog.search("").single().id == "active")
        check(catalog.active("dead") == null && catalog.canCreate("旧系列"))
    }
    @Test fun allLargeLibraryCandidatesRemainAccessible() {
        val catalog = SeriesSearchCatalog.build((1..300).map { row("s$it", "Series $it", it.toLong()) }, builder)
        check(catalog.search("").size == 300)
        check(catalog.search("").first().id == "s300" && catalog.search("").last().id == "s1")
        check(catalog.search("Series 1").any { it.id == "s1" })
    }
    @Test fun emptyLibraryAllowsOnlyNonblankCreation() {
        val catalog = build()
        check(catalog.search("").isEmpty() && catalog.search("Fate").isEmpty())
        check(catalog.canCreate("Fate") && !catalog.canCreate(" "))
    }
    @Test fun indexingAndSearchingRespectCancellation() {
        val rows = (1..50).map { row("s$it") }
        var calls = 0
        val indexFailure = runCatching { SeriesSearchCatalog.build(rows, builder) {
            if (++calls == 10) throw CancellationException("index")
        } }.exceptionOrNull()
        check(indexFailure is CancellationException)
        val catalog = SeriesSearchCatalog.build(rows, builder)
        calls = 0
        val searchFailure = runCatching { catalog.search("s") {
            if (++calls == 10) throw CancellationException("search")
        } }.exceptionOrNull()
        check(searchFailure is CancellationException)
    }
}
