package com.example.otakumaster.ui.screens.home.search

/** E/G：只把与当前请求相符的 Ready 当作真实结果；旧快照可以展示但不可操作或写锚点。 */
data class HomeSearchPresentation(
    val request: HomeSearchRequest,
    val displayed: HomeSearchResult?,
    val ready: Boolean,
    val showProgress: Boolean,
    val failed: Boolean
) {
    val stale: Boolean get() = !ready && displayed != null
    val countsText: String get() {
        val result = displayed ?: return ""
        val prefix = when {
            stale -> "上次结果 · 番剧"
            request.keyword.isNotEmpty() -> "搜索结果"
            else -> "番剧"
        }
        return "$prefix ${result.animeCount} 部 · 系列 ${result.seriesCount} 个"
    }
    val emptyMessage: String get() = if (stale) "上次结果为空" else when (displayed?.emptyReason) {
        HomeSearchEmptyReason.LibraryEmpty -> "暂无番剧"
        HomeSearchEmptyReason.CategoryEmpty -> "当前分类暂无番剧"
        HomeSearchEmptyReason.NoMatchingResults -> "未找到匹配的番剧"
        null -> "没有符合条件的番剧"
    }
    val progressMessage: String get() = if (request.keyword.isNotEmpty()) "正在搜索…" else "正在更新…"
    val errorMessage: String get() = if (request.keyword.isNotEmpty()) "搜索失败，请重试" else "加载失败，请重试"

    companion object {
        fun from(state: HomeSearchUiState, expected: HomeSearchRequest): HomeSearchPresentation {
            val displayed = when (state) {
                is HomeSearchUiState.Ready -> state.result
                is HomeSearchUiState.Pending -> state.previous
                is HomeSearchUiState.Failed -> state.previous
            }
            val current = state.request == expected
            return HomeSearchPresentation(expected, displayed,
                ready = current && state is HomeSearchUiState.Ready,
                showProgress = !(current && state is HomeSearchUiState.Failed) &&
                    (displayed == null || (current && state is HomeSearchUiState.Pending && state.showProgress)),
                failed = current && state is HomeSearchUiState.Failed)
        }
    }
}
