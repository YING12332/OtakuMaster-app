package com.example.otakumaster.core.search

import com.example.otakumaster.core.search.pinyin.PinyinProvider
import org.junit.Assert.*
import org.junit.Test

/** 固定读音仅用于算法测试；Android ICU 的真实覆盖率另由设备测试验证。 */
class SearchMatcherTest {
    private val readings = mapOf(
        '夏' to "xià", '日' to "rì", '重' to "zhòng", '现' to "xiàn",
        '爱' to "ài", '安' to "ān", '丽' to "lì", '丝' to "sī", '达' to "dá",
        '魔' to "mó", '法' to "fǎ", '少' to "shào", '女' to "nǚ", '小' to "xiǎo", '圆' to "yuán",
        '从' to "cóng", '零' to "líng", '开' to "kāi", '始' to "shǐ", '的' to "de",
        '命' to "mìng", '运' to "yùn", '之' to "zhī", '夜' to "yè",
        '葬' to "zàng", '送' to "sòng", '芙' to "fú", '莉' to "lì", '莲' to "lián"
    )
    private val builder = SearchDocumentBuilder(PinyinProvider { cp -> listOfNotNull(readings[cp.toChar()]) })
    private fun search(title: String, q: String) = SearchMatcher.match(builder.build(title), SearchQuery.compile(q))
    private fun hit(title: String, q: String, vararg highlights: String): AnimeSearchMatch {
        val result = requireNotNull(search(title, q)) { "未命中: $title / $q" }
        if (highlights.isNotEmpty()) assertEquals(highlights.toList(), result.highlightRanges.map { title.substring(it.start, it.endExclusive) })
        return result
    }
    private fun miss(title: String, q: String) = assertNull("不应命中: $title / $q", search(title, q))

    @Test fun blankIsOrdinaryBrowseNotHighlighted() {
        val r = hit("夏日重现", " \u3000 ")
        assertTrue(r.highlightRanges.isEmpty()); assertTrue(r.matchTypes.isEmpty())
    }
    @Test fun emptyTitleDoesNotMatchNonemptyQuery() { miss("", "a") }
    @Test fun directChineseSubstring() { hit("夏日重现", "重现", "重现") }
    @Test fun exactNormalizedTitle() { assertEquals(setOf(SearchMatchType.Exact), hit("Ｆａｔｅ", "fate", "Ｆａｔｅ").matchTypes) }
    @Test fun allLiteralMatchesHighlighted() { hit("Fate/stay night", "a", "a", "a") }
    @Test fun overlappingLiteralMatchesMerged() { hit("aaaa", "aaa", "aaaa") }
    @Test fun punctuationEquivalence() { hit("Re:从零开始", "Ｒｅ：从零", "Re:从零") }
    @Test fun bracketEquivalence() { hit("【我推的孩子】", "[我推的孩子]", "【我推的孩子】") }
    @Test fun literalPercent() { hit("世界100％", "%", "％"); miss("夏日重现", "%") }
    @Test fun literalUnderscore() { hit("a_b", "_", "_"); miss("ab", "_") }
    @Test fun symbolBearingQueryDoesNotBecomeLettersOnly() { hit("C++", "c++", "C++"); miss("C", "C++"); miss("C#", "C++") }
    @Test fun compactTitleDoesNotHighlightSlash() { hit("Fate/stay night", "fates", "Fate", "s") }
    @Test fun compactDoesNotCrossEmoji() { miss("Fate😀stay", "fatestay"); miss("Fate😀stay", "fs") }
    @Test fun englishInitialsPartial() { assertEquals(setOf(SearchMatchType.WordInitials), hit("Fate/stay night", "fs", "F", "s").matchTypes) }
    @Test fun englishInitialsMiddle() { hit("Fate/stay night", "sn", "s", "n") }
    @Test fun englishInitialsFullwidth() { hit("Fate/stay night", "ＦＳＮ", "F", "s", "n") }
    @Test fun englishInitialsDoNotSkipTokens() { miss("Fate/stay night", "fn") }
    @Test fun multipleKeywordsAllRequired() { hit("Fate/stay night", "fate night", "Fate", "night"); miss("Fate/stay night", "fate zero") }
    @Test fun multipleKeywordsOrderIndependent() { hit("Fate/stay night", "night fate", "Fate", "night") }
    @Test fun englishLiteralMayStartInsideWord() { hit("CLANNAD", "a", "A", "A") }
    @Test fun fullPinyin() { hit("夏日重现", "xiarichongxian", "夏日重现") }
    @Test fun alternateReadingFullPinyin() { hit("夏日重现", "xiarizhongxian", "夏日重现") }
    @Test fun pinyinWithSpaces() { hit("夏日重现", "xia ri chong xian", "夏日重现") }
    @Test fun pinyinCanStartAtLaterSyllable() { hit("夏日重现", "chongxian", "重现") }
    @Test fun incompleteLastSyllable() { hit("夏日重现", "xiar", "夏日") }
    @Test fun pinyinPartialSyllableAtBoundary() { hit("夏日重现", "xia", "夏", "现") }
    @Test fun singleARegression() { miss("夏日重现", "a"); miss("夏日重现", "Ａ") }
    @Test fun internalSyllableRegression() { for (q in listOf("ia", "hong", "ong", "ian", "ang")) miss("夏日重现", q) }
    @Test fun singleLetterAtRealSyllableStart() { hit("爱丽丝", "a", "爱"); hit("安达", "a", "安") }
    @Test fun initialsWithCommonPolyphone() { assertEquals(setOf(SearchMatchType.PinyinInitials), hit("夏日重现", "xrcx", "夏日重现").matchTypes) }
    @Test fun alternateInitials() { hit("夏日重现", "xrzx", "夏日重现") }
    @Test fun partialInitials() { hit("夏日重现", "cx", "重现"); hit("夏日重现", "xr", "夏日") }
    @Test fun pinyinInitialsDoNotSkip() { miss("夏日重现", "rcz"); miss("夏日重现", "xcx") }
    @Test fun mixedHanAndInitials() { hit("夏日重现", "夏日cx", "夏日重现"); hit("夏日重现", "xr重现", "夏日重现") }
    @Test fun mixedHanAndFullPinyin() { hit("夏日重现", "xiari重现", "夏日重现"); miss("夏日重现", "夏日hong") }
    @Test fun mixedEnglishHanInitials() { hit("Fate/Zero 命运之夜", "fzmyzy", "F", "Z", "命运之夜") }
    @Test fun mixedLatinAndPinyin() { hit("Re:从零开始", "reclks", "Re", "从零开始") }
    @Test fun mixedOrderMustBeContiguousWithoutSpaces() { miss("夏日重现", "夏cx"); hit("夏日重现", "夏 cx", "夏", "重现") }
    @Test fun pinyinUmlautAliases() { for (q in listOf("nv", "nü", "nu:", "nǚ")) hit("魔法少女小圆", q, "女") }
    @Test fun chinesePinyinInitialsLongerTitle() { hit("魔法少女小圆", "mfsnxy", "魔法少女小圆"); hit("葬送的芙莉莲", "zsdfll", "葬送的芙莉莲") }
    @Test fun originalJapaneseKanaRemainsSearchable() { hit("ぼっち・ざ・ろっく！", "ろっく", "ろっく"); miss("ぼっち", "bocchi") }
    @Test fun unknownHanStillSearchableAndDoesNotGetSkipped() { hit("夏龘日", "龘", "龘"); miss("夏龘日", "xr") }
    @Test fun normalizedExpansionHighlightOriginal() { hit("AﬃZ", "fi", "ﬃ") }
    @Test fun decomposedAccentHighlightWholeGrapheme() { hit("Cafe\u0301", "é", "e\u0301") }
    @Test fun supplementaryHanHighlightWholeCodePoint() { val han = String(Character.toChars(0x20000)); hit("X${han}Y", han, han) }
    @Test fun emojiZwjHighlightWholeGrapheme() { hit("A👩‍💻B", "💻", "👩‍💻") }
    @Test fun originalTitleUnchanged() { val title = "　ＦＡＴＥ！👩‍💻 "; assertEquals(title, builder.build(title).originalTitle) }
    @Test fun longPolyphonicTitleDoesNotRequireCombinations() {
        val doc = builder.build("重".repeat(450))
        assertNotNull(SearchMatcher.match(doc, SearchQuery.compile("cz".repeat(225))))
        assertNull(SearchMatcher.match(doc, SearchQuery.compile("c".repeat(451))))
    }
    @Test fun cancelCheckpointStopsLongMatch() {
        val doc = builder.build("重".repeat(450))
        var checks = 0
        try {
            SearchMatcher.match(doc, SearchQuery.compile("cz".repeat(225))) { if (++checks >= 3) throw InterruptedException("test") }
            fail("取消异常必须传播")
        } catch (_: InterruptedException) { assertEquals(3, checks) }
    }
    @Test fun sameDocumentCanBeSearchedRepeatedly() {
        val doc = builder.build("夏日重现")
        val before = SearchMatcher.match(doc, SearchQuery.compile("xrcx"))
        assertNull(SearchMatcher.match(doc, SearchQuery.compile("a")))
        assertEquals(before, SearchMatcher.match(doc, SearchQuery.compile("xrcx")))
    }
}
