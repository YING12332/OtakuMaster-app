package com.example.otakumaster.ui.screens.home.model

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue

/**
 * OtakuMaster 首页交互状态快照。
 *
 * 该对象描述用户当前选择的首页条件。
 *
 * 不包含：
 *
 * 1. 数据库查询结果；
 * 2. 番剧及系列实体列表；
 * 3. Android Context；
 * 4. NavController；
 * 5. 协程任务；
 * 6. 实际滚动控制器。
 *
 * 查询状态与交互状态分离，
 * 避免页面布局变化时意外清除用户选择。
 */
@Immutable
data class HomeUiState(

    /**
     * 搜索框中的原始输入内容。
     *
     * 不在此处自动删除空格或截断文字。
     *
     * 真正创建数据库查询参数时，
     * 再根据查询规则进行处理。
     */
    val query: String = "",

    /**
     * 当前选择的番剧状态分类。
     *
     * 默认显示全部番剧。
     */
    val selectedTab: AnimeStatusTab = AnimeStatusTab.ALL,

    /**
     * 是否将具有相同系列归属的番剧
     * 合并为系列展示项目。
     *
     * 保留原有首页 folded 的业务语义。
     */
    val folded: Boolean = false,

    /** 番剧库展示方式；默认与首页 V1 草图一致。 */
    val displayMode: HomeLibraryDisplayMode = HomeLibraryDisplayMode.Grid,

    /** G-R1：排序与筛选、折叠和布局相互独立。 */
    val sortMode: HomeLibrarySort = HomeLibrarySort.Recent,
    val tagFilter: HomeTagFilter = HomeTagFilter.of()

) {

    /**
     * 是否存在有效搜索关键词。
     *
     * 仅用于界面状态判断，
     * 不修改 query 中保存的原始输入。
     */
    val hasQuery: Boolean
        get() = query.isNotBlank()

    /**
     * 当前是否使用了指定状态分类。
     */
    val hasStatusFilter: Boolean
        get() = selectedTab != AnimeStatusTab.ALL

    /**
     * 当前是否存在搜索或状态筛选条件。
     *
     * folded 属于内容组织方式，
     * 不视为减少查询结果的筛选条件。
     */
    val hasActiveFilter: Boolean
        get() = hasQuery || hasStatusFilter || tagFilter.active
}

/**
 * OtakuMaster 首页交互状态控制器。
 *
 * 将首页交互状态集中管理，
 * 使页面布局组件不需要分别持有
 * 搜索、分类及折叠状态。
 *
 * 当前阶段不强制引入 ViewModel。
 *
 * 数据查询和具体业务操作仍由
 * 对应业务组件或后续状态持有者负责。
 */
@Stable
class HomeState internal constructor(

    initialState: HomeUiState

) {

    /**
     * 当前首页完整交互状态。
     *
     * 使用不可变快照统一更新，
     * 避免多个独立状态之间出现不一致。
     */
    var uiState by mutableStateOf(initialState)
        private set

    /**
     * 当前搜索框输入内容。
     */
    val query: String
        get() = uiState.query

    /**
     * 当前状态分类。
     */
    val selectedTab: AnimeStatusTab
        get() = uiState.selectedTab

    /**
     * 当前系列折叠状态。
     */
    val folded: Boolean
        get() = uiState.folded

    /** 当前番剧库展示方式，与首页视图选择相互独立。 */
    val displayMode: HomeLibraryDisplayMode
        get() = uiState.displayMode

    /** 仅更新展示方式，不清除搜索、分类或折叠状态。 */
    fun updateDisplayMode(displayMode: HomeLibraryDisplayMode) {
        if (uiState.displayMode == displayMode) return
        uiState = uiState.copy(displayMode = displayMode)
    }

    val sortMode: HomeLibrarySort
        get() = uiState.sortMode

    val tagFilter: HomeTagFilter get() = uiState.tagFilter

    fun applySortFilter(settings: HomeSortFilterSettings) {
        uiState = uiState.copy(sortMode = settings.sort, tagFilter = settings.filter)
    }

    /** 排序更新不清空查询、分类、折叠或布局。 */
    fun updateSortMode(sortMode: HomeLibrarySort) {
        if (uiState.sortMode != sortMode) uiState = uiState.copy(sortMode = sortMode)
    }

    /**
     * 更新搜索输入。
     *
     * 保留用户输入的原始内容。
     */
    fun updateQuery(query: String) {

        if (uiState.query == query) {
            return
        }

        uiState = uiState.copy(
            query = query
        )
    }

    /**
     * 清空搜索输入。
     *
     * 不改变状态分类及系列折叠方式。
     */
    fun clearQuery() {

        updateQuery("")
    }

    /**
     * 更新状态分类。
     *
     * 不主动清除搜索内容，
     * 允许搜索条件与状态分类同时生效。
     */
    fun updateSelectedTab(
        selectedTab: AnimeStatusTab
    ) {

        if (uiState.selectedTab == selectedTab) {
            return
        }

        uiState = uiState.copy(
            selectedTab = selectedTab
        )
    }

    /**
     * 更新系列折叠状态。
     */
    fun updateFolded(folded: Boolean) {

        if (uiState.folded == folded) {
            return
        }

        uiState = uiState.copy(
            folded = folded
        )
    }

    /**
     * 切换系列折叠状态。
     */
    fun toggleFolded() {

        updateFolded(
            folded = !uiState.folded
        )
    }

    /**
     * 清除搜索及状态筛选条件。
     *
     * 保留用户选择的系列折叠方式。
     */
    fun clearFilters() {

        uiState = uiState.copy(

            query = "",

            selectedTab = AnimeStatusTab.ALL
        )
    }

    /**
     * 将首页恢复为默认交互状态。
     *
     * 注意：
     *
     * 该操作会同时清除搜索、状态分类
     * 及系列折叠状态。展示方式也恢复为默认网格。
     *
     * 不应该在普通重组、横竖屏切换、
     * 导航形式变化或数据刷新时自动调用。
     */
    fun reset() {

        uiState = HomeUiState()
    }

    companion object {

        /**
         * 首页交互状态保存器。
         *
         * 只保存必要的小型交互数据，
         * 不保存数据库实体及查询结果。
         *
         * 状态分类使用枚举名称保存，
         * 避免依赖枚举 ordinal。
         *
         * 如果未来枚举顺序发生变化，
         * 已保存的分类状态仍可以正确恢复。
         */
        val Saver: Saver<HomeState, Any> =
            listSaver(

                save = { state ->

                    listOf(

                        state.query,

                        state.selectedTab.name,

                        state.folded,

                        state.displayMode.name,

                        state.sortMode.name,
                        state.tagFilter.mode.name,
                        ArrayList(state.tagFilter.tags)
                    )
                },

                restore = { saved ->

                    val query =
                        saved.getOrNull(0) as? String ?: ""

                    val tabName =
                        saved.getOrNull(1) as? String

                    val selectedTab =
                        AnimeStatusTab.entries.firstOrNull {
                            it.name == tabName
                        } ?: AnimeStatusTab.ALL

                    val folded =
                        saved.getOrNull(2) as? Boolean ?: false

                    // 兼容 C2 保存的三字段数据；缺失或未知值回退到网格。
                    val displayMode = HomeLibraryDisplayMode.entries.firstOrNull {
                        it.name == (saved.getOrNull(3) as? String)
                    } ?: HomeLibraryDisplayMode.Grid

                    // 兼容 D4 的四字段 Saver；缺失或未知排序回退到最近更新。
                    val sortMode = HomeLibrarySort.entries.firstOrNull {
                        it.name == (saved.getOrNull(4) as? String)
                    } ?: HomeLibrarySort.Recent

                    HomeState(
                        initialState = HomeUiState(

                            query = query,

                            selectedTab = selectedTab,

                            folded = folded,

                            displayMode = displayMode,
                            sortMode = sortMode,
                            tagFilter = HomeTagFilter.restore(saved.getOrNull(6), saved.getOrNull(5))
                        )
                    )
                }
            )
    }
}

/**
 * 创建并保存首页交互状态。
 *
 * 支持普通重组、配置变化以及
 * Android 可保存状态恢复机制。
 *
 * initialState 只用于首次创建状态，
 * 或不存在可恢复状态时的初始化。
 *
 * 不应在每次数据查询完成后
 * 重新创建 HomeState。
 */
@Composable
fun rememberHomeState(

    initialState: HomeUiState = HomeUiState()

): HomeState {

    return rememberSaveable(

        saver = HomeState.Saver

    ) {

        HomeState(
            initialState = initialState
        )
    }
}

/**
 * 首页内容当前状态。
 *
 * Loading：
 * 当前尚无可供展示的查询结果。
 *
 * Content：
 * 已经存在有效的非空查询结果。
 *
 * Empty：
 * 查询成功，但没有匹配内容。
 *
 * Error：
 * 当前查询失败。
 *
 * 注意：
 *
 * 正常协程取消不属于 Error。
 */
enum class HomeContentStatus {

    Loading,

    Content,

    Empty,

    Error
}

/**
 * 首页空内容原因。
 *
 * 用于区分首次使用时没有收藏，
 * 与搜索或分类没有匹配结果的场景。
 */
enum class HomeEmptyReason {

    /**
     * 当前没有实际可供展示的收藏内容。
     *
     * 应当在确认查询范围足够时使用，
     * 不能仅凭某个分类为空就认定收藏库为空。
     */
    LibraryEmpty,

    /**
     * 当前搜索或筛选条件没有匹配结果。
     */
    NoMatchingResults
}

/**
 * 首页内容状态。
 *
 * 使用泛型承载后续实际列表项目，
 * 不直接依赖 HomeListItem、AnimeEntity
 * 或其他具体数据库实体类型。
 *
 * 数据查询完成后，
 * 应通过一次状态更新同时提交结果及统计数据。
 *
 * @param T 实际需要展示的列表项目类型
 */
data class HomeContentUiState<T>(

    /**
     * 当前内容状态。
     */
    val status: HomeContentStatus =
        HomeContentStatus.Loading,

    /**
     * 当前可以展示的列表项目。
     *
     * 调用方应传入独立的列表快照，
     * 不应在状态提交后原地修改列表。
     */
    val items: List<T> = emptyList(),

    /**
     * 当前查询条件下的番剧数量。
     *
     * 保留原有按查询结果统计的语义。
     */
    val animeCount: Int = 0,

    /**
     * 当前查询条件下的作品分组数量。
     *
     * 继承原有首页的统计口径：
     *
     * 不同系列归属数量
     * +
     * 无系列归属的独立番剧数量。
     *
     * 该数量不等同于数据库中的实际系列总数。
     *
     * 后续 OTK-08、OTK-11 可以进一步
     * 明确统计名称及业务语义。
     */
    val groupCount: Int = 0,

    /**
     * 是否正在重新查询或刷新现有内容。
     *
     * 如果已有有效内容，
     * 可以保留原内容并显示轻量刷新反馈，
     * 不需要立即清空整个页面。
     */
    val isRefreshing: Boolean = false,

    /**
     * 查询失败时的错误说明。
     */
    val errorMessage: String? = null,

    /**
     * 空内容原因。
     *
     * 只有 Empty 状态允许使用。
     */
    val emptyReason: HomeEmptyReason? = null

) {

    init {

        require(animeCount >= 0) {
            "animeCount 不能小于 0"
        }

        require(groupCount >= 0) {
            "groupCount 不能小于 0"
        }

        require(
            groupCount <= animeCount
        ) {
            "groupCount 不能大于 animeCount"
        }

        when (status) {

            HomeContentStatus.Loading -> {

                require(items.isEmpty()) {
                    "Loading 状态不应包含旧列表项目"
                }

                require(
                    animeCount == 0 &&
                            groupCount == 0
                ) {
                    "首次加载状态不应包含旧统计数据"
                }

                require(!isRefreshing) {
                    "Loading 与 isRefreshing 不应同时使用"
                }

                require(errorMessage == null)

                require(emptyReason == null)
            }

            HomeContentStatus.Content -> {

                require(items.isNotEmpty()) {
                    "Content 状态必须包含有效列表项目"
                }

                require(animeCount > 0) {
                    "Content 状态必须具有有效番剧数量"
                }

                require(emptyReason == null)

                require(
                    errorMessage == null ||
                            !isRefreshing
                ) {
                    "刷新过程中不应保留上一次错误说明"
                }
            }

            HomeContentStatus.Empty -> {

                require(items.isEmpty()) {
                    "Empty 状态不应包含列表项目"
                }

                require(
                    animeCount == 0 &&
                            groupCount == 0
                ) {
                    "Empty 状态的统计数量必须为 0"
                }

                require(emptyReason != null) {
                    "Empty 状态必须提供空内容原因"
                }

                require(errorMessage == null)
            }

            HomeContentStatus.Error -> {

                require(!errorMessage.isNullOrBlank()) {
                    "Error 状态必须提供错误说明"
                }

                require(!isRefreshing) {
                    "Error 状态不能同时处于刷新过程"
                }

                require(emptyReason == null)

                require(items.isEmpty()) {
                    "完整错误状态不应包含列表项目"
                }

                require(
                    animeCount == 0 &&
                            groupCount == 0
                ) {
                    "完整错误状态不应保留旧统计数据"
                }
            }
        }
    }

    /**
     * 是否处于首次加载状态。
     */
    val isLoading: Boolean
        get() = status == HomeContentStatus.Loading

    /**
     * 是否存在可展示内容。
     */
    val hasContent: Boolean
        get() = status == HomeContentStatus.Content

    /**
     * 是否为空内容状态。
     */
    val isEmpty: Boolean
        get() = status == HomeContentStatus.Empty

    /**
     * 是否处于完整错误状态。
     */
    val hasBlockingError: Boolean
        get() = status == HomeContentStatus.Error

    /**
     * 是否存在刷新失败等非阻断性错误。
     *
     * 这种情况下仍然允许展示已有内容。
     */
    val hasNonBlockingError: Boolean
        get() = hasContent &&
                !errorMessage.isNullOrBlank()

    /**
     * 是否正在执行查询。
     */
    val isBusy: Boolean
        get() = isLoading || isRefreshing

    companion object {

        /**
         * 创建首次加载状态。
         */
        fun <T> loading(): HomeContentUiState<T> {

            return HomeContentUiState(
                status = HomeContentStatus.Loading
            )
        }

        /**
         * 创建具有有效内容的状态。
         */
        fun <T> content(

            items: List<T>,

            animeCount: Int,

            groupCount: Int

        ): HomeContentUiState<T> {

            return HomeContentUiState(

                status = HomeContentStatus.Content,

                items = items.toList(),

                animeCount = animeCount,

                groupCount = groupCount
            )
        }

        /**
         * 创建查询成功但没有内容的状态。
         */
        fun <T> empty(

            reason: HomeEmptyReason

        ): HomeContentUiState<T> {

            return HomeContentUiState(

                status = HomeContentStatus.Empty,

                emptyReason = reason
            )
        }

        /**
         * 创建没有可用内容的查询错误状态。
         */
        fun <T> error(

            message: String

        ): HomeContentUiState<T> {

            return HomeContentUiState(

                status = HomeContentStatus.Error,

                errorMessage = message.ifBlank {
                    "加载失败"
                }
            )
        }
    }
}
