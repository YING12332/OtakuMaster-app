package com.example.otakumaster.ui.screens.home.search

import com.example.otakumaster.core.search.AnimeSearchMatch
import com.example.otakumaster.core.search.SearchMatcher
import com.example.otakumaster.core.search.SearchQuery
import com.example.otakumaster.data.query.AnimeSortField
import com.example.otakumaster.data.query.SortDirection
import com.example.otakumaster.ui.screens.home.model.AnimeStatusTab
import com.example.otakumaster.ui.screens.home.model.homeTitleSortKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

/** D2：一次内存快照查询。只对当前分类匹配，保留用户排序与原有系列计数口径。 */
object HomeSearchEngine {
    private data class Hit(val item: HomeSearchItem.Anime, val titleKey: String)
    private class Group(val id: String, val name: String, var count: Int, var latestCreatedAt: Long)

    suspend fun search(snapshot: HomeSearchSnapshot, request: HomeSearchRequest): HomeSearchResult =
        withContext(Dispatchers.Default) {
            val context = coroutineContext
            val check = { context.ensureActive() }
            val query = SearchQuery.compile(request.keyword)
            val status = when (request.tab) {
                AnimeStatusTab.ALL -> null
                AnimeStatusTab.PLAN -> "plan"
                AnimeStatusTab.WATCHING -> "watching"
                AnimeStatusTab.COMPLETED -> "completed"
                AnimeStatusTab.DROPPED -> "dropped"
            }
            val names = request.sort.field == AnimeSortField.TITLE
            val asc = request.sort.direction == SortDirection.ASC
            val hits = ArrayList<Hit>()
            val matchesByTitle = HashMap<String, AnimeSearchMatch?>()
            val groupIds = HashSet<String>()
            var categoryCount = 0
            var standaloneCount = 0
            for (entry in snapshot.entries) {
                check()
                val r = entry.record
                if (status != null && r.currentStatus != status) continue
                categoryCount++
                val ranges = if (query.isEmpty) emptyList() else {
                    // 同名作品只计算一次匹配（含未命中），结果仍按真实 ID 分别保留。
                    val match = if (matchesByTitle.containsKey(r.title)) matchesByTitle[r.title] else
                        SearchMatcher.match(entry.document, query, check).also { matchesByTitle[r.title] = it }
                    match?.highlightRanges ?: continue
                }
                val id = r.seriesId?.takeIf { it.isNotBlank() }
                if (id == null) standaloneCount++ else groupIds.add(id)
                hits.add(Hit(HomeSearchItem.Anime(r, ranges), if (names) homeTitleSortKey(r.title) else ""))
            }
            // SQL 的 NOCASE 在非折叠模式按 Unicode 标量的 UTF-8 字节序比较；
            // 原折叠名称排序使用 Kotlin 字符串顺序。统一增加 ID/key 升序作为同值时的稳定兜底。
            var comparisons = 0
            if (!names || !request.folded) hits.sortWith { a, b ->
                if (comparisons++ % 256 == 0) check()
                val ar = a.item.record
                val br = b.item.record
                val order = if (names) compareScalarStrings(a.titleKey, b.titleKey)
                    else ar.effectiveUpdatedAt.compareTo(br.effectiveUpdatedAt)
                if (order == 0) ar.id.compareTo(br.id) else if (asc) order else -order.sign()
            }
            val items: List<HomeSearchItem> = if (!request.folded) {
                hits.map { check(); it.item }
            } else {
                val groups = LinkedHashMap<String, Group>()
                for (hit in hits) {
                    check()
                    val r = hit.item.record
                    val id = r.seriesId?.takeIf { it.isNotBlank() } ?: continue
                    val group = groups[id]
                    if (group == null) groups[id] = Group(id, r.seriesName ?: "未命名系列", 1, r.createdAt)
                    else {
                        group.count++
                        group.latestCreatedAt = maxOf(group.latestCreatedAt, r.createdAt)
                    }
                }
                val seen = HashSet<String>()
                val combined = ArrayList<HomeSearchItem>(groupIds.size + standaloneCount)
                for (hit in hits) {
                    check()
                    val id = hit.item.record.seriesId?.takeIf { it.isNotBlank() }
                    if (id == null) combined.add(hit.item)
                    else if (seen.add(id)) {
                        val g = groups.getValue(id)
                        combined.add(HomeSearchItem.Series(g.id, g.name, g.count, g.latestCreatedAt))
                    }
                }
                // 时间排序：系列在第一个匹配成员的位置；名称排序：按实际显示的系列名。
                if (names) {
                    val keyed = combined.map { check(); it to homeTitleSortKey(it.displayTitle) }.toMutableList()
                    keyed.sortWith { a, b ->
                        if (comparisons++ % 256 == 0) check()
                        val order = a.second.compareTo(b.second)
                        if (order == 0) a.first.key.compareTo(b.first.key) else if (asc) order else -order.sign()
                    }
                    keyed.map { check(); it.first }
                } else combined
            }
            check()
            HomeSearchResult(request, items, snapshot.recordCount, categoryCount, hits.size,
                groupIds.size + standaloneCount)
        }

    private fun Int.sign(): Int = compareTo(0)

    private fun compareScalarStrings(a: String, b: String): Int {
        var i = 0
        var j = 0
        while (i < a.length && j < b.length) {
            val ac = a.codePointAt(i)
            val bc = b.codePointAt(j)
            if (ac != bc) return ac.compareTo(bc)
            i += Character.charCount(ac)
            j += Character.charCount(bc)
        }
        return (a.length - i).compareTo(b.length - j)
    }
}
