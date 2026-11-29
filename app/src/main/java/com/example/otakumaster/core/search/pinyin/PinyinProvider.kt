package com.example.otakumaster.core.search.pinyin

import com.example.otakumaster.core.search.SearchNormalizer
import com.example.otakumaster.core.search.canonicalPhoneticText

/** 允许 JVM 测试使用固定读音；正式实现使用 Android ICU。 */
fun interface PinyinProvider {
    fun readingsOf(codePoint: Int): List<String>
}

/** 字符级 LRU，有界、可跨后台请求复用；空读音也缓存。 */
class CachedPinyinProvider(
    private val delegate: PinyinProvider,
    private val maxEntries: Int = 8192
) : PinyinProvider {
    init { require(maxEntries > 0) }
    private val cache = object : LinkedHashMap<Int, List<String>>(16, .75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Int, List<String>>?): Boolean = size > maxEntries
    }

    @Synchronized
    override fun readingsOf(codePoint: Int): List<String> {
        if (Character.UnicodeScript.of(codePoint) != Character.UnicodeScript.HAN) return emptyList()
        return cache.getOrPut(codePoint) {
            (delegate.readingsOf(codePoint) + PolyphonicReadings.of(codePoint))
                .map { canonicalPhoneticText(SearchNormalizer.normalize(it)) }
                .filter { it.isNotEmpty() && it.all { c -> c in 'a'..'z' } }
                .distinct()
        }
    }
}
