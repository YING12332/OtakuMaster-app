package com.example.otakumaster.ui.screens.add

import com.example.otakumaster.core.search.AnimeSearchDocument
import com.example.otakumaster.core.search.SearchDocumentBuilder
import com.example.otakumaster.core.search.SearchMatcher
import com.example.otakumaster.core.search.SearchQuery
import com.example.otakumaster.ui.screens.home.search.HomeNameKey
import com.example.otakumaster.ui.screens.home.search.compareHomeNames

internal const val TAG_VISIBLE_LIMIT = 30
internal const val TAG_STARTER_MINIMUM = 10
// 原有 10 种预设仅在库内不同标签不足 10 个时用于补足。
internal val starterAnimeTags = listOf("青春", "热血", "日常", "恋爱", "搞笑", "悬疑", "催泪", "冒险", "音乐", "运动")

/** 每部活动番剧对同一精确标签最多贡献一次。保留历史原文，不清洗数据库。 */
internal fun countAnimeTags(rows: List<List<String>>, checkCancelled: () -> Unit = {}): Map<String, Int> {
    val counts = mutableMapOf<String, Int>()
    rows.forEach { row ->
        checkCancelled()
        val seen = hashSetOf<String>()
        row.forEach { tag ->
            checkCancelled()
            if (tag.isNotBlank() && seen.add(tag)) counts[tag] = (counts[tag] ?: 0) + 1
        }
    }
    return counts
}

internal data class TagSearchResults(val names: List<String>, val hasMore: Boolean = false)

/** 固定会话快照；按使用次数和 OTK-12 名称规则排序，匹配只过滤、不重新排序。 */
internal class AnimeTagCatalog private constructor(
    private val entries: List<Entry>,
    private val builder: SearchDocumentBuilder
) {
    private data class Entry(val name: String, val count: Int, val document: AnimeSearchDocument,
        val key: HomeNameKey)
    private val names = entries.mapTo(hashSetOf()) { it.name }
    fun contains(name: String): Boolean = name in names

    fun withSessionTags(tags: List<String>, checkCancelled: () -> Unit = {}): AnimeTagCatalog {
        val missing = tags.distinct().filter { it.isNotBlank() && it !in names }
        if (missing.isEmpty()) return this
        val extra = missing.map { entry(it, 0, builder, checkCancelled) }
        return AnimeTagCatalog(sorted(entries + extra, checkCancelled), builder)
    }

    fun search(raw: String, checkCancelled: () -> Unit = {}): TagSearchResults {
        val query = SearchQuery.compile(raw)
        val visible = ArrayList<String>(TAG_VISIBLE_LIMIT)
        for (entry in entries) {
            checkCancelled()
            if (query.isEmpty || SearchMatcher.match(entry.document, query, checkCancelled) != null) {
                if (visible.size == TAG_VISIBLE_LIMIT) return TagSearchResults(visible, true)
                visible.add(entry.name)
            }
        }
        return TagSearchResults(visible)
    }

    companion object {
        fun build(rows: List<List<String>>, builder: SearchDocumentBuilder,
            checkCancelled: () -> Unit = {}): AnimeTagCatalog {
            val counts = countAnimeTags(rows, checkCancelled).toMutableMap()
            for (preset in starterAnimeTags) {
                if (counts.size >= TAG_STARTER_MINIMUM) break
                counts.putIfAbsent(preset, 0)
            }
            val entries = counts.map { (name, count) -> entry(name, count, builder, checkCancelled) }
            return AnimeTagCatalog(sorted(entries, checkCancelled), builder)
        }

        private fun entry(name: String, count: Int, builder: SearchDocumentBuilder,
            checkCancelled: () -> Unit): Entry {
            val document = builder.build(name, checkCancelled)
            return Entry(name, count, document, HomeNameKey.from(document))
        }

        private fun sorted(entries: List<Entry>, checkCancelled: () -> Unit): List<Entry> =
            entries.sortedWith { a, b ->
                checkCancelled()
                val frequency = b.count.compareTo(a.count)
                if (frequency != 0) frequency else compareHomeNames(a.key, b.key, a.name, b.name, asc = true)
            }
    }
}

/** 已选区与临时候选分离；取消选中不移除会话候选，取消弹窗不会写入表单。 */
internal data class TagSelection(val selected: List<String>, val sessionTags: List<String>) {
    fun toggle(name: String): TagSelection = copy(selected = toggleAddAnimeTag(selected, name))
    fun remove(name: String): TagSelection = copy(selected = selected - name)
    fun add(raw: String, catalog: AnimeTagCatalog): TagSelection {
        val name = raw.trim()
        val next = addCustomAnimeTag(selected, name)
        if (next == selected) return this
        return copy(selected = next, sessionTags = if (catalog.contains(name) || name in sessionTags)
            sessionTags else sessionTags + name)
    }
}
