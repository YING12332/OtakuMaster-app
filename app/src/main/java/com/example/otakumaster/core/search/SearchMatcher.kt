package com.example.otakumaster.core.search

/** C3/C4：纯匹配引擎。只决定命中与高亮，不改变用户排序或写入数据。 */
object SearchMatcher {
    fun match(document: AnimeSearchDocument, query: SearchQuery,
              checkCancelled: () -> Unit = {}): AnimeSearchMatch? {
        checkCancelled()
        if (query.isEmpty) return AnimeSearchMatch(emptySet(), emptyList())
        direct(document.normalized, query.key, checkCancelled)?.let {
            val kind = if (document.normalized.text == query.key) SearchMatchType.Exact else SearchMatchType.Normalized
            return AnimeSearchMatch(setOf(kind), it)
        }
        val ranges = ArrayList<SearchRange>()
        val types = linkedSetOf<SearchMatchType>()
        for (term in query.terms) {
            checkCancelled()
            val matched = matchTerm(document, term, checkCancelled) ?: return null
            ranges.addAll(matched.highlightRanges)
            types.addAll(matched.matchTypes)
        }
        checkCancelled()
        return AnimeSearchMatch(types, SearchHighlightMapper.merge(ranges))
    }

    private fun matchTerm(doc: AnimeSearchDocument, term: SearchTerm, checkCancelled: () -> Unit): AnimeSearchMatch? {
        direct(doc.normalized, term.text, checkCancelled)?.let {
            return AnimeSearchMatch(setOf(SearchMatchType.Normalized), it)
        }
        if (term.wordOnly) direct(doc.compact, term.text, checkCancelled)?.let {
            return AnimeSearchMatch(setOf(SearchMatchType.Compact), it)
        }
        val phonetic = term.phonetic ?: return null
        if (phonetic.all { it in 'a'..'z' || it in '0'..'9' }) {
            paths(doc, phonetic, Mode.Full, checkCancelled)?.let { return it }
            paths(doc, phonetic, Mode.Initial, checkCancelled)?.let { return it }
        }
        return paths(doc, phonetic, Mode.Mixed, checkCancelled)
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

    private enum class Mode { Full, Initial, Mixed }
    private data class Step(val previous: Step?, val start: Int, val end: Int, val han: Boolean)
    private data class Option(val text: String, val wholeToken: Boolean)

    private fun choices(token: SearchToken, mode: Mode): List<Option> = when (token.kind) {
        TokenKind.Han -> when (mode) {
            Mode.Full -> token.readings.map { Option(it, true) }
            Mode.Initial -> token.readings.map { Option(it.take(1), true) }.distinct()
            Mode.Mixed -> buildList {
                add(Option(token.text, true))
                token.readings.forEach { add(Option(it, true)) }
                token.readings.forEach { add(Option(it.take(1), true)) }
            }.distinct()
        }
        TokenKind.Latin -> when (mode) {
            Mode.Full -> listOf(Option(token.text, false))
            Mode.Initial -> listOf(Option(token.initial, false))
            Mode.Mixed -> listOf(Option(token.text, false), Option(token.initial, false)).distinct()
        }
        TokenKind.Other -> if (mode == Mode.Mixed) listOf(Option(token.text, false)) else emptyList()
        TokenKind.Barrier -> emptyList()
    }

    /**
     * 有限状态连续路径：状态 = 已消费的查询长度。同一 token/长度只保留一条路径。
     * 每个新起点只能从 token 的开头开始；绝不允许 xia 的内部 a/ia 作为起点。
     * 中间 token 必须完整消费，末尾允许尚未输入完整的音节/单词。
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
                    val newPos = pos + n
                    if (newPos < query.length && next.containsKey(newPos)) continue
                    val step = Step(previous, token.start,
                        if (option.wholeToken) token.end else token.start + n, token.kind == TokenKind.Han)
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
                var hasHan = false
                while (step != null) {
                    doc.normalized.appendRanges(step.start, step.end, ranges)
                    hasHan = hasHan || step.han
                    step = step.previous
                }
                types.add(when (mode) {
                    Mode.Full -> SearchMatchType.Pinyin
                    Mode.Initial -> if (hasHan) SearchMatchType.PinyinInitials else SearchMatchType.WordInitials
                    Mode.Mixed -> SearchMatchType.Mixed
                })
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
        return if (ranges.isEmpty()) null else AnimeSearchMatch(types, SearchHighlightMapper.merge(ranges))
    }
}
