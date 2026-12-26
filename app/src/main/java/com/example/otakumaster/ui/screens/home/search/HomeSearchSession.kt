package com.example.otakumaster.ui.screens.home.search

import androidx.lifecycle.ViewModel
import com.example.otakumaster.core.search.SearchDocumentBuilder
import com.example.otakumaster.core.search.pinyin.AndroidIcuPinyinProvider
import com.example.otakumaster.data.query.HomeSearchRecord
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.coroutineContext

/** OTK-12：只在首页返回栈生命周期内保留最后一次成功准备的不可变快照。
 * 二级排序页面不把全库或标题文档写进 Bundle；首页返回时 Room 仍以真实记录为准。
 * 控制器离开 Composition 正常关闭；新控制器可复用未变化的标题及排序键。
 */
internal class HomeSearchSession : ViewModel() {
    // 默认按时间展示，无需等待 ICU 转写全库。首次搜索、名称排序仍在 Default 线程构建。
    val index = HomeSearchIndex(SearchDocumentBuilder(AndroidIcuPinyinProvider()), deferTitles = true)
    private val lock = Mutex()
    @Volatile private var latest: HomeSearchSnapshot? = null
    @Volatile private var lastResult: HomeSearchResult? = null
    @Volatile private var cleared = false

    suspend fun prepare(records: List<HomeSearchRecord>, previous: HomeSearchSnapshot?): HomeSearchSnapshot = lock.withLock {
        val prepared = index.prepare(records, previous ?: latest)
        coroutineContext.ensureActive()
        if (!cleared && latest !== prepared) {
            lastResult = null
            latest = prepared
        }
        prepared
    }

    fun snapshot(): HomeSearchSnapshot? = latest

    // 只保留当前返回栈内、同一组查询条件的最后一份结果。Room 确认前只用作展示。
    fun preview(request: HomeSearchRequest) = lastResult?.takeIf { it.request == request }

    suspend fun search(data: HomeSearchSnapshot, request: HomeSearchRequest): HomeSearchResult {
        if (latest === data) preview(request)?.let { return it }
        val result = HomeSearchEngine.search(data, request)
        coroutineContext.ensureActive()
        if (!cleared && latest === data) lastResult = result
        return result
    }

    override fun onCleared() {
        cleared = true
        lastResult = null
        latest = null
        super.onCleared()
    }
}
