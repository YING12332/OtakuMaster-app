package com.example.otakumaster.ui.screens.home.components

import com.example.otakumaster.data.db.entities.AnimeEntity
import com.example.otakumaster.data.query.AnimeSortField
import com.example.otakumaster.data.query.SortDirection
import com.example.otakumaster.ui.screens.home.model.HomeLibrarySort
import com.example.otakumaster.ui.screens.home.model.homeTitleSortKey
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext

/** ---------- 折叠合并：核心逻辑（纯函数，方便测试/维护） ---------- */
internal suspend fun buildHomeListItems(
    animeList: List<AnimeEntity>,
    folded: Boolean,
    sortMode: HomeLibrarySort = HomeLibrarySort.Recent,
    seriesNameProvider: suspend (String) -> String?
): List<HomeListItem> {
    if (!folded) {
        return animeList.map { HomeListItem.Anime(it) }
    }

    val withSeries = animeList.filter { !it.seriesId.isNullOrBlank() }
    val withoutSeries = animeList.filter { it.seriesId.isNullOrBlank() }

    // seriesId -> List<AnimeEntity>
    val grouped = withSeries.groupBy { it.seriesId!! }

    // 组装 series card
    val seriesItems = grouped.entries.map { (seriesId, list) ->
        coroutineContext.ensureActive()
        val name = seriesNameProvider(seriesId) ?: "未命名系列"
        val latest = list.maxOf { it.createdAt }
        HomeListItem.Series(
            seriesId = seriesId,
            seriesName = name,
            count = list.size,
            latestCreatedAt = latest
        )
    }
    // 无系列的仍按原查询顺序；旧实现折叠时混排按 createdAt DESC。
    // ✅ 原混排：按 createdAt DESC 排序。
    // G-R1：时间排序以 Repository 的当前状态更新时间排序结果为准，
    // 系列出现在排序后第一个匹配成员的位置（最近/最早成员）；不再将系列重新按创建时间覆盖。
    // 名称排序则按真正显示的系列名或单番名进行混排。
    val animeItems = withoutSeries.map { HomeListItem.Anime(it) }
    if (sortMode.field == AnimeSortField.TITLE) {
        val comparator = compareBy<HomeListItem> { homeTitleSortKey(it.displayTitle) }
        val directional = if (sortMode.direction == SortDirection.ASC) comparator else comparator.reversed()
        return (seriesItems + animeItems).sortedWith(directional.thenBy { it.key })
    }
    val seriesById = seriesItems.associateBy { it.seriesId }
    val seen = HashSet<String>()
    return buildList {
        animeList.forEach { anime ->
            val seriesId = anime.seriesId?.takeIf { it.isNotBlank() }
            if (seriesId == null) add(HomeListItem.Anime(anime))
            else if (seen.add(seriesId)) seriesById[seriesId]?.let { add(it) }
        }
    }
}

/** ---------- Home 列表 item（两种） ---------- */
sealed class HomeListItem(val key: String) {
    val displayTitle: String
        get() = when (this) {
            is Anime -> anime.title
            is Series -> seriesName
        }
    class Anime(val anime: AnimeEntity) : HomeListItem("anime_${anime.id}")
    class Series(
        val seriesId: String,
        val seriesName: String,
        val count: Int,
        val latestCreatedAt: Long
    ) : HomeListItem("series_$seriesId")
}
