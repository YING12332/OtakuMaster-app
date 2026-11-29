package com.example.otakumaster.ui.screens.home

import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.otakumaster.core.search.SearchDocumentBuilder
import com.example.otakumaster.core.search.SearchMatcher
import com.example.otakumaster.core.search.SearchQuery
import com.example.otakumaster.core.search.pinyin.AndroidIcuPinyinProvider
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** 真实 Android ICU 专项；不启动 Activity、不读取用户数据库。 */
@RunWith(AndroidJUnit4::class)
class HomeSearchCoreIcuTest {
    private val builder = SearchDocumentBuilder(AndroidIcuPinyinProvider())

    @Test fun summerTimeRenderingSupportsRequiredReadingsAndBoundaries() {
        val doc = builder.build("夏日重现")
        for (q in listOf("xrcx", "xiarichongxian", "cx", "xrzx", "夏日cx", "xiari")) {
            assertNotNull(q, SearchMatcher.match(doc, SearchQuery.compile(q)))
        }
        for (q in listOf("a", "ia", "hong", "ian", "xiar", "xi")) assertNull(q, SearchMatcher.match(doc, SearchQuery.compile(q)))
    }
    @Test fun actualIcuToneAndUmlautConversion() {
        val doc = builder.build("魔法少女小圆")
        assertNotNull(SearchMatcher.match(doc, SearchQuery.compile("mfsnxy")))
        for (q in listOf("nv", "nü", "nu:", "nǚ")) {
            val r = requireNotNull(SearchMatcher.match(doc, SearchQuery.compile(q)))
            assertEquals(listOf("女"), r.highlightRanges.map { doc.originalTitle.substring(it.start, it.endExclusive) })
        }
    }
    @Test fun actualIcuSingleLetterIsLiteralOnlyAndUnknownHanRemainsLiteral() {
        val doc = builder.build("爱丽丝")
        assertNull(SearchMatcher.match(doc, SearchQuery.compile("a")))
        val hit = requireNotNull(SearchMatcher.match(doc, SearchQuery.compile("ai")))
        assertEquals(listOf("爱"), hit.highlightRanges.map { doc.originalTitle.substring(it.start, it.endExclusive) })
        val supplementary = String(Character.toChars(0x20000))
        assertNotNull(SearchMatcher.match(builder.build(supplementary), SearchQuery.compile(supplementary)))
    }
    @Test fun actualAndroidGraphemeAndEnglishInitialMapping() {
        val title = "A👩‍💻B"
        val match = requireNotNull(SearchMatcher.match(builder.build(title), SearchQuery.compile("💻")))
        assertEquals(listOf("👩‍💻"), match.highlightRanges.map { title.substring(it.start, it.endExclusive) })
        val fate = "Fate/stay night"
        val fs = requireNotNull(SearchMatcher.match(builder.build(fate), SearchQuery.compile("fs")))
        assertEquals(listOf("F", "s"), fs.highlightRanges.map { fate.substring(it.start, it.endExclusive) })
    }
    @Test fun actualIcuRequiresCompletePinyinAndPrefersFullSyllables() {
        for (title in listOf("小林家的龙女仆", "想哭的我", "香", "现")) {
            assertNull(title, SearchMatcher.match(builder.build(title), SearchQuery.compile("xia")))
        }
        val doc = builder.build("夏日重现")
        val hit = requireNotNull(SearchMatcher.match(doc, SearchQuery.compile("xia")))
        assertEquals(listOf("夏"), hit.highlightRanges.map { doc.originalTitle.substring(it.start, it.endExclusive) })
        assertNull(SearchMatcher.match(builder.build("小林"), SearchQuery.compile("xia林")))
        assertNotNull(SearchMatcher.match(builder.build("小林"), SearchQuery.compile("xiao林")))
    }
    @Test fun actualIcuPinyinPrefixHasHigherPriorityThanInternal() {
        val query = SearchQuery.compile("xia")
        val prefix = requireNotNull(SearchMatcher.match(builder.build("夏日重现"), query))
        val internal = requireNotNull(SearchMatcher.match(builder.build("灼眼的夏娜"), query))
        assertEquals(prefix.relevance, internal.relevance)
        assertTrue(prefix.startsAtTitle)
        assertFalse(internal.startsAtTitle)
        assertTrue(prefix.sortPriority < internal.sortPriority)
        assertEquals(listOf("夏"), internal.highlightRanges.map { "灼眼的夏娜".substring(it.start, it.endExclusive) })
    }
}
