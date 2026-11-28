package com.example.otakumaster.ui.screens.home.model

import com.example.otakumaster.data.query.AnimeSortField
import com.example.otakumaster.data.query.SortDirection

/** G-R1：只使用现有 Repository 白名单排序字段和方向。 */
enum class HomeLibrarySort(
    val label: String,
    val field: AnimeSortField,
    val direction: SortDirection
) {
    Recent("最近更新", AnimeSortField.CREATED_AT, SortDirection.DESC),
    Oldest("最早更新", AnimeSortField.CREATED_AT, SortDirection.ASC),
    NameAscending("名称 A–Z", AnimeSortField.TITLE, SortDirection.ASC),
    NameDescending("名称 Z–A", AnimeSortField.TITLE, SortDirection.DESC)
}

/** 与 SQLite NOCASE 的 ASCII 大小写规则一致；非 ASCII 字符保留原文。 */
internal fun homeTitleSortKey(value: String): String = buildString(value.length) {
    value.forEach { ch -> append(if (ch in 'A'..'Z') ch.lowercaseChar() else ch) }
}
