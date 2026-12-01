package com.example.otakumaster.ui.screens.add

import com.example.otakumaster.core.search.SearchDocumentBuilder
import com.example.otakumaster.core.search.pinyin.PinyinProvider
import org.junit.Test
import java.util.concurrent.CancellationException

class AnimeTagCatalogTest {
    private val readings = mapOf('奇' to "qi", '幻' to "huan", '科' to "ke", '异' to "yi", '世' to "shi", '界' to "jie",
        '热' to "re", '血' to "xue", '日' to "ri", '常' to "chang", '青' to "qing", '春' to "chun", '冒' to "mao", '险' to "xian")
    private fun build(rows: List<List<String>>) = AnimeTagCatalog.build(rows,
        SearchDocumentBuilder(PinyinProvider { cp -> readings[cp.toChar()]?.let { listOf(it) }.orEmpty() }))

    @Test fun countsOnePerAnimeAndKeepsExactHistoricalIdentity() {
        val counts = countAnimeTags(listOf(listOf("奇幻", "奇幻", " ", "Sci-Fi", " sci-fi "), listOf("奇幻", "sci-fi")))
        check(counts == mapOf("奇幻" to 2, "Sci-Fi" to 1, " sci-fi " to 1, "sci-fi" to 1))
    }
    @Test fun emptyAndSmallLibraryTopUpOnlyToTen() {
        check(build(emptyList()).search("").names.toSet() == starterAnimeTags.toSet())
        val small = listOf("奇幻", "治愈", "日常", "异世界")
        val result = build(listOf(small)).search("").names
        check(result.size == 10 && result.distinct().size == 10 && result.take(4).toSet() == small.toSet())
        check(result.toSet() == (small + listOf("青春", "热血", "恋爱", "搞笑", "悬疑", "催泪")).toSet())
    }
    @Test fun tenAndAboveNeverInjectPresets() {
        for (size in listOf(10, 15)) {
            val tags = (1..size).map { "tag$it" }
            check(build(listOf(tags)).search("").names.toSet() == tags.toSet())
        }
    }
    @Test fun topThirtyAreByFrequencyNotAlphabetOrInsertionOrder() {
        val tags = (1..40).map { "tag%02d".format(it) }
        val rows = tags.flatMapIndexed { index, tag -> List(index + 1) { listOf(tag, tag) } }
        val catalog = build(rows.reversed())
        val result = catalog.search("")
        check(result.names == tags.reversed().take(30) && result.hasMore)
        check(catalog.search("tag01").names == listOf("tag01"))
        check(catalog.search("tag").names == result.names)
    }
    @Test fun tieOrderReusesHomeNameKeysAndIsStable() {
        val tags = listOf("奇幻", "QH", "qh", "AIR", "Z", "日常", "tag1", "tag2", "tag3", "tag4")
        val a = build(listOf(tags)).search("").names
        val b = build(listOf(tags.reversed())).search("").names
        check(a == b && a.indexOf("QH") < a.indexOf("qh") && a.indexOf("qh") < a.indexOf("奇幻"))
    }
    @Test fun searchUsesFullSyllablesInitialsAndCaseInsensitiveLiteral() {
        val catalog = build(listOf(listOf("奇幻", "科幻", "异世界", "Sci-Fi")))
        check(catalog.search("qh").names == listOf("奇幻"))
        check(catalog.search("qihuan").names == listOf("奇幻"))
        check(catalog.search("huan").names.toSet() == setOf("奇幻", "科幻"))
        check(catalog.search("ysj").names == listOf("异世界"))
        check(catalog.search("FI").names == listOf("Sci-Fi"))
        check(catalog.search("qih").names.isEmpty() && catalog.search("q").names.isEmpty())
    }
    @Test fun exactIdentityIsSeparateFromSearchAndAddIsTrimmed() {
        val catalog = build(listOf(listOf("Sci-Fi", "sci-fi")))
        check(catalog.search("SCI-FI").names.toSet() == setOf("Sci-Fi", "sci-fi"))
        var selection = TagSelection(emptyList(), emptyList()).add(" Sci-Fi ", catalog)
        check(selection.selected == listOf("Sci-Fi") && selection.sessionTags.isEmpty())
        check(selection.add("Sci-Fi", catalog) == selection && selection.add("  ", catalog) == selection)
        selection = selection.add("sci-fi", catalog)
        check(selection.selected == listOf("Sci-Fi", "sci-fi"))
    }
    @Test fun sessionTagsRemainSearchableAfterRemovalButNeverChangeBase() {
        val base = build(listOf((1..40).map { "existing$it" }))
        val selected = TagSelection(listOf("旧标签"), listOf("旧标签"))
        val added = selected.add(" 公路片 ", base).remove("公路片").remove("旧标签")
        check(added.selected.isEmpty())
        val session = base.withSessionTags(added.sessionTags)
        check(session.search("公路片").names == listOf("公路片"))
        check(session.search("旧标签").names == listOf("旧标签"))
        check(!base.contains("公路片") && base.search("") == session.search(""))
    }
    @Test fun togglingDoesNotReorderAndSelectedCountIsNotLimited() {
        val tags = (1..40).map { "tag$it" }
        val catalog = build(listOf(tags))
        val initial = TagSelection(tags, tags)
        val selection = initial.toggle("tag1").toggle("tag1")
        check(selection.selected.size == 40 && selection.sessionTags == tags)
        check(catalog.search("").names.size == 30)
        check(catalog.search("") == catalog.withSessionTags(selection.sessionTags).search(""))
    }
    @Test fun cancellationIsCooperativeDuringScanAndBuild() {
        var interrupted = false
        val catalog = build(listOf((1..100).map { "tag$it" }))
        try { catalog.search("notfound") { throw CancellationException() } } catch (_: CancellationException) { interrupted = true }
        check(interrupted)
        interrupted = false
        try { countAnimeTags(listOf(listOf("a"))) { throw CancellationException() } } catch (_: CancellationException) { interrupted = true }
        check(interrupted)
    }
}
