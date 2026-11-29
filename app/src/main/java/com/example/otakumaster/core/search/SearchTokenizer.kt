package com.example.otakumaster.core.search

import com.example.otakumaster.core.search.pinyin.PinyinProvider

/** 汉字逐字、拉丁字词连续成组；标点分词，非文字符号作为不可跨越的边界。 */
internal object SearchTokenizer {
    fun tokenize(text: String, provider: PinyinProvider, checkCancelled: () -> Unit): List<SearchToken> {
        val tokens = ArrayList<SearchToken>()
        var i = 0
        var iterations = 0
        while (i < text.length) {
            if (iterations++ % 64 == 0) checkCancelled()
            val start = i
            val cp = text.codePointAt(i)
            i += Character.charCount(cp)
            if (isSearchSpace(cp) || isSearchPunctuation(cp)) continue
            val kind = kindOf(cp)
            while (i < text.length) {
                if (iterations++ % 64 == 0) checkCancelled()
                val next = text.codePointAt(i)
                if (!isSearchMark(next) && (kind == TokenKind.Han || kind == TokenKind.Barrier ||
                        isSearchSpace(next) || isSearchPunctuation(next) || kindOf(next) != kind)) break
                i += Character.charCount(next)
            }
            tokens.add(SearchToken(kind, text.substring(start, i), start, i,
                if (kind == TokenKind.Han) provider.readingsOf(cp) else emptyList()))
        }
        return tokens
    }

    private fun kindOf(cp: Int): TokenKind = when {
        Character.UnicodeScript.of(cp) == Character.UnicodeScript.HAN -> TokenKind.Han
        Character.isDigit(cp) || Character.UnicodeScript.of(cp) == Character.UnicodeScript.LATIN -> TokenKind.Latin
        isSearchWord(cp) -> TokenKind.Other
        else -> TokenKind.Barrier
    }
}
