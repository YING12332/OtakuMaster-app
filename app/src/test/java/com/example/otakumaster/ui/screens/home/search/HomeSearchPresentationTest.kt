package com.example.otakumaster.ui.screens.home.search

import org.junit.Assert.*
import org.junit.Test

/** E/G：避免重组与控制器请求提交之间的旧结果冒充新结果。 */
class HomeSearchPresentationTest {
    private val normal = HomeSearchRequest.fromRaw()
    private val search = HomeSearchRequest.fromRaw("xrcx")
    private fun result(request: HomeSearchRequest = normal, library: Int = 20, category: Int = 20, hits: Int = 5) =
        HomeSearchResult(request, emptyList(), library, category, hits, hits)
    @Test fun readyCurrentIsUsable() {
        val p = HomeSearchPresentation.from(HomeSearchUiState.Ready(result(search)), search)
        assertTrue(p.ready); assertFalse(p.stale); assertFalse(p.showProgress)
        assertEquals("搜索结果 5 部 · 分组 5 个", p.countsText)
    }
    @Test fun mismatchReadyIsStaleImmediately() {
        val old = result()
        val p = HomeSearchPresentation.from(HomeSearchUiState.Ready(old), search)
        assertFalse(p.ready); assertTrue(p.stale); assertFalse(p.showProgress)
        assertTrue(old === p.displayed)
        assertTrue(p.countsText.startsWith("上次结果"))
    }
    @Test fun pendingWithoutOldResultHasImmediateFeedback() {
        val p = HomeSearchPresentation.from(HomeSearchUiState.Pending(search, null, HomeSearchStage.Data, true), search)
        assertFalse(p.ready); assertNull(p.displayed); assertTrue(p.showProgress)
    }
    @Test fun pendingKeepsPreviousWithoutForcingProgress() {
        val old = result()
        val p = HomeSearchPresentation.from(HomeSearchUiState.Pending(search, old, HomeSearchStage.Matching, false), search)
        assertTrue(p.stale); assertFalse(p.showProgress); assertTrue(old === p.displayed)
    }
    @Test fun slowPendingExposesProgress() {
        val p = HomeSearchPresentation.from(HomeSearchUiState.Pending(search, result(), HomeSearchStage.Matching, true), search)
        assertTrue(p.showProgress); assertEquals("正在搜索…", p.progressMessage)
    }
    @Test fun failedWithOldResultDoesNotBecomeReady() {
        val p = HomeSearchPresentation.from(HomeSearchUiState.Failed(search, result(), HomeSearchStage.Matching, IllegalStateException()), search)
        assertTrue(p.failed); assertTrue(p.stale); assertFalse(p.ready)
        assertEquals("搜索失败，请重试", p.errorMessage)
    }
    @Test fun mismatchedFailureDoesNotExposeOldError() {
        val p = HomeSearchPresentation.from(HomeSearchUiState.Failed(normal, result(), HomeSearchStage.Data, IllegalStateException()), search)
        assertFalse(p.failed); assertTrue(p.stale)
    }
    @Test fun staleEmptyIsNotCurrentNoResults() {
        val p = HomeSearchPresentation.from(HomeSearchUiState.Pending(search, result(hits = 0), HomeSearchStage.Matching, false), search)
        assertEquals("上次结果为空", p.emptyMessage)
    }
    @Test fun emptyReasonsAreDistinct() {
        fun message(r: HomeSearchResult) = HomeSearchPresentation.from(HomeSearchUiState.Ready(r), r.request).emptyMessage
        assertEquals("暂无番剧", message(result(search, 0, 0, 0)))
        assertEquals("当前分类暂无番剧", message(result(search, 20, 0, 0)))
        assertEquals("未找到匹配的番剧", message(result(search, 20, 10, 0)))
    }
    @Test fun normalCountsPreserveExistingCopy() {
        val p = HomeSearchPresentation.from(HomeSearchUiState.Ready(result()), normal)
        assertEquals("番剧 5 部 · 分组 5 个", p.countsText)
    }
}
