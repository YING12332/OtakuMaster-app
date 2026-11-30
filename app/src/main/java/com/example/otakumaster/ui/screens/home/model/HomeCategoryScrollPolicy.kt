package com.example.otakumaster.ui.screens.home.model

/** OTK-08 D：仅保存小型滚动锚点，不保存实体、查询结果或协程。 */
data class HomeBrowseKey(val tab: AnimeStatusTab, val mode: HomeLibraryDisplayMode)

/** 搜索、排序或聚合改变时，旧的作品位置不再属于当前浏览条件。 */
data class HomeBrowseCriteria(val keyword: String, val folded: Boolean, val sort: HomeLibrarySort, val filter: HomeTagFilter = HomeTagFilter.of())

/** null headerOffsetPx 表示共享头部已完全滚出；非 null 表示露出程度。 */
data class HomeBrowseSnapshot(
    val criteria: HomeBrowseCriteria? = null,
    val headerOffsetPx: Int? = 0,
    val anchors: Map<HomeBrowseKey, HomeBrowseAnchor> = emptyMap(),
    // OTK-09 F：搜索期间暂存普通浏览的十组锚点；不保留历史搜索词。
    val normalAnchors: Map<HomeBrowseKey, HomeBrowseAnchor> = emptyMap()
) {
    fun forCriteria(next: HomeBrowseCriteria): HomeBrowseSnapshot {
        val old = criteria
        if (old == next) return this
        // 排序或聚合改变会影响两组正文的排列，统一失效，头部始终独立。
        if (old == null || old.folded != next.folded || old.sort != next.sort || old.filter != next.filter) {
            return copy(criteria = next, anchors = emptyMap(), normalAnchors = emptyMap())
        }
        return when {
            old.keyword.isEmpty() && next.keyword.isNotEmpty() ->
                copy(criteria = next, anchors = emptyMap(), normalAnchors = anchors)
            next.keyword.isEmpty() ->
                copy(criteria = next, anchors = normalAnchors, normalAnchors = emptyMap())
            else -> copy(criteria = next, anchors = emptyMap())
        }
    }
}

enum class HomeBrowseAnchorKind { Start, Counts, Item }

data class HomeBrowseAnchor(
    val kind: HomeBrowseAnchorKind = HomeBrowseAnchorKind.Start,
    val itemKey: String = "",
    val itemIndex: Int = 0,
    val offsetPx: Int = 0,
    val columns: Int = 1
)

data class HomeBrowsePosition(val index: Int, val offsetPx: Int = 0)

/**
 * 正式 LazyColumn 的固定前缀：共享头部(0)、吸顶工具(1)、数量(2)、作品行(3+)。
 * 加载及错误反馈只有头部和工具相同；不使用它们的索引覆盖真实作品位置。
 */
internal const val HOME_BROWSE_HEADER_INDEX = 0
internal const val HOME_BROWSE_PIN_INDEX = 1
internal const val HOME_BROWSE_COUNTS_INDEX = 2
internal const val HOME_BROWSE_FIRST_ROW = 3

/**
 * 共享头部优先：如果仍可见，保留其偏移而非跳到深处的作品。
 * 已吸顶时优先恢复稳定作品 ID；删番或系列消失后才使用旧作品序号。
 * 网格换列时找包含该作品的新行，偏移归零，避免旧行像素高度造成跳行。
 */
fun resolveHomeBrowsePosition(
    snapshot: HomeBrowseSnapshot,
    key: HomeBrowseKey,
    rows: List<List<String>>,
    columns: Int,
    hasContent: Boolean
): HomeBrowsePosition {
    snapshot.headerOffsetPx?.let { return HomeBrowsePosition(HOME_BROWSE_HEADER_INDEX, it.coerceAtLeast(0)) }
    if (!hasContent || rows.isEmpty()) return HomeBrowsePosition(HOME_BROWSE_PIN_INDEX)
    val anchor = snapshot.anchors[key] ?: return HomeBrowsePosition(HOME_BROWSE_PIN_INDEX)
    return when (anchor.kind) {
        HomeBrowseAnchorKind.Start -> HomeBrowsePosition(HOME_BROWSE_PIN_INDEX)
        HomeBrowseAnchorKind.Counts -> HomeBrowsePosition(HOME_BROWSE_COUNTS_INDEX, anchor.offsetPx.coerceAtLeast(0))
        HomeBrowseAnchorKind.Item -> {
            val byKey = rows.indexOfFirst { anchor.itemKey in it }
            val parentKey = if (byKey < 0) homeSeriesParentKey(anchor.itemKey) else null
            val parentRow = if (parentKey != null) rows.indexOfFirst { parentKey in it } else -1
            val rowIndex = if (byKey >= 0) byKey else if (parentRow >= 0) parentRow else {
                var remaining = anchor.itemIndex.coerceAtLeast(0)
                var found = rows.lastIndex
                for (i in rows.indices) {
                    if (remaining < rows[i].size) { found = i; break }
                    remaining -= rows[i].size
                }
                found
            }
            HomeBrowsePosition(HOME_BROWSE_FIRST_ROW + rowIndex,
                if (byKey >= 0 && anchor.columns == columns) anchor.offsetPx.coerceAtLeast(0) else 0)
        }
    }
}

/**
 * 只记录已测量且属于本次显示会话的滚动位置。
 * 头部尚露出时不覆盖目标分类以前保存的深处锚点；真实正文开始滚动后再更新。
 * 空列表及反馈只记录共享头部，不破坏可能在刷新后恢复的作品锚点。
 */
fun captureHomeBrowsePosition(
    snapshot: HomeBrowseSnapshot,
    key: HomeBrowseKey,
    rows: List<List<String>>,
    columns: Int,
    hasContent: Boolean,
    index: Int,
    offsetPx: Int
): HomeBrowseSnapshot {
    val offset = offsetPx.coerceAtLeast(0)
    if (index <= HOME_BROWSE_HEADER_INDEX) return snapshot.copy(headerOffsetPx = offset)
    val pinned = snapshot.copy(headerOffsetPx = null)
    if (!hasContent || rows.isEmpty()) return pinned
    val anchor = when (index) {
        HOME_BROWSE_PIN_INDEX -> HomeBrowseAnchor()
        HOME_BROWSE_COUNTS_INDEX -> HomeBrowseAnchor(HomeBrowseAnchorKind.Counts, offsetPx = offset)
        else -> {
            val rowIndex = index - HOME_BROWSE_FIRST_ROW
            val row = rows.getOrNull(rowIndex) ?: return pinned // 尾部补足空间不是作品。
            val first = row.firstOrNull() ?: return pinned
            HomeBrowseAnchor(HomeBrowseAnchorKind.Item, first,
                rows.take(rowIndex).sumOf { it.size }, offset, columns)
        }
    }
    return pinned.copy(anchors = pinned.anchors + (key to anchor))
}
