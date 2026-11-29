package com.example.otakumaster.ui.screens.home.model

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable

/**
 * OTK-08 D：五种分类 × 两种展示方式的独立锚点，以及唯一共享头部状态。
 * 仅保存当前有效搜索/排序/折叠条件下最多十组小型锚点，不缓存十份数据库结果。
 * 在同一个 UI 线程内使用。存储不是用于驱动重组的状态，实际滚动由 LazyListState 承担。
 */
class HomeCategoryBrowseState internal constructor(
    private var stored: HomeBrowseSnapshot = HomeBrowseSnapshot()
) {
    private var active: HomeBrowseSession? = null

    // 读取最新已测量位置。旧会话未测量或已经离开时仍保留已保存的锚点。
    fun snapshot(): HomeBrowseSnapshot {
        val session = active ?: return stored
        val index = session.state.firstVisibleItemIndex
        val offset = session.state.firstVisibleItemScrollOffset
        val visible = session.state.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
            ?: return stored
        // 不把上一个数据集的布局信息当成本次数据集；反馈和尾部也有各自的 key。
        if (visible.key != session.expectedKey(index)) return stored
        return captureHomeBrowsePosition(stored, session.key, session.rows, session.columns,
            session.hasContent, index, offset)
    }

    internal fun attach(session: HomeBrowseSession) {
        stored = snapshot().forCriteria(session.criteria)
        active = session
    }

    internal fun detach(session: HomeBrowseSession) {
        if (active !== session) return
        stored = snapshot()
        active = null
    }

    companion object {
        /** Android 保存状态只含基础类型；枚举名稳定、未知字段安全忽略。 */
        val Saver: Saver<HomeCategoryBrowseState, Any> = listSaver(
            save = { state ->
                val data = state.snapshot()
                buildList<Any> {
                    add(data.criteria?.keyword ?: "")
                    add(data.criteria?.folded ?: false)
                    add(data.criteria?.sort?.name ?: "")
                    add(data.headerOffsetPx ?: -1)
                    data.anchors.forEach { (key, anchor) ->
                        add(key.tab.name); add(key.mode.name); add(anchor.kind.name)
                        add(anchor.itemKey); add(anchor.itemIndex); add(anchor.offsetPx); add(anchor.columns)
                    }
                }
            },
            restore = { saved ->
                val sort = HomeLibrarySort.entries.firstOrNull { it.name == saved.getOrNull(2) }
                val criteria = sort?.let { HomeBrowseCriteria(saved.getOrNull(0) as? String ?: "",
                    saved.getOrNull(1) as? Boolean ?: false, it) }
                val header = (saved.getOrNull(3) as? Int ?: 0).let { if (it < 0) null else it }
                val anchors = buildMap<HomeBrowseKey, HomeBrowseAnchor> {
                    if (criteria != null) for (i in 4 until saved.size - 6 step 7) {
                        val tab = AnimeStatusTab.entries.firstOrNull { it.name == saved[i] } ?: continue
                        val mode = HomeLibraryDisplayMode.entries.firstOrNull { it.name == saved[i + 1] } ?: continue
                        val kind = HomeBrowseAnchorKind.entries.firstOrNull { it.name == saved[i + 2] } ?: continue
                        put(HomeBrowseKey(tab, mode), HomeBrowseAnchor(kind, saved[i + 3] as? String ?: "",
                            (saved[i + 4] as? Int ?: 0).coerceAtLeast(0),
                            (saved[i + 5] as? Int ?: 0).coerceAtLeast(0),
                            (saved[i + 6] as? Int ?: 1).coerceAtLeast(1)))
                    }
                }
                HomeCategoryBrowseState(HomeBrowseSnapshot(criteria, header, anchors))
            }
        )
    }
}

internal class HomeBrowseSession(
    val key: HomeBrowseKey,
    val criteria: HomeBrowseCriteria,
    val rows: List<List<String>>,
    val columns: Int,
    val hasContent: Boolean,
    val feedbackKey: String,
    val state: LazyListState
) {
    fun expectedKey(index: Int): String? = when (index) {
        HOME_BROWSE_HEADER_INDEX -> "home_header"
        HOME_BROWSE_PIN_INDEX -> "home_library_controls"
        else -> if (!hasContent) {
            if (index == HOME_BROWSE_COUNTS_INDEX) feedbackKey else "home_minimum_scroll_tail"
        } else when (index) {
            HOME_BROWSE_COUNTS_INDEX -> "home_counts"
            else -> rows.getOrNull(index - HOME_BROWSE_FIRST_ROW)?.firstOrNull()?.let {
                "${key.mode.name}_row_$it"
            } ?: if (rows.isEmpty() && index == HOME_BROWSE_FIRST_ROW) "home_empty" else "home_minimum_scroll_tail"
        }
    }
}

@Composable
fun rememberHomeCategoryBrowseState(): HomeCategoryBrowseState =
    rememberSaveable(saver = HomeCategoryBrowseState.Saver) { HomeCategoryBrowseState() }

/**
 * 新数据集在首次测量前就取得正确的初始索引，而不是先画顶部再异步滚动。
 * Loading/Error 使用独立临时控制器；相同数据集刷新（行 ID 未变）不重建控制器。
 * 不改变 LazyColumn 本身及 stickyHeader 的 composition key，搜索/工具仍只有一份。
 */
@Composable
internal fun rememberHomeCategoryFeedState(
    browse: HomeCategoryBrowseState,
    key: HomeBrowseKey,
    criteria: HomeBrowseCriteria,
    rows: List<List<String>>,
    columns: Int,
    hasContent: Boolean,
    feedbackKey: String
): LazyListState {
    val session = remember(browse, key, criteria, rows, columns, hasContent, feedbackKey) {
        val position = resolveHomeBrowsePosition(browse.snapshot().forCriteria(criteria), key, rows, columns, hasContent)
        HomeBrowseSession(key, criteria, rows, columns, hasContent, feedbackKey,
            LazyListState(position.index, position.offsetPx))
    }
    DisposableEffect(browse, session) {
        browse.attach(session)
        onDispose { browse.detach(session) }
    }
    return session.state
}
