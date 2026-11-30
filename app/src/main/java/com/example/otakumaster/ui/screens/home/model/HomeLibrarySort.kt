package com.example.otakumaster.ui.screens.home.model

import com.example.otakumaster.data.query.AnimeSortField
import com.example.otakumaster.data.query.SortDirection

/** G-R1：只使用现有 Repository 白名单排序字段和方向。 */
// OTK-12：field 仅保留给旧列表调用；正式首页以 basis 选择明确的时间字段。
enum class HomeLibrarySort(
    val label: String,
    val field: AnimeSortField,
    val direction: SortDirection,
    val basis: HomeSortBasis = HomeSortBasis.StatusChanged
) {
    Recent("最近变更", AnimeSortField.CREATED_AT, SortDirection.DESC),
    Oldest("最早变更", AnimeSortField.CREATED_AT, SortDirection.ASC),
    NameAscending("名称 A–Z", AnimeSortField.TITLE, SortDirection.ASC, HomeSortBasis.Title),
    NameDescending("名称 Z–A", AnimeSortField.TITLE, SortDirection.DESC, HomeSortBasis.Title),
    AddedRecent("最近添加", AnimeSortField.CREATED_AT, SortDirection.DESC, HomeSortBasis.Added),
    AddedOldest("最早添加", AnimeSortField.CREATED_AT, SortDirection.ASC, HomeSortBasis.Added),
    TraceRecent("最近痕迹", AnimeSortField.CREATED_AT, SortDirection.DESC, HomeSortBasis.Trace),
    TraceOldest("最早痕迹", AnimeSortField.CREATED_AT, SortDirection.ASC, HomeSortBasis.Trace);

    companion object {
        fun of(basis: HomeSortBasis, direction: SortDirection): HomeLibrarySort =
            entries.first { it.basis == basis && it.direction == direction }
    }
}

/** OTK-12：首页独立排序依据，不改变旧 Repository 的 CREATED_AT 语义。 */
enum class HomeSortBasis(val label: String) {
    StatusChanged("状态变更时间"), Added("添加时间"), Title("番剧名称"), Trace("痕迹时间")

}

/** 与 SQLite NOCASE 的 ASCII 大小写规则一致；非 ASCII 字符保留原文。 */
internal fun homeTitleSortKey(value: String): String = buildString(value.length) {
    value.forEach { ch -> append(if (ch in 'A'..'Z') ch.lowercaseChar() else ch) }
}
