package com.example.otakumaster.ui.screens.home.model

/** 每个分类独立记住一个稳定系列 ID；不保存查询或成员数据。 */
data class HomeSeriesExpansion(val byTab: Map<AnimeStatusTab, String> = emptyMap()) {
    fun toggle(tab: AnimeStatusTab, id: String): HomeSeriesExpansion = copy(byTab =
        if (byTab[tab] == id) byTab - tab else byTab + (tab to id))
    fun collapse(tab: AnimeStatusTab, id: String): HomeSeriesExpansion =
        if (byTab[tab] == id) copy(byTab = byTab - tab) else this
    fun retain(valid: Set<String>): HomeSeriesExpansion = copy(byTab = byTab.filterValues { it in valid })
}

internal fun homeSeriesPanelKey(id: String) = "expanded_panel_$id"
internal fun homeSeriesMemberKey(seriesId: String, animeId: String) =
    "expanded_member_${seriesId.length}:$seriesId:$animeId"

/** 成员退出布局后恢复父系列锚点，不按已不存在的成员序号跳到远处。 */
internal fun homeSeriesParentKey(key: String): String? {
    if (key.startsWith("expanded_panel_")) return "series_" + key.removePrefix("expanded_panel_")
    if (!key.startsWith("expanded_member_")) return null
    val encoded = key.removePrefix("expanded_member_")
    val colon = encoded.indexOf(':')
    if (colon < 1) return null
    val length = encoded.substring(0, colon).toIntOrNull() ?: return null
    val rest = encoded.substring(colon + 1)
    if (length <= 0 || length >= rest.length || rest[length] != ':') return null
    return "series_" + rest.substring(0, length)
}

/** 截断系列所在行，成员各自占据一个全宽 LazyColumn 项；剩余卡片从下一行重排。 */
internal fun buildHomeSeriesRows(
    keys: List<String>, columns: Int, expandedKey: String?, panelRows: List<String>
): List<List<String>> {
    val width = columns.coerceAtLeast(1)
    if (expandedKey == null || panelRows.isEmpty()) {
        // 常规浏览仅为访问到的行创建视图，不在首帧复制整库的行列表。
        return object : AbstractList<List<String>>() {
            override val size = if (keys.isEmpty()) 0 else (keys.size - 1) / width + 1
            override fun get(index: Int): List<String> {
                if (index !in indices) throw IndexOutOfBoundsException(index.toString())
                val start = index * width
                return keys.subList(start, minOf(start + width, keys.size))
            }
        }
    }
    val index = keys.indexOf(expandedKey)
    if (index < 0) return keys.chunked(width)
    return buildList {
        addAll(keys.subList(0, index + 1).chunked(width))
        panelRows.forEach { add(listOf(it)) }
        addAll(keys.subList(index + 1, keys.size).chunked(width))
    }
}
