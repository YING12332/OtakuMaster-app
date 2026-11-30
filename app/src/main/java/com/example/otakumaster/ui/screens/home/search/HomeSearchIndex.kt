package com.example.otakumaster.ui.screens.home.search

import com.example.otakumaster.core.search.AnimeSearchDocument
import com.example.otakumaster.core.search.SearchDocumentBuilder
import com.example.otakumaster.data.query.HomeSearchRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

/** 一条真实作品记录；同名作品可共享文档，但绝不合并 ID。 */
data class HomeIndexedSearchRecord(
    val record: HomeSearchRecord,
    val document: AnimeSearchDocument
)

/**
 * 只读快照，条目及文档由构建器创建后不再修改。
 * 不持有历史关键词、匹配结果、完整数据库实体或 Compose 状态。
 * documentsByTitle 只包含本快照中仍存在的原始标题；保留大小写和符号差异。
 */
class HomeSearchSnapshot internal constructor(
    val entries: List<HomeIndexedSearchRecord>,
    internal val documentsByTitle: Map<String, AnimeSearchDocument>,
    // OTK-11：快照内统计一次，后续关键词查询不重复扫描全库以计算状态分布。
    internal val seriesById: Map<String, HomeIndexedSeries> = emptyMap(),
    internal val nameKeys: Map<String, HomeNameKey> = emptyMap()
) {
    val recordCount: Int get() = entries.size
    val distinctTitleCount: Int get() = documentsByTitle.size
}

/**
 * D1：无隐式可变标题缓存。调用方传入最近一次成功发布的快照，
 * 构建期间仅修改局部集合，取消/失败不会覆盖旧快照。
 * 状态、排序时间、系列等变化只替换记录，完全相同的原标题复用文档。
 * 标题必须按原文而不是标准化形式缓存，否则高亮 UTF-16 坐标会失效。
 * 后续 D2 控制器负责最新请求发布、生命周期及释放旧快照。
 */
class HomeSearchIndex(private val builder: SearchDocumentBuilder) {
    suspend fun prepare(
        records: List<HomeSearchRecord>,
        previous: HomeSearchSnapshot? = null
    ): HomeSearchSnapshot = withContext(Dispatchers.Default) {
        val context = coroutineContext
        val checkCancelled = { context.ensureActive() }
        checkCancelled()
        // 输入来自 Room 的稳定 ID 顺序；同一投影无需重新生成条目。
        if (previous != null && records.size == previous.recordCount) {
            var unchanged = true
            for (i in records.indices) {
                if (i % 64 == 0) checkCancelled()
                if (records[i] != previous.entries[i].record) {
                    unchanged = false
                    break
                }
            }
            if (unchanged) return@withContext previous
        }
        val entries = ArrayList<HomeIndexedSearchRecord>(records.size)
        val documents = HashMap<String, AnimeSearchDocument>()
        val nameKeys = HashMap<String, HomeNameKey>()
        fun cacheName(title: String, document: AnimeSearchDocument? = null) {
            nameKeys.getOrPut(title) {
                previous?.nameKeys?.get(title) ?: HomeNameKey.from(document ?: builder.build(title, checkCancelled))
            }
        }
        val ids = HashSet<String>()
        val seriesRecords = LinkedHashMap<String, MutableList<HomeSearchRecord>>()
        for (record in records) {
            checkCancelled()
            require(ids.add(record.id)) { "Duplicate search record ID: ${record.id}" }
            val document = documents.getOrPut(record.title) {
                previous?.documentsByTitle?.get(record.title)
                    ?: builder.build(record.title, checkCancelled)
            }
            entries.add(HomeIndexedSearchRecord(record, document))
            cacheName(record.title, document)
            record.activeSeriesId?.let {
                seriesRecords.getOrPut(it) { ArrayList() }.add(record)
                cacheName(record.seriesName ?: "未命名系列")
            }
        }
        val series = seriesRecords.mapValues { (_, members) ->
            checkCancelled()
            HomeIndexedSeries(members, HomeSeriesDistribution.from(members, checkCancelled))
        }
        checkCancelled()
        HomeSearchSnapshot(entries, documents, series, nameKeys)
    }
}
