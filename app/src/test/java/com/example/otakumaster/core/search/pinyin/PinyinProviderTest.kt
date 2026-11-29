package com.example.otakumaster.core.search.pinyin

import com.example.otakumaster.core.search.SearchDocumentBuilder
import org.junit.Assert.*
import org.junit.Test

class PinyinProviderTest {
    @Test fun cacheNormalizesToneAndAddsAlternativeReadings() {
        val p = CachedPinyinProvider(PinyinProvider { listOf("zhòng", "ZHONG", "chóng") })
        assertEquals(listOf("zhong", "chong"), p.readingsOf('重'.code))
    }
    @Test fun unknownReadingNotUsedAsLatin() {
        val p = CachedPinyinProvider(PinyinProvider { listOf("龘", "", "?", "da2", "da da") })
        assertTrue(p.readingsOf('龘'.code).isEmpty())
    }
    @Test fun noConversionOfLatin() {
        var calls = 0
        val p = CachedPinyinProvider(PinyinProvider { calls++; listOf("a") })
        assertTrue(p.readingsOf('a'.code).isEmpty()); assertEquals(0, calls)
    }
    @Test fun emptyReadingIsCached() {
        var calls = 0
        val p = CachedPinyinProvider(PinyinProvider { calls++; emptyList() })
        repeat(5) { p.readingsOf('龘'.code) }; assertEquals(1, calls)
    }
    @Test fun repeatedTitlesReuseCharacterCache() {
        var calls = 0
        val b = SearchDocumentBuilder(PinyinProvider { calls++; listOf("xia") })
        b.build("夏夏夏"); b.build("夏日夏"); assertEquals(2, calls)
    }
    @Test fun boundedLruEvictsLeastRecentlyUsedCharacter() {
        val calls = mutableListOf<Int>()
        val p = CachedPinyinProvider(PinyinProvider { calls.add(it); listOf("a") }, maxEntries = 2)
        for (c in "夏日夏现日") p.readingsOf(c.code)
        assertEquals("夏日现日".map { it.code }, calls)
    }
    @Test fun umlautIsNotLostByToneRemoval() {
        val p = CachedPinyinProvider(PinyinProvider { listOf("nǚ", "nü", "nu:") })
        assertEquals(listOf("nv"), p.readingsOf('女'.code))
    }
    @Test fun supplementaryHanSentAsFullCodePoint() {
        val cp = 0x20000
        var seen = -1
        SearchDocumentBuilder(PinyinProvider { seen = it; listOf("he") }).build(String(Character.toChars(cp)))
        assertEquals(cp, seen)
    }
}
