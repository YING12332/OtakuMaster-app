package com.example.otakumaster.ui.screens.home.search

import com.example.otakumaster.core.search.AnimeSearchMatch
import com.example.otakumaster.core.search.SearchMatcher
import com.example.otakumaster.core.search.SearchQuery
import com.example.otakumaster.core.search.SearchRelevance
import com.example.otakumaster.data.query.AnimeSortField
import com.example.otakumaster.data.query.SortDirection
import com.example.otakumaster.ui.screens.home.model.AnimeStatusTab
import com.example.otakumaster.ui.screens.home.model.homeTitleSortKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

/** D2：一次内存快照查询。只对当前分类匹配，保留用户排序与原有系列计数口径。
 * R1：有效搜索时相关度优先，同级沿用用户排序。
 */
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
            // R1：按最终展示 key 记录最高相关度；未搜索不建立相关度映射内容。
            val relevanceByKey = HashMap<String, Int>()
            val memberRelevance = HashMap<String, Int>()
            var categoryCount = 0
            var standaloneCount = 0
            for (entry in snapshot.entries) {
                check()
                val r = entry.record
                if (status != null && r.currentStatus != status) continue
                categoryCount++
                val match = if (query.isEmpty) null else {
                    // 同名作品只计算一次匹配（含未命中），结果仍按真实 ID 分别保留。
                    val match = if (matchesByTitle.containsKey(r.title)) matchesByTitle[r.title] else
                        SearchMatcher.match(entry.document, query, check).also { matchesByTitle[r.title] = it }
                    match ?: continue
                }
                val id = r.activeSeriesId
                if (id == null) standaloneCount++ else groupIds.add(id)
                val item = HomeSearchItem.Anime(r, match?.highlightRanges.orEmpty())
                hits.add(Hit(item, if (names) homeTitleSortKey(r.title) else ""))
                if (match != null) {
                    if (request.folded && id != null) memberRelevance[r.id] = match.sortPriority
                    val key = if (request.folded && id != null) "series_$id" else item.key
                    val previous = relevanceByKey[key]
                    if (previous == null || match.sortPriority < previous) {
                        relevanceByKey[key] = match.sortPriority
                    }
                }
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
                val matchedMembers = HashMap<String, HomeSearchItem.Anime>()
                for (hit in hits) {
                    check()
                    val r = hit.item.record
                    val id = r.activeSeriesId ?: continue
                    matchedMembers[r.id] = hit.item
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
                    val id = hit.item.record.activeSeriesId
                    if (id == null) combined.add(hit.item)
                    else if (seen.add(id)) {
                        val g = groups.getValue(id)
                        // 完整成员来自同一快照；不再次匹配标题，也不额外查 Room。
                        val full = snapshot.seriesById[id]
                        val members = full?.records.orEmpty().map { record ->
                            check()
                            val matched = matchedMembers[record.id]
                            HomeSeriesMember(matched ?: HomeSearchItem.Anime(record, emptyList()), matched != null)
                        }.toMutableList()
                        // 命中成员沿用相关度 + 用户排序；非当前匹配成员排在后面。
                        val memberNames = if (names) members.associate { it.anime.record.id to homeTitleSortKey(it.anime.displayTitle) } else emptyMap()
                        members.sortWith { a, b ->
                            if (comparisons++ % 256 == 0) check()
                            val ar = a.anime.record; val br = b.anime.record
                            val matchOrder = b.matchesRequest.compareTo(a.matchesRequest)
                            val rank = (memberRelevance[ar.id] ?: Int.MAX_VALUE)
                                .compareTo(memberRelevance[br.id] ?: Int.MAX_VALUE)
                            val order = if (names) compareScalarStrings(memberNames.getValue(ar.id), memberNames.getValue(br.id))
                                else ar.effectiveUpdatedAt.compareTo(br.effectiveUpdatedAt)
                            when {
                                matchOrder != 0 -> matchOrder
                                rank != 0 -> rank
                                order == 0 -> ar.id.compareTo(br.id)
                                asc -> order
                                else -> -order.sign()
                            }
                        }
                        combined.add(HomeSearchItem.Series(g.id, g.name, g.count, g.latestCreatedAt,
                            members, full?.distribution ?: HomeSeriesDistribution()))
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
            // R1：先完成原有排序及聚合，再按相关度稳定分桶。
            // 系列等级取最佳匹配成员；同级时间仍按所有匹配成员中的原排序首项。
            val ordered = if (query.isEmpty) items else {
                // R2：每个原相关度等级细分为开头/内部两桶，保持同级原排序稳定。
                val levels = SearchRelevance.values().sortedBy { it.priority }
                    .flatMap { listOf(it.priority * 2, it.priority * 2 + 1) }
                val buckets = levels.associateWith { ArrayList<HomeSearchItem>() }
                for (item in items) {
                    check()
                    buckets.getValue(relevanceByKey.getValue(item.key)).add(item)
                }
                val combined = ArrayList<HomeSearchItem>(items.size)
                for (level in levels) {
                    for (item in buckets.getValue(level)) {
                        check()
                        combined.add(item)
                    }
                }
                combined
            }
            check()
            HomeSearchResult(request, ordered, snapshot.recordCount, categoryCount, hits.size,
                groupIds.size + standaloneCount, groupIds.size, snapshot.seriesById.keys.toSet())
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
