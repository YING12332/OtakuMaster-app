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
 * OTK-09 F：搜索期间最多另外保存十组普通浏览锚点；唯一共享头部不分组。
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
            session.hasContent && session.captureAnchors, index, offset)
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
                    // 整数版本标记与旧 Saver 的首个字符串字段区分，兼容 OTK-08 状态。
                    add(3)
                    add(data.criteria?.keyword ?: "")
                    add(data.criteria?.folded ?: false)
                    add(data.criteria?.sort?.name ?: "")
                    add(data.headerOffsetPx ?: -1)
                    fun writeAnchors(anchors: Map<HomeBrowseKey, HomeBrowseAnchor>) {
                        add(anchors.size)
                        anchors.forEach { (key, anchor) ->
                            add(key.tab.name); add(key.mode.name); add(anchor.kind.name)
                            add(anchor.itemKey); add(anchor.itemIndex); add(anchor.offsetPx); add(anchor.columns)
                        }
                    }
                    writeAnchors(data.anchors)
                    writeAnchors(data.normalAnchors)
                    // OTK-12：筛选条件追加到旧格式尾部；不改变行锚点编码。
                    add(data.criteria?.filter?.mode?.name ?: "All")
                    add(ArrayList(data.criteria?.filter?.tags.orEmpty()))
                }
            },
            restore = { saved ->
                val version3 = saved.firstOrNull() == 3
                val version2 = version3 || saved.firstOrNull() == 2
                val base = if (version2) 1 else 0
                val sort = HomeLibrarySort.entries.firstOrNull { it.name == saved.getOrNull(base + 2) }
                var criteria = sort?.let { HomeBrowseCriteria(saved.getOrNull(base) as? String ?: "",
                    saved.getOrNull(base + 1) as? Boolean ?: false, it) }
                val header = (saved.getOrNull(base + 3) as? Int ?: 0).let { if (it < 0) null else it }
                fun readAnchors(start: Int, count: Int): Map<HomeBrowseKey, HomeBrowseAnchor> = buildMap {
                    if (criteria != null) for (i in start until minOf(saved.size - 6, start + count * 7) step 7) {
                        val tab = AnimeStatusTab.entries.firstOrNull { it.name == saved[i] } ?: continue
                        val mode = HomeLibraryDisplayMode.entries.firstOrNull { it.name == saved[i + 1] } ?: continue
                        val kind = HomeBrowseAnchorKind.entries.firstOrNull { it.name == saved[i + 2] } ?: continue
                        put(HomeBrowseKey(tab, mode), HomeBrowseAnchor(kind, saved[i + 3] as? String ?: "",
                            (saved[i + 4] as? Int ?: 0).coerceAtLeast(0),
                            (saved[i + 5] as? Int ?: 0).coerceAtLeast(0),
                            (saved[i + 6] as? Int ?: 1).coerceAtLeast(1)))
                    }
                }
                val count = if (version2) (saved.getOrNull(5) as? Int ?: 0).coerceIn(0, 10)
                    else ((saved.size - 4) / 7).coerceIn(0, 10)
                val anchors = readAnchors(if (version2) 6 else 4, count)
                val normalStart = 6 + count * 7
                val normal = if (version2 && !criteria?.keyword.isNullOrEmpty())
                    readAnchors(normalStart + 1, (saved.getOrNull(normalStart) as? Int ?: 0).coerceIn(0, 10))
                    else emptyMap()
                if (version3) {
                    val normalCount = (saved.getOrNull(normalStart) as? Int ?: 0).coerceIn(0, 10)
                    val filterStart = normalStart + 1 + normalCount * 7
                    criteria = criteria?.copy(filter = HomeTagFilter.restore(saved.getOrNull(filterStart + 1), saved.getOrNull(filterStart)))
                }
                HomeCategoryBrowseState(HomeBrowseSnapshot(criteria, header, anchors, normal))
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
    val state: LazyListState,
    val captureAnchors: Boolean = true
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
    feedbackKey: String,
    captureAnchors: Boolean = true
): LazyListState {
    // 只读快照转为可操作内容时，只切换锚点记录权限，不重建整个列表的滚动状态。
    val listState = remember(browse, key, criteria, rows, columns, hasContent, feedbackKey) {
        val position = resolveHomeBrowsePosition(browse.snapshot().forCriteria(criteria), key, rows, columns, hasContent)
        LazyListState(position.index, position.offsetPx)
    }
    val session = remember(listState, captureAnchors) {
        HomeBrowseSession(key, criteria, rows, columns, hasContent, feedbackKey, listState, captureAnchors)
    }
    DisposableEffect(browse, session) {
        browse.attach(session)
        onDispose { browse.detach(session) }
    }
    return session.state
}
