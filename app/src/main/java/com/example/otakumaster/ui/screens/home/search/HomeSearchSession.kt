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
    val index = HomeSearchIndex(SearchDocumentBuilder(AndroidIcuPinyinProvider()))
    private val lock = Mutex()
    @Volatile private var latest: HomeSearchSnapshot? = null
    @Volatile private var cleared = false

    suspend fun prepare(records: List<HomeSearchRecord>, previous: HomeSearchSnapshot?): HomeSearchSnapshot = lock.withLock {
        val prepared = index.prepare(records, previous ?: latest)
        coroutineContext.ensureActive()
        if (!cleared) latest = prepared
        prepared
    }

    fun snapshot(): HomeSearchSnapshot? = latest

    override fun onCleared() {
        cleared = true
        latest = null
        super.onCleared()
    }
}
