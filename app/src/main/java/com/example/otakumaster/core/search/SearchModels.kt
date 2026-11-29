package com.example.otakumaster.core.search

/** 原始标题中的 UTF-16 半开区间，可直接用于 Compose AnnotatedString。 */
data class SearchRange(val start: Int, val endExclusive: Int) {
    init { require(start >= 0 && endExclusive > start) }
}

enum class SearchMatchType {
    Exact, Normalized, Compact, Pinyin, WordInitials, PinyinInitials, Mixed
}

/** R1：数字越小越相关；不依赖枚举 ordinal，避免新增类型时意外改变排序。 */
enum class SearchRelevance(val priority: Int) {
    Exact(0), Prefix(1), Substring(2), Compact(3), Pinyin(4),
    WordInitials(5), PinyinInitials(6), Mixed(7)
}

/** null 表示不匹配；空查询返回空高亮的成功结果。 */
data class AnimeSearchMatch(
    val matchTypes: Set<SearchMatchType>,
    val highlightRanges: List<SearchRange>,
    val relevance: SearchRelevance = SearchRelevance.Substring,
    // R2：同种匹配方式中，标题开头的有效命中优先；不以高亮的字符数推断相关度。
    val startsAtTitle: Boolean = false
) {
    /** 主匹配等级不变，次级区分标题开头和内部；数字越小越相关。 */
    val sortPriority: Int get() = relevance.priority * 2 + if (startsAtTitle) 0 else 1
}

/** 每次有效输入只编译一次；key 不包含用户输入的无意义大小写/空白差异。 */
class SearchQuery private constructor(
    val key: String,
    internal val terms: List<SearchTerm>
) {
    val isEmpty: Boolean get() = key.isEmpty()

    companion object {
        fun compile(raw: String): SearchQuery {
            val key = SearchNormalizer.normalize(raw)
            val terms = if (key.isEmpty()) emptyList() else key.split(' ').map { SearchTerm(it) }
            return SearchQuery(key, terms)
        }
    }
}

internal class SearchTerm(val text: String) {
    val wordOnly = text.allCodePoints(::isSearchWord)
    // 仅允许字词及拼音的 u: 别名走音译匹配；其他标点必须按字面匹配。
    val phonetic: String? = canonicalPhoneticText(text).takeIf {
        it.isNotEmpty() && it.allCodePoints(::isSearchWord) &&
            text.replace("u:", "v").allCodePoints(::isSearchWord)
    }
}

/** 标题文档与作品 ID 无关，同名作品可以共用；不保存原始实体及历史关键词。 */
class AnimeSearchDocument internal constructor(
    val originalTitle: String,
    internal val normalized: MappedSearchText,
    internal val compact: MappedSearchText,
    internal val tokens: List<SearchToken>
) {
    val normalizedTitle: String get() = normalized.text
    val compactTitle: String get() = compact.text
}

internal enum class TokenKind { Han, Latin, Other, Barrier }
internal data class SearchToken(
    val kind: TokenKind,
    val text: String,
    val start: Int,
    val end: Int,
    val readings: List<String> = emptyList()
) {
    // 拉丁首字母可能是非 BMP 字符，不按单个 Char 截断。
    val initial: String = text.substring(0, Character.charCount(text.codePointAt(0)))
}
