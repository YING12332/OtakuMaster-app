package com.example.otakumaster.ui.screens.home.search

import com.example.otakumaster.core.search.SearchDocumentBuilder
import com.example.otakumaster.core.search.pinyin.PinyinProvider
import com.example.otakumaster.data.query.HomeSearchRecord
import com.example.otakumaster.ui.screens.home.model.AnimeStatusTab
import com.example.otakumaster.ui.screens.home.model.HomeLibrarySort
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.junit.Assert.*
import org.junit.Test

/** 使用真实协程调度与可控 gate；不访问正式数据库，不依赖新增测试库。 */
class HomeSearchControllerTest {
    private fun row(id: String, title: String = "Fate", status: String = "plan") =
        HomeSearchRecord(id, title, status, null, null, 1, 1)
    private fun index() = HomeSearchIndex(SearchDocumentBuilder(PinyinProvider { emptyList() }))
    private fun req(raw: String = "", tab: AnimeStatusTab = AnimeStatusTab.ALL,
                    fold: Boolean = false, sort: HomeLibrarySort = HomeLibrarySort.Recent) =
        HomeSearchRequest.fromRaw(raw, tab, fold, sort)
    private suspend fun HomeSearchController.ready(predicate: (HomeSearchResult) -> Boolean = { true }): HomeSearchResult =
        withTimeout(5_000) { state.filterIsInstance<HomeSearchUiState.Ready>().first { predicate(it.result) }.result }
    private suspend fun HomeSearchController.failure(): HomeSearchUiState.Failed =
        withTimeout(5_000) { state.filterIsInstance<HomeSearchUiState.Failed>().first() }
    private suspend fun <T> gate(gate: CompletableDeferred<T>): T = withTimeout(5_000) { gate.await() }

    @Test fun initialLoadAndInputDoNotResubscribe() = runBlocking {
        val rows = MutableStateFlow(listOf(row("1"), row("2", "Other", "watching")))
        var subscriptions = 0
        val c = HomeSearchController(this, { subscriptions++; rows }, index()::prepare)
        try {
            assertEquals(2, c.ready().animeCount)
            c.updateRequest(req("fate")); assertEquals(1, c.ready { it.request.keyword == "fate" }.animeCount)
            c.updateRequest(req("fate", AnimeStatusTab.WATCHING)); assertEquals(0, c.ready { it.request.tab == AnimeStatusTab.WATCHING }.animeCount)
            c.updateRequest(req("", fold = true, sort = HomeLibrarySort.NameAscending)); assertEquals(2, c.ready { it.request.folded }.animeCount)
            assertEquals(1, subscriptions)
        } finally { c.close() }
    }
    @Test fun equivalentKeywordDoesNotRestartMatching() = runBlocking {
        var calls = 0
        val c = HomeSearchController(this, { flowOf(listOf(row("1"))) }, index()::prepare, req("fate"), search = { s, q ->
            calls++; HomeSearchEngine.search(s, q)
        })
        try {
            val before = c.ready()
            c.updateRequest(req(" ＦＡＴＥ ")); yield()
            assertEquals(1, calls)
            assertTrue(before === c.ready())
        } finally { c.close() }
    }
    @Test fun searchStartsImmediatelyAndShortSearchHasNoProgressIndicator() = runBlocking {
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val c = HomeSearchController(this, { flowOf(listOf(row("1"))) }, index()::prepare,
            progressDelayMillis = 60_000, search = { s, q ->
                if (q.keyword.isNotEmpty()) { entered.complete(Unit); release.await() }
                HomeSearchEngine.search(s, q)
            })
        try {
            val old = c.ready(); c.updateRequest(req("fate"))
            val pending = c.state.value as HomeSearchUiState.Pending
            assertFalse(pending.showProgress)
            assertTrue(old === pending.previous)
            assertEquals("", pending.previous!!.request.keyword)
            gate(entered) // 远早于 60s 提示延迟；搜索本身没有防抖。
            release.complete(Unit)
            assertEquals(1, c.ready { it.request.keyword == "fate" }.animeCount)
        } finally { c.close() }
    }
    @Test fun slowSearchOnlyDelaysFeedback() = runBlocking {
        val release = CompletableDeferred<Unit>()
        val c = HomeSearchController(this, { flowOf(listOf(row("1"))) }, index()::prepare,
            progressDelayMillis = 30, search = { s, q ->
                if (q.keyword.isNotEmpty()) release.await()
                HomeSearchEngine.search(s, q)
            })
        try {
            c.ready(); c.updateRequest(req("fate"))
            assertFalse((c.state.value as HomeSearchUiState.Pending).showProgress)
            val shown = withTimeout(5_000) { c.state.filterIsInstance<HomeSearchUiState.Pending>().first { it.showProgress } }
            assertEquals("fate", shown.request.keyword)
            release.complete(Unit); c.ready { it.request.keyword == "fate" }
            assertTrue(c.state.value is HomeSearchUiState.Ready)
        } finally { c.close() }
    }
    @Test fun lateCancelledResultCannotOverwriteNewRequest() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val finished = CompletableDeferred<Unit>()
        val c = HomeSearchController(this, { flowOf(listOf(row("1"), row("2", "Other"))) }, index()::prepare, search = { s, q ->
            if (q.keyword == "f") withContext(NonCancellable) {
                started.complete(Unit); release.await(); HomeSearchEngine.search(s, q).also { finished.complete(Unit) }
            } else HomeSearchEngine.search(s, q)
        })
        try {
            c.ready(); c.updateRequest(req("f")); gate(started)
            c.updateRequest(req("other")); val latest = c.ready { it.request.keyword == "other" }
            release.complete(Unit); gate(finished); yield()
            assertTrue(latest === c.ready())
            assertEquals(listOf("anime_2"), latest.items.map { it.key })
        } finally { release.complete(Unit); c.close() }
    }
    @Test fun queryAtoBtoAUsesNewestTask() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val finished = CompletableDeferred<Unit>()
        var aCalls = 0
        val c = HomeSearchController(this, { flowOf(listOf(row("1"))) }, index()::prepare, search = { s, q ->
            if (q.keyword == "f" && ++aCalls == 1) withContext(NonCancellable) {
                started.complete(Unit); release.await(); HomeSearchEngine.search(s, q).also { finished.complete(Unit) }
            } else HomeSearchEngine.search(s, q)
        })
        try {
            c.ready(); c.updateRequest(req("f")); gate(started)
            c.updateRequest(req("x")); c.updateRequest(req("f"))
            val latest = c.ready { it.request.keyword == "f" }
            assertEquals(2, aCalls)
            release.complete(Unit); gate(finished); yield()
            assertTrue(latest === c.ready())
        } finally { release.complete(Unit); c.close() }
    }
    @Test fun newDatabaseSnapshotInvalidatesOldSearch() = runBlocking {
        val rows = MutableStateFlow(listOf(row("1")))
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val finished = CompletableDeferred<Unit>()
        val c = HomeSearchController(this, { rows }, index()::prepare, search = { s, q ->
            if (q.keyword == "fate" && s.recordCount == 1) withContext(NonCancellable) {
                started.complete(Unit); release.await(); HomeSearchEngine.search(s, q).also { finished.complete(Unit) }
            } else HomeSearchEngine.search(s, q)
        })
        try {
            c.ready(); c.updateRequest(req("fate")); gate(started)
            rows.value = listOf(row("2"), row("3", "Other"))
            val latest = c.ready { it.request.keyword == "fate" && it.libraryCount == 2 }
            release.complete(Unit); gate(finished); yield()
            assertEquals(listOf("anime_2"), latest.items.map { it.key })
            assertTrue(latest === c.ready())
        } finally { release.complete(Unit); c.close() }
    }
    @Test fun latestKeywordIsUsedAfterIndexBuild() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val idx = index()
        val c = HomeSearchController(this, { flowOf(listOf(row("1"), row("2", "Other"))) }, { records, old ->
            started.complete(Unit); release.await(); idx.prepare(records, old)
        })
        try {
            gate(started); c.updateRequest(req("fate")); c.updateRequest(req("other"))
            assertEquals(HomeSearchStage.Data, (c.state.value as HomeSearchUiState.Pending).stage)
            release.complete(Unit)
            assertEquals(listOf("anime_2"), c.ready().items.map { it.key })
            assertEquals("other", c.ready().request.keyword)
        } finally { release.complete(Unit); c.close() }
    }
    @Test fun statusUpdateRefreshesCurrentCategory() = runBlocking {
        val rows = MutableStateFlow(listOf(row("1")))
        val c = HomeSearchController(this, { rows }, index()::prepare, req("fate", AnimeStatusTab.PLAN))
        try {
            assertEquals(1, c.ready().animeCount)
            rows.value = listOf(row("1", status = "watching"))
            assertEquals(HomeSearchEmptyReason.CategoryEmpty, c.ready { it.categoryCount == 0 }.emptyReason)
        } finally { c.close() }
    }
    @Test fun matchingFailureRetriesWithoutNewSubscription() = runBlocking {
        var subscriptions = 0
        var fail = true
        val c = HomeSearchController(this, { subscriptions++; flowOf(listOf(row("1"))) }, index()::prepare, search = { s, q ->
            if (q.keyword == "fate" && fail) { fail = false; error("matching test") }
            HomeSearchEngine.search(s, q)
        })
        try {
            val old = c.ready(); c.updateRequest(req("fate"))
            val failed = c.failure(); assertEquals(HomeSearchStage.Matching, failed.stage)
            assertTrue(old === failed.previous)
            c.retry(); assertEquals(1, c.ready { it.request.keyword == "fate" }.animeCount)
            assertEquals(1, subscriptions)
        } finally { c.close() }
    }
    @Test fun dataFailureRetriesWithLatestRequest() = runBlocking {
        var subscriptions = 0
        val c = HomeSearchController(this, {
            subscriptions++
            if (subscriptions == 1) flow { error("source test") } else flowOf(listOf(row("1")))
        }, index()::prepare)
        try {
            assertEquals(HomeSearchStage.Data, c.failure().stage)
            c.updateRequest(req("fate")); assertEquals("fate", c.failure().request.keyword)
            c.retry(); assertEquals("fate", c.ready().request.keyword)
            assertEquals(2, subscriptions)
        } finally { c.close() }
    }
    @Test fun explicitRefreshHasAtMostOneActiveObserver() = runBlocking {
        var subscriptions = 0
        var active = 0
        var peak = 0
        val c = HomeSearchController(this, { flow {
            subscriptions++; active++; peak = maxOf(peak, active)
            try { emit(listOf(row("$subscriptions"))); awaitCancellation() } finally { active-- }
        } }, index()::prepare)
        try {
            c.ready(); c.refresh(); c.refresh()
            c.ready { it.items.single().key != "anime_1" }
            assertEquals(1, peak)
            assertEquals(1, active)
        } finally { c.close() }
    }
    @Test fun closeCancelsObservationWithoutCancellingParent() = runBlocking {
        val released = CompletableDeferred<Unit>()
        val c = HomeSearchController(this, { flow {
            try { emit(listOf(row("1"))); awaitCancellation() } finally { released.complete(Unit) }
        } }, index()::prepare)
        try { c.ready() } finally { c.close() }
        gate(released)
        assertTrue(isActive)
        val after = c.state.value
        c.updateRequest(req("other")); c.refresh(); c.retry()
        assertTrue(after === c.state.value)
        assertNull((after as HomeSearchUiState.Pending).previous)
    }
}
