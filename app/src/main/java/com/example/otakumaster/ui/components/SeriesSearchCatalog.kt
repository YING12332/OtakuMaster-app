package com.example.otakumaster.ui.components

import com.example.otakumaster.core.search.AnimeSearchDocument
import com.example.otakumaster.core.search.SearchDocumentBuilder
import com.example.otakumaster.core.search.SearchMatcher
import com.example.otakumaster.core.search.SearchQuery
import com.example.otakumaster.data.db.entities.AnimeSeriesEntity

/** 不可变会话快照：排序完全独立于选中状态，搜索只过滤，不改变顺序。 */
internal class SeriesSearchCatalog private constructor(private val entries: List<Entry>) {
    private data class Entry(val series: AnimeSeriesEntity, val document: AnimeSearchDocument)
    private val byId = entries.associate { it.series.id to it.series }
    private val names = entries.mapTo(hashSetOf()) { it.series.name }

    fun active(id: String?): AnimeSeriesEntity? = id?.let { byId[it] }
    fun containsExact(raw: String): Boolean = raw.trim() in names
    fun canCreate(raw: String): Boolean = raw.isNotBlank() && !containsExact(raw)

    fun search(raw: String, checkCancelled: () -> Unit = {}): List<AnimeSeriesEntity> {
        val query = SearchQuery.compile(raw)
        val matches = ArrayList<AnimeSeriesEntity>()
        for (entry in entries) {
            checkCancelled()
            if (query.isEmpty || SearchMatcher.match(entry.document, query, checkCancelled) != null) {
                matches.add(entry.series)
            }
        }
        return matches
    }

    companion object {
        fun build(rows: List<AnimeSeriesEntity>, builder: SearchDocumentBuilder,
            checkCancelled: () -> Unit = {}): SeriesSearchCatalog {
            val sorted = rows.filter { checkCancelled(); !it.isDeleted }.distinctBy { it.id }
                .sortedWith { a, b ->
                    checkCancelled()
                    val time = b.createdAt.compareTo(a.createdAt)
                    if (time != 0) time else a.id.compareTo(b.id)
                }
            return SeriesSearchCatalog(sorted.map {
                checkCancelled(); Entry(it, builder.build(it.name, checkCancelled))
            })
        }
    }
}
