package com.example.otakumaster.ui.screens.home.model

/** OTK-10：展示规则独立于查询；不修改实体或原标题。 */
internal data class HomeCardDetails(
    val episodeText: String? = null,
    val inlineTags: List<String> = emptyList(),
    val separateTags: List<String> = emptyList()
)

internal fun homeCardDetails(episode: Int?, tags: List<String>, listMode: Boolean,
                             isSeries: Boolean): HomeCardDetails {
    if (isSeries) return HomeCardDetails()
    val episodeText = episode?.takeIf { it > 0 }?.let { "第${it}集" }
    // 网格已有有效集数时，不处理不可见标签；列表才可同时显示两者。
    val visibleTags = if (listMode || episodeText == null) tags.mapNotNull {
        it.trim().takeIf(String::isNotEmpty)
    } else emptyList()
    return if (listMode) HomeCardDetails(episodeText, separateTags = visibleTags)
    else HomeCardDetails(episodeText, inlineTags = visibleTags)
}

/** 实测单行宽度后，保留尽可能多的前缀标签；+N 仅在还有空间时显示。 */
internal data class HomeTagFit(val visibleCount: Int, val overflowCount: Int = 0)

internal fun fitHomeTags(widths: List<Int>, totalCount: Int, availableWidth: Int, gap: Int,
                         overflowWidth: (Int) -> Int): HomeTagFit {
    if (availableWidth <= 0 || totalCount <= 0) return HomeTagFit(0)
    var count = 0
    var used = 0L
    for (width in widths.take(totalCount)) {
        if (width <= 0) break
        val next = used + width + if (count == 0) 0 else gap
        if (next > availableWidth) break
        used = next
        count++
    }
    val remaining = totalCount - count
    val marker = if (count > 0 && remaining > 0) overflowWidth(remaining) else 0
    return HomeTagFit(count, if (marker > 0 && used + gap + marker <= availableWidth) remaining else 0)
}
