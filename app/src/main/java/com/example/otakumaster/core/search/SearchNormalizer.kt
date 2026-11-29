package com.example.otakumaster.core.search

import java.text.Normalizer
import java.util.Locale
import java.util.regex.Pattern

/** 仅生成检索派生文本，不改写原标题或搜索框原始输入。 */
object SearchNormalizer {
    private val grapheme = Pattern.compile("\\X")

    fun normalize(raw: String): String = mapped(raw).text

    internal fun mapped(raw: String, checkCancelled: () -> Unit = {}): MappedSearchText {
        val out = MappedTextBuilder(raw.length)
        val matcher = grapheme.matcher(raw)
        var pendingStart = -1
        var pendingEnd = -1
        var seen = false
        var clusters = 0
        while (matcher.find()) {
            if (clusters++ % 64 == 0) checkCancelled()
            val start = matcher.start()
            val end = matcher.end()
            val normalized = Normalizer.normalize(matcher.group(), Normalizer.Form.NFKC)
                .lowercase(Locale.ROOT)
            var i = 0
            while (i < normalized.length) {
                val cp = normalized.codePointAt(i)
                i += Character.charCount(cp)
                if (isSearchSpace(cp)) {
                    if (seen) {
                        if (pendingStart < 0) pendingStart = start
                        pendingEnd = end
                    }
                } else {
                    if (pendingStart >= 0) {
                        out.append(" ", pendingStart, pendingEnd)
                        pendingStart = -1
                    }
                    out.append(punctuation(cp), start, end)
                    seen = true
                }
            }
        }
        return out.build()
    }

    internal fun compact(text: MappedSearchText, checkCancelled: () -> Unit): MappedSearchText {
        // 无分隔符时直接共享映射数组，避免为纯中文标题常驻两份相同索引。
        if (text.text.allCodePoints { !isSearchSpace(it) && !isSearchPunctuation(it) }) return text
        val out = MappedTextBuilder(text.text.length)
        var i = 0
        var count = 0
        while (i < text.text.length) {
            if (count++ % 64 == 0) checkCancelled()
            val cp = text.text.codePointAt(i)
            val end = i + Character.charCount(cp)
            // 仅省略分隔空白与标点；数学符号、Emoji 等保留，避免跨越无关符号。
            if (!isSearchSpace(cp) && !isSearchPunctuation(cp)) {
                out.append(text.text.substring(i, end), text.sourceStart(i), text.sourceEnd(end - 1))
            }
            i = end
        }
        return out.build()
    }

    private fun punctuation(cp: Int): String = when (cp) {
        0x3002 -> "." // 。
        0x3001 -> "," // 、
        0x3010, 0x3014 -> "[" // 【 〔
        0x3011, 0x3015 -> "]" // 】 〕
        0x300C, 0x300D, 0x300E, 0x300F, 0x201C, 0x201D, 0x201E -> "\""
        0x2018, 0x2019, 0x201A -> "'"
        0x2010, 0x2011, 0x2012, 0x2013, 0x2014, 0x2212 -> "-"
        0x301C -> "~"
        else -> String(Character.toChars(cp))
    }
}

internal fun isSearchSpace(cp: Int): Boolean = Character.isWhitespace(cp) || Character.isSpaceChar(cp)
internal fun isSearchMark(cp: Int): Boolean = when (Character.getType(cp)) {
    Character.NON_SPACING_MARK.toInt(), Character.COMBINING_SPACING_MARK.toInt(),
    Character.ENCLOSING_MARK.toInt() -> true
    else -> false
}
internal fun isSearchWord(cp: Int): Boolean = Character.isLetterOrDigit(cp) || isSearchMark(cp)
internal fun isSearchPunctuation(cp: Int): Boolean = when (Character.getType(cp)) {
    Character.CONNECTOR_PUNCTUATION.toInt(), Character.DASH_PUNCTUATION.toInt(),
    Character.START_PUNCTUATION.toInt(), Character.END_PUNCTUATION.toInt(),
    Character.INITIAL_QUOTE_PUNCTUATION.toInt(), Character.FINAL_QUOTE_PUNCTUATION.toInt(),
    Character.OTHER_PUNCTUATION.toInt() -> true
    else -> false
}
internal fun String.allCodePoints(predicate: (Int) -> Boolean): Boolean {
    var i = 0
    while (i < length) {
        val cp = codePointAt(i)
        if (!predicate(cp)) return false
        i += Character.charCount(cp)
    }
    return true
}

/** 音译专用：保留汉字及其他文字，仅对拉丁音节去声调；ü/nǚ/u: 归一为 v/nv/v。 */
internal fun canonicalPhoneticText(text: String): String {
    val nfd = Normalizer.normalize(text.replace("u:", "v"), Normalizer.Form.NFD)
    val out = StringBuilder(nfd.length)
    var i = 0
    while (i < nfd.length) {
        val cp = nfd.codePointAt(i)
        i += Character.charCount(cp)
        if (Character.UnicodeScript.of(cp) == Character.UnicodeScript.LATIN && Character.isLetter(cp)) {
            var diaeresis = false
            while (i < nfd.length) {
                val mark = nfd.codePointAt(i)
                if (!isSearchMark(mark)) break
                if (mark == 0x0308) diaeresis = true
                i += Character.charCount(mark)
            }
            out.appendCodePoint(if (cp == 'u'.code && diaeresis) 'v'.code else cp)
        } else out.appendCodePoint(cp)
    }
    // 重新组合非拉丁文字，避免日文浊音等被拆成两个匹配单元。
    return Normalizer.normalize(out, Normalizer.Form.NFC)
}
