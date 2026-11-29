package com.example.otakumaster.core.search

/** 每个标准化 UTF-16 单元对应原文的完整字素区间；数组避免逐字符对象常驻。 */
internal class MappedSearchText(val text: String, private val starts: IntArray, private val ends: IntArray) {
    fun sourceStart(index: Int): Int = starts[index]
    fun sourceEnd(index: Int): Int = ends[index]

    fun appendRanges(from: Int, to: Int, out: MutableList<SearchRange>) {
        require(from in 0..to && to <= text.length)
        if (from == to) return
        var start = starts[from]
        var end = ends[from]
        for (i in from + 1 until to) {
            if (starts[i] <= end) end = maxOf(end, ends[i])
            else {
                out.add(SearchRange(start, end))
                start = starts[i]
                end = ends[i]
            }
        }
        out.add(SearchRange(start, end))
    }
}

internal class MappedTextBuilder(initialLength: Int) {
    private val text = StringBuilder(initialLength.coerceAtMost(4096))
    private var starts = IntArray(initialLength.coerceIn(16, 4096))
    private var ends = IntArray(starts.size)
    fun append(value: String, start: Int, end: Int) {
        val old = text.length
        val required = old + value.length
        if (required > starts.size) {
            val capacity = maxOf(required, starts.size * 2)
            starts = starts.copyOf(capacity)
            ends = ends.copyOf(capacity)
        }
        text.append(value)
        for (i in old until required) {
            starts[i] = start
            ends[i] = end
        }
    }
    fun build(): MappedSearchText = MappedSearchText(text.toString(), starts.copyOf(text.length), ends.copyOf(text.length))
}

/** 合并重叠及相邻区间，不跨越未命中的分隔符。 */
object SearchHighlightMapper {
    fun merge(ranges: List<SearchRange>): List<SearchRange> {
        if (ranges.size <= 1) return ranges.toList()
        val sorted = ranges.sortedWith(compareBy<SearchRange> { it.start }.thenBy { it.endExclusive })
        val out = ArrayList<SearchRange>()
        var current = sorted.first()
        for (i in 1 until sorted.size) {
            val next = sorted[i]
            if (next.start <= current.endExclusive) {
                current = SearchRange(current.start, maxOf(current.endExclusive, next.endExclusive))
            } else {
                out.add(current)
                current = next
            }
        }
        out.add(current)
        return out
    }
}
