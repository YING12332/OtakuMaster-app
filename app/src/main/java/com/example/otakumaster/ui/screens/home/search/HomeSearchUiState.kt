package com.example.otakumaster.ui.screens.home.search

import com.example.otakumaster.core.search.SearchQuery
import com.example.otakumaster.core.search.SearchRange
import com.example.otakumaster.data.query.HomeSearchRecord
import com.example.otakumaster.ui.screens.home.model.AnimeStatusTab
import com.example.otakumaster.ui.screens.home.model.HomeLibrarySort
import com.example.otakumaster.ui.screens.home.model.HomeTagFilter

/** 只包含影响搜索结果的条件；网格/列表、IME、主题和原始输入不属于请求。 */
data class HomeSearchRequest private constructor(
    val keyword: String,
    val tab: AnimeStatusTab,
    val folded: Boolean,
    val sort: HomeLibrarySort,
    val filter: HomeTagFilter = HomeTagFilter.of()
) {
    companion object {
        fun fromRaw(
            raw: String = "",
            tab: AnimeStatusTab = AnimeStatusTab.ALL,
            folded: Boolean = false,
            sort: HomeLibrarySort = HomeLibrarySort.Recent,
            filter: HomeTagFilter = HomeTagFilter.of()
        ): HomeSearchRequest = HomeSearchRequest(SearchQuery.compile(raw).key, tab, folded, sort, filter.effective())
    }
}

/** 轻量展示项目，与 OTK-08 的稳定 key 一致；不构造缺少字段的 AnimeEntity。 */
sealed interface HomeSearchItem {
    val key: String
    val displayTitle: String
    val highlightRanges: List<SearchRange>

    data class Anime(val record: HomeSearchRecord, override val highlightRanges: List<SearchRange>) : HomeSearchItem {
        override val key: String = "anime_${record.id}"
        override val displayTitle: String get() = record.title
    }

    data class Series(val seriesId: String, val seriesName: String, val count: Int,
                      val latestCreatedAt: Long,
                      val members: List<HomeSeriesMember> = emptyList(),
                      val distribution: HomeSeriesDistribution = HomeSeriesDistribution()) : HomeSearchItem {
        val totalCount: Int get() = if (members.isEmpty()) count else members.size
        val countLabel: String get() = if (count == totalCount) "共 $totalCount 部" else "$count/$totalCount 部"
        override val key: String = "series_$seriesId"
        override val displayTitle: String get() = seriesName
        // 本任务只匹配成员标题，不把成员的字符坐标应用到系列名称。
        override val highlightRanges: List<SearchRange> get() = emptyList()
    }
}

enum class HomeSearchEmptyReason { LibraryEmpty, CategoryEmpty, NoMatchingResults }

/** 一次成功发布的完整结果。旧结果的计数/高亮只对其自身 request 有效。 */
class HomeSearchResult internal constructor(
    val request: HomeSearchRequest,
    val items: List<HomeSearchItem>,
    val libraryCount: Int,
    val categoryCount: Int,
    val animeCount: Int,
    val groupCount: Int,
    // 首页显示 groupCount（非空系列 + 独立番剧），seriesCount 仅计实际关联的系列。
    val seriesCount: Int = items.mapNotNull {
        when (it) {
            is HomeSearchItem.Series -> it.seriesId
            is HomeSearchItem.Anime -> it.record.activeSeriesId
        }
    }.distinct().size,
    val validSeriesIds: Set<String>? = null
) {
    // 随搜索结果在后台一次建好，旋转、返回和布局切换复用同一组 key。
    internal val itemsByKey = items.associateBy { it.key }
    internal val itemKeys = itemsByKey.keys.toList()

    val emptyReason: HomeSearchEmptyReason? get() = when {
        libraryCount == 0 -> HomeSearchEmptyReason.LibraryEmpty
        categoryCount == 0 -> HomeSearchEmptyReason.CategoryEmpty
        animeCount == 0 -> HomeSearchEmptyReason.NoMatchingResults
        else -> null
    }
}

enum class HomeSearchStage { Data, Matching }

/** Pending/Error 中的 previous 只是旧快照，不能作为新请求的有效结果或滚动锚点。 */
sealed interface HomeSearchUiState {
    val request: HomeSearchRequest

    data class Pending(override val request: HomeSearchRequest, val previous: HomeSearchResult?,
                       val stage: HomeSearchStage, val showProgress: Boolean) : HomeSearchUiState
    data class Ready(val result: HomeSearchResult) : HomeSearchUiState {
        override val request: HomeSearchRequest get() = result.request
    }
    data class Failed(override val request: HomeSearchRequest, val previous: HomeSearchResult?,
                      val stage: HomeSearchStage, val cause: Throwable) : HomeSearchUiState
}
