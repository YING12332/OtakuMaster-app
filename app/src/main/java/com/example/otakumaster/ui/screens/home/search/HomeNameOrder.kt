package com.example.otakumaster.ui.screens.home.search

import com.example.otakumaster.core.search.AnimeSearchDocument
import com.example.otakumaster.core.search.TokenKind
import com.example.otakumaster.data.query.HomeSearchRecord
import com.example.otakumaster.data.query.SortDirection
import com.example.otakumaster.ui.screens.home.model.HomeLibrarySort
import com.example.otakumaster.ui.screens.home.model.HomeSortBasis

/** 中文逐字取确定的首字母；英文保留全部字母。未知汉字保留原字符。 */
internal data class HomeNameKey(val letters: String, val hasHan: Boolean, val normalized: String) {
    companion object {
        fun from(document: AnimeSearchDocument): HomeNameKey {
            val source = document.normalizedTitle
            var position = 0
            var han = false
            val key = buildString(source.length) {
                for (token in document.tokens) {
                    if (token.kind != TokenKind.Han) continue
                    han = true
                    append(source, position, token.start)
                    val reading = token.readings.firstOrNull()
                    if (reading == null) append(token.text) else append(reading[0])
                    position = token.end
                }
                append(source, position, source.length)
            }
            return HomeNameKey(key, han, source)
        }
    }
}

private fun scalarCompare(a: String, b: String): Int {
    var i = 0; var j = 0
    while (i < a.length && j < b.length) {
        val ac = a.codePointAt(i); val bc = b.codePointAt(j)
        if (ac != bc) return ac.compareTo(bc)
        i += Character.charCount(ac); j += Character.charCount(bc)
    }
    return (a.length - i).compareTo(b.length - j)
}

private fun directed(order: Int, asc: Boolean): Int = if (asc) order else -order.compareTo(0)

/** 只反转主键及原名比较；同键非汉字标题优先、稳定 ID 永远升序。 */
internal fun compareHomeNames(a: HomeNameKey, b: HomeNameKey, aId: String, bId: String, asc: Boolean): Int {
    val primary = scalarCompare(a.letters, b.letters)
    if (primary != 0) return directed(primary, asc)
    val language = a.hasHan.compareTo(b.hasHan)
    if (language != 0) return language
    val original = scalarCompare(a.normalized, b.normalized)
    return if (original != 0) directed(original, asc) else aId.compareTo(bId)
}

internal fun compareHomeTimes(a: HomeSearchRecord, b: HomeSearchRecord, sort: HomeLibrarySort): Int {
    fun time(r: HomeSearchRecord): Long? = when (sort.basis) {
        HomeSortBasis.Added -> r.createdAt
        HomeSortBasis.Trace -> r.latestTraceAt
        HomeSortBasis.StatusChanged -> r.effectiveUpdatedAt
        HomeSortBasis.Title -> error("Title uses name keys")
    }
    val at = time(a); val bt = time(b)
    // 无痕迹始终置底，不能反转 null 的顺序。
    val order = when {
        at == null && bt == null -> 0
        at == null -> 1
        bt == null -> -1
        else -> directed(at.compareTo(bt), sort.direction == SortDirection.ASC)
    }
    return if (order != 0) order else a.id.compareTo(b.id)
}
