package com.example.otakumaster.core.search

import org.junit.Assert.*
import org.junit.Test

class SearchNormalizerTest {
    @Test fun emptyAndWhitespaceNormalizeToEmpty() {
        assertEquals("", SearchNormalizer.normalize(" \t\n\u3000\u00a0"))
        assertTrue(SearchQuery.compile(" \u3000").isEmpty)
    }
    @Test fun fullwidthLatinDigitsAndSlash() {
        assertEquals("fate/stay 86", SearchNormalizer.normalize("Ｆａｔｅ／ＳＴＡＹ　８６"))
    }
    @Test fun punctuationEquivalence() {
        assertEquals("[我推的孩子],\"轻音少女!\".re:0;86-", SearchNormalizer.normalize("【我推的孩子】、“轻音少女！”。Ｒｅ：０；８６—"))
    }
    @Test fun normalizedKeywordDeduplicationKey() {
        val keys = listOf("Fate", "FATE", "Ｆａｔｅ", "  fate ").map { SearchQuery.compile(it).key }
        assertEquals(listOf("fate"), keys.distinct())
    }
    @Test fun internalWhitespaceCollapsesButDoesNotDisappear() {
        assertEquals("fate night", SearchQuery.compile("  FATE\t\n NIGHT\u3000").key)
    }
    @Test fun literalSymbolsAreNotBlank() {
        for (symbol in listOf("%", "_", "!", "#", "+", "😀")) assertFalse(SearchQuery.compile(symbol).isEmpty)
    }
    @Test fun canonicalCombiningAccent() {
        assertEquals("café", SearchNormalizer.normalize("CAFE\u0301"))
    }
    @Test fun compatibilityExpansionMapsToOneOriginalCharacter() {
        val m = SearchNormalizer.mapped("AﬃZ")
        assertEquals("affiz", m.text)
        val ranges = mutableListOf<SearchRange>()
        m.appendRanges(2, 4, ranges)
        assertEquals(listOf(SearchRange(1, 2)), ranges)
    }
    @Test fun whitespaceMapsToEntireOriginalRun() {
        val m = SearchNormalizer.mapped("a \t b")
        val ranges = mutableListOf<SearchRange>()
        m.appendRanges(1, 2, ranges)
        assertEquals(listOf(SearchRange(1, 4)), ranges)
    }
    @Test fun compactSeparatorsRetainDisjointSourceRanges() {
        val m = SearchNormalizer.compact(SearchNormalizer.mapped("Fate/stay")) {}
        assertEquals("fatestay", m.text)
        val ranges = mutableListOf<SearchRange>()
        m.appendRanges(0, m.text.length, ranges)
        assertEquals(listOf(SearchRange(0, 4), SearchRange(5, 9)), ranges)
    }
    @Test fun japaneseOriginalNotConvertedToChinese() {
        assertEquals("軽音少女!", SearchNormalizer.normalize("軽音少女！"))
    }
    @Test fun phoneticUmlautAndToneAliases() {
        for (q in listOf("nǚ", "nü", "nu:", "nv")) assertEquals("nv", canonicalPhoneticText(q))
        assertEquals("夏日chongxian", canonicalPhoneticText("夏日chóngxiàn"))
    }
    @Test fun symbolBarrierRetainedInCompactText() {
        val m = SearchNormalizer.compact(SearchNormalizer.mapped("C++ / 😀")) {}
        assertEquals("c++😀", m.text)
    }
}
