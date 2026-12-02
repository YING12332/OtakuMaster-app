package com.example.otakumaster.ui.screens.add

import com.example.otakumaster.core.search.AnimeSearchDocument
import com.example.otakumaster.core.search.SearchDocumentBuilder
import com.example.otakumaster.core.search.SearchMatcher
import com.example.otakumaster.core.search.SearchQuery
import com.example.otakumaster.data.query.SeriesManagementRecord
import com.example.otakumaster.ui.screens.home.search.HomeNameKey
import com.example.otakumaster.ui.screens.home.search.compareHomeNames

internal enum class SeriesManageSort(val label: String) { Time("创建时间"), Name("系列名称"), Count("番剧数量") }

/** 搜索与精确查重独立；排序不依赖当前选择或操作对象。 */
internal class SeriesManagementCatalog private constructor(private val entries: List<Entry>) {
    private data class Entry(val row: SeriesManagementRecord, val document: AnimeSearchDocument, val key: HomeNameKey)
    val size: Int get() = entries.size
    fun containsExact(raw: String, exceptId: String? = null): Boolean =
        entries.any { it.row.id != exceptId && it.row.name == raw.trim() }

    fun search(raw: String, onlyEmpty: Boolean, sort: SeriesManageSort, asc: Boolean,
        checkCancelled: () -> Unit = {}): List<SeriesManagementRecord> {
        val query = SearchQuery.compile(raw)
        return entries.filter {
            checkCancelled()
            (!onlyEmpty || it.row.animeCount == 0) &&
                (query.isEmpty || SearchMatcher.match(it.document, query, checkCancelled) != null)
        }.sortedWith { a, b ->
            checkCancelled()
            if (sort == SeriesManageSort.Name) compareHomeNames(a.key, b.key, a.row.id, b.row.id, asc)
            else {
                compareBrowseRows(a.row, b.row, sort, asc)
            }
        }.map { it.row }
    }

    companion object {
        /** 无关键词且非名称排序时，直接处理轻量投影，不初始化 ICU 或构建搜索文档。 */
        fun browse(rows: List<SeriesManagementRecord>, onlyEmpty: Boolean, sort: SeriesManageSort, asc: Boolean,
            checkCancelled: () -> Unit = {}): List<SeriesManagementRecord> {
            require(sort != SeriesManageSort.Name)
            return rows.filter {
                checkCancelled()
                !onlyEmpty || it.animeCount == 0
            }.sortedWith { a, b ->
                checkCancelled()
                compareBrowseRows(a, b, sort, asc)
            }
        }

        private fun compareBrowseRows(a: SeriesManagementRecord, b: SeriesManagementRecord, sort: SeriesManageSort,
            asc: Boolean): Int {
            val cmp = if (sort == SeriesManageSort.Time) a.createdAt.compareTo(b.createdAt)
                else a.animeCount.compareTo(b.animeCount)
            return if (cmp == 0) a.id.compareTo(b.id) else if (asc) cmp else -cmp
        }

        fun build(rows: List<SeriesManagementRecord>, builder: SearchDocumentBuilder,
            checkCancelled: () -> Unit = {}): SeriesManagementCatalog = SeriesManagementCatalog(rows.map {
            checkCancelled()
            val doc = builder.build(it.name, checkCancelled)
            Entry(it, doc, HomeNameKey.from(doc))
        })
    }
}
