package com.example.otakumaster.core.search

/** C3/C4：纯匹配引擎。只决定命中与高亮，不改变用户排序或写入数据。
 * R1：同时返回相关度，由首页结果组织层负责排序；本层不排列作品。
 */
object SearchMatcher {
    fun match(document: AnimeSearchDocument, query: SearchQuery,
              checkCancelled: () -> Unit = {}): AnimeSearchMatch? {
        checkCancelled()
        if (query.isEmpty) return AnimeSearchMatch(emptySet(), emptyList())
        direct(document.normalized, query.key, checkCancelled)?.let {
            val kind = if (document.normalized.text == query.key) SearchMatchType.Exact else SearchMatchType.Normalized
            return AnimeSearchMatch(setOf(kind), it, literalRelevance(document.normalized.text, query.key),
                startsAtTitle = document.normalized.text.startsWith(query.key))
        }
        val ranges = ArrayList<SearchRange>()
        val types = linkedSetOf<SearchMatchType>()
        // 整体未连续命中时，AND 查询至少为内部匹配；以最弱关键词的等级为准。
        var relevance = SearchRelevance.Substring
        for (term in query.terms) {
            checkCancelled()
            val matched = matchTerm(document, term, checkCancelled) ?: return null
            // R2：单关键词保留实际命中起点。无序 AND 仍不伪造整体前缀。
            if (query.terms.size == 1) return matched
            ranges.addAll(matched.highlightRanges)
            types.addAll(matched.matchTypes)
            if (matched.relevance.priority > relevance.priority) relevance = matched.relevance
        }
        checkCancelled()
        return AnimeSearchMatch(types, SearchHighlightMapper.merge(ranges), relevance)
    }

    private fun literalRelevance(title: String, term: String): SearchRelevance = when {
        title == term -> SearchRelevance.Exact
        title.startsWith(term) -> SearchRelevance.Prefix
        else -> SearchRelevance.Substring
    }

    private fun matchTerm(doc: AnimeSearchDocument, term: SearchTerm, checkCancelled: () -> Unit): AnimeSearchMatch? {
        direct(doc.normalized, term.text, checkCancelled)?.let {
            return AnimeSearchMatch(setOf(SearchMatchType.Normalized), it,
                literalRelevance(doc.normalized.text, term.text),
                startsAtTitle = doc.normalized.text.startsWith(term.text))
        }
        val phonetic = term.phonetic
        // R1：单个英文字母仅走原文。逐 AND 关键词应用，不能用空格绕过。
        if (phonetic != null && phonetic.length == 1 && phonetic[0] in 'a'..'z') return null
        if (term.wordOnly) direct(doc.compact, term.text, checkCancelled)?.let {
            return AnimeSearchMatch(setOf(SearchMatchType.Compact), it, SearchRelevance.Compact,
                startsAtTitle = doc.compact.text.startsWith(term.text) &&
                    doc.compact.sourceStart(0) == doc.normalized.sourceStart(0))
        }
        if (phonetic == null) return null
        val ascii = phonetic.all { it in 'a'..'z' || it in '0'..'9' }
        if (ascii) {
            paths(doc, phonetic, Mode.Full, checkCancelled)?.let { return it }
            paths(doc, phonetic, Mode.WordInitial, checkCancelled)?.let { return it }
            paths(doc, phonetic, Mode.PinyinInitial, checkCancelled)?.let { return it }
        }
        // R1：同一个无空格关键词中的汉字音译只使用全拼或首字母之一。
        // 否则 xiar 会被误解释为 xia+r，而不是完整拼音/连续首字母。
        // 纯 ASCII 查询、标题没有可匹配的拉丁/数字 token 时，混合模式不会增加命中。
        if (ascii) {
            val hasDigits = phonetic.any { it in '0'..'9' }
            if (doc.tokens.none {
                    checkCancelled()
                    it.kind == TokenKind.Latin &&
                        (it.initial[0] in 'a'..'z' || (hasDigits && it.initial[0] in '0'..'9'))
                }) return null
        }
        paths(doc, phonetic, Mode.MixedFull, checkCancelled)?.let { return it }
        return paths(doc, phonetic, Mode.MixedInitial, checkCancelled)
    }

    private fun direct(mapped: MappedSearchText, term: String, checkCancelled: () -> Unit): List<SearchRange>? {
        if (term.isEmpty()) return null
        var start = mapped.text.indexOf(term)
        if (start < 0) return null
        val out = ArrayList<SearchRange>()
        var end = start + term.length
        var from = start + 1
        var iterations = 0
        // 重叠的原文匹配也全部高亮，但先合并标准化区间，避免重复分配。
        while (true) {
            if (iterations++ % 64 == 0) checkCancelled()
            val next = mapped.text.indexOf(term, from)
            if (next < 0) break
            if (next <= end) end = maxOf(end, next + term.length)
            else {
                mapped.appendRanges(start, end, out)
                start = next
                end = next + term.length
            }
            from = next + 1
        }
        mapped.appendRanges(start, end, out)
        return SearchHighlightMapper.merge(out)
    }

    private enum class Mode(val type: SearchMatchType, val relevance: SearchRelevance) {
        Full(SearchMatchType.Pinyin, SearchRelevance.Pinyin),
        WordInitial(SearchMatchType.WordInitials, SearchRelevance.WordInitials),
        PinyinInitial(SearchMatchType.PinyinInitials, SearchRelevance.PinyinInitials),
        MixedFull(SearchMatchType.Mixed, SearchRelevance.Mixed),
        MixedInitial(SearchMatchType.Mixed, SearchRelevance.Mixed)
    }
    private data class Step(val previous: Step?, val start: Int, val end: Int)
    private data class Option(val text: String, val wholeToken: Boolean)

    private fun choices(token: SearchToken, mode: Mode): List<Option> = when (token.kind) {
        TokenKind.Han -> when (mode) {
            Mode.Full -> token.readings.map { Option(it, true) }
            Mode.PinyinInitial -> token.readings.map { Option(it.take(1), true) }.distinct()
            Mode.MixedFull -> buildList {
                add(Option(token.text, true))
                token.readings.forEach { add(Option(it, true)) }
            }.distinct()
            Mode.MixedInitial -> buildList {
                add(Option(token.text, true))
                token.readings.forEach { add(Option(it.take(1), true)) }
            }.distinct()
            Mode.WordInitial -> emptyList()
        }
        TokenKind.Latin -> when (mode) {
            Mode.WordInitial -> listOf(Option(token.initial, false))
            Mode.MixedFull, Mode.MixedInitial -> listOf(Option(token.text, false), Option(token.initial, false)).distinct()
            else -> emptyList()
        }
        TokenKind.Other -> if (mode == Mode.MixedFull || mode == Mode.MixedInitial)
            listOf(Option(token.text, false)) else emptyList()
        TokenKind.Barrier -> emptyList()
    }

    /**
     * 有限状态连续路径：状态 = 已消费的查询长度。同一 token/长度只保留一条路径。
     * 每个新起点只能从 token 的开头开始；绝不允许 xia 的内部 a/ia 作为起点。
     * 中间 token 必须完整消费，末尾允许尚未输入完整的音节/单词。（C 阶段旧规则）
     * R1 修订：汉字拼音在起止位置均要求完整音节；非汉字文字仍保留原有末尾前缀规则。
     * 多音字候选不做笛卡尔积，不使用递归；每个优先级收集非重叠命中。
     */
    private fun paths(doc: AnimeSearchDocument, query: String, mode: Mode,
                      checkCancelled: () -> Unit): AnimeSearchMatch? {
        if (query.isEmpty()) return null
        var active = LinkedHashMap<Int, Step>()
        var next = LinkedHashMap<Int, Step>()
        val ranges = ArrayList<SearchRange>()
        val types = linkedSetOf<SearchMatchType>()
        var operations = 0
        var startsAtTitle = false
        for (token in doc.tokens) {
            if (operations++ % 64 == 0) checkCancelled()
            val options = choices(token, mode)
            var completed: Step? = null
            fun advance(pos: Int, previous: Step?) {
                for (option in options) {
                    if (operations++ % 64 == 0) checkCancelled()
                    val n = minOf(option.text.length, query.length - pos)
                    // 匹配必须从 option[0] 开始；这正是 B V1 的拼音内部误命中修复点。
                    if (n <= 0 || !query.regionMatches(pos, option.text, 0, n)) continue
                    if (option.wholeToken && n != option.text.length) continue
                    val newPos = pos + n
                    if (newPos < query.length && next.containsKey(newPos)) continue
                    val step = Step(previous, token.start,
                        if (option.wholeToken) token.end else token.start + n)
                    if (newPos == query.length) {
                        completed = step
                        return
                    }
                    // 尚有剩余查询时，此 option 已完整消费，才能进入下一个连续 token。
                    next[newPos] = step
                }
            }
            // 先延续已开始的路径，再尝试当前 token 作为新起点，保证结果稳定。
            for ((pos, step) in active) {
                advance(pos, step)
                if (completed != null) break
            }
            if (completed == null) advance(0, null)
            if (completed != null) {
                var step = completed
                while (step != null) {
                    // 仅以本匹配等级实际完成的路径判断，不混入其他较弱匹配的起点。
                    if (step.start == 0) startsAtTitle = true
                    doc.normalized.appendRanges(step.start, step.end, ranges)
                    step = step.previous
                }
                types.add(mode.type)
                // 下一非重叠路径从后续 token 开始。
                active.clear()
                next.clear()
            } else {
                val previous = active
                active = next
                next = previous
                next.clear()
            }
        }
        return if (ranges.isEmpty()) null else AnimeSearchMatch(types, SearchHighlightMapper.merge(ranges),
            mode.relevance, startsAtTitle = startsAtTitle)
    }
}
