package com.example.otakumaster.core.search

import com.example.otakumaster.core.search.pinyin.CachedPinyinProvider
import com.example.otakumaster.core.search.pinyin.PinyinProvider

/** 脱离 UI 的标题预处理；调用方在 Default 后台线程执行，并负责标题级缓存。 */
class SearchDocumentBuilder(provider: PinyinProvider, characterCacheSize: Int = 8192) {
    private val cachedProvider = CachedPinyinProvider(provider, characterCacheSize)

    fun build(title: String, checkCancelled: () -> Unit = {}): AnimeSearchDocument {
        checkCancelled()
        val normalized = SearchNormalizer.mapped(title, checkCancelled)
        val compact = SearchNormalizer.compact(normalized, checkCancelled)
        val tokens = SearchTokenizer.tokenize(normalized.text, cachedProvider, checkCancelled)
        checkCancelled()
        return AnimeSearchDocument(title, normalized, compact, tokens)
    }
}
