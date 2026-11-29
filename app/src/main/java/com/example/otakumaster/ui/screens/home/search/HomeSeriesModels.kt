package com.example.otakumaster.ui.screens.home.search

import com.example.otakumaster.data.query.HomeSearchRecord

/** OTK-11：完整系列成员与当前查询命中分别保存；未命中成员不改变搜索计数或系列等级。 */
data class HomeSeriesMember(val anime: HomeSearchItem.Anime, val matchesRequest: Boolean)

data class HomeSeriesDistribution(
    val plan: Int = 0, val watching: Int = 0, val completed: Int = 0,
    val dropped: Int = 0, val unknown: Int = 0
) {
    val total: Int get() = plan + watching + completed + dropped + unknown
    companion object {
        fun from(records: List<HomeSearchRecord>, checkCancelled: () -> Unit = {}): HomeSeriesDistribution {
            var p = 0; var w = 0; var c = 0; var d = 0; var u = 0
            records.forEach { checkCancelled(); when (it.currentStatus) {
                "plan" -> p++
                "watching" -> w++
                "completed" -> c++
                "dropped" -> d++
                else -> u++
            } }
            return HomeSeriesDistribution(p, w, c, d, u)
        }
    }
}

internal data class HomeIndexedSeries(
    val records: List<HomeSearchRecord>, val distribution: HomeSeriesDistribution
)

/** 非 Room 数据源也保护失效关联，不修改原始记录。 */
internal val HomeSearchRecord.activeSeriesId: String?
    get() = seriesId?.takeIf { it.isNotBlank() && seriesName != null }
