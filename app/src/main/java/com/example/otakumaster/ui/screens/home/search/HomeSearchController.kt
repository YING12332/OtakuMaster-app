package com.example.otakumaster.ui.screens.home.search

import com.example.otakumaster.data.query.HomeSearchRecord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * D2：由首页生命周期持有的即时搜索控制器。
 * 构造、updateRequest/retry/refresh/close 和传入的 scope 必须位于同一个串行 UI dispatcher
 * （正式接入用 Main；JVM 测试用 runBlocking）。本类不接受跨线程直接修改。
 * 数据读取由唯一的 Room Flow 提供；prepare/search 自行切换到后台 dispatcher。
 * 取消 + 双代际校验保护结果；仅最新数据和最新请求可以发布。
 * Pending 立即标记旧快照不可当作新结果；200ms 只延迟可见进度提示，不延迟搜索。
 */
class HomeSearchController(
    parentScope: CoroutineScope,
    private val observeRecords: () -> Flow<List<HomeSearchRecord>>,
    private val prepare: suspend (List<HomeSearchRecord>, HomeSearchSnapshot?) -> HomeSearchSnapshot,
    initialRequest: HomeSearchRequest = HomeSearchRequest.fromRaw(),
    private val progressDelayMillis: Long = 200L,
    initialPreview: HomeSearchResult? = null,
    private val search: suspend (HomeSearchSnapshot, HomeSearchRequest) -> HomeSearchResult = HomeSearchEngine::search
) : AutoCloseable {
    private val owner = SupervisorJob(parentScope.coroutineContext[Job])
    private val scope = CoroutineScope(parentScope.coroutineContext + owner)
    private var request = initialRequest
    private var snapshot: HomeSearchSnapshot? = null
    private var previous = initialPreview?.takeIf { it.request == initialRequest }
    private var sourceFailure: Throwable? = null
    private var dataPending = true
    private var sourceGeneration = 0L
    private var matchGeneration = 0L
    private val observationLock = Mutex()
    private var progressGeneration = 0L
    private var sourceJob: Job? = null
    private var matchJob: Job? = null
    private var progressJob: Job? = null
    private val mutableState = MutableStateFlow<HomeSearchUiState>(
        HomeSearchUiState.Pending(request, previous, HomeSearchStage.Data, previous == null))
    val state: StateFlow<HomeSearchUiState> = mutableState.asStateFlow()

    init {
        require(progressDelayMillis >= 0)
        startObservation()
    }

    /** 原始输入由 HomeState 持有；等价请求不会重启匹配、重置锚点或读取数据库。 */
    fun updateRequest(next: HomeSearchRequest) {
        if (!owner.isActive || request == next) return
        request = next
        val failure = sourceFailure
        when {
            failure != null -> {
                invalidateMatch()
                stopProgress()
                mutableState.value = HomeSearchUiState.Failed(request, previous, HomeSearchStage.Data, failure)
            }
            dataPending || snapshot == null -> {
                invalidateMatch()
                pending(HomeSearchStage.Data)
            }
            else -> launchMatch()
        }
    }

    /** 数据层失败才重新订阅；匹配层失败可直接使用最近有效数据重试。 */
    fun retry() {
        if (!owner.isActive) return
        val failed = state.value as? HomeSearchUiState.Failed ?: return
        if (failed.stage == HomeSearchStage.Data) startObservation() else launchMatch()
    }

    /** 显式刷新入口。普通输入、排序、折叠与分类切换绝不能调用此方法。 */
    fun refresh() { if (owner.isActive) startObservation() }

    private fun invalidateMatch() {
        matchGeneration++
        matchJob?.cancel()
    }

    private fun stopProgress() {
        progressGeneration++
        progressJob?.cancel()
        progressJob = null
    }

    private fun pending(stage: HomeSearchStage) {
        val old = state.value as? HomeSearchUiState.Pending
        // 同一请求从数据准备进入匹配时保留计时，不把两段各 150ms 当成两次快速操作。
        if (old != null && old.request == request && old.previous === previous &&
            (old.showProgress || progressJob != null)) {
            mutableState.value = old.copy(stage = stage)
            return
        }
        stopProgress()
        // 首次进入没有可供显示的内容，可立即使用已有初始加载反馈。
        val immediate = previous == null || progressDelayMillis == 0L
        mutableState.value = HomeSearchUiState.Pending(request, previous, stage, immediate)
        val generation = progressGeneration
        if (!immediate) progressJob = scope.launch {
            delay(progressDelayMillis)
            val current = state.value as? HomeSearchUiState.Pending
            if (current != null && generation == progressGeneration && owner.isActive) {
                mutableState.value = current.copy(showProgress = true)
            }
        }
    }

    private fun startObservation() {
        val generation = ++sourceGeneration
        sourceJob?.cancel()
        invalidateMatch()
        sourceFailure = null
        dataPending = true
        pending(HomeSearchStage.Data)
        sourceJob = scope.launch {
            try {
                // 显式重试/刷新也串行订阅，旧观察任务完成清理后才开始下一次观察。
                observationLock.withLock {
                    observeRecords().collectLatest { records ->
                        if (generation != sourceGeneration || !owner.isActive) return@collectLatest
                        invalidateMatch()
                        dataPending = true
                        pending(HomeSearchStage.Data)
                        val prepared = prepare(records, snapshot)
                        ensureActive()
                        if (generation != sourceGeneration || !owner.isActive) return@collectLatest
                        snapshot = prepared
                        dataPending = false
                        launchMatch()
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ensureActive()
                if (generation == sourceGeneration && owner.isActive) {
                    invalidateMatch()
                    stopProgress()
                    sourceFailure = e
                    dataPending = true
                    mutableState.value = HomeSearchUiState.Failed(request, previous, HomeSearchStage.Data, e)
                }
            }
        }
    }

    private fun launchMatch() {
        val data = snapshot ?: return
        if (dataPending || !owner.isActive) return
        invalidateMatch()
        val generation = matchGeneration
        val sourceVersion = sourceGeneration
        val target = request
        pending(HomeSearchStage.Matching)
        matchJob = scope.launch {
            fun current(): Boolean = owner.isActive && generation == matchGeneration &&
                sourceVersion == sourceGeneration && !dataPending && snapshot === data && request == target
            try {
                val result = search(data, target)
                ensureActive()
                if (!current()) return@launch
                check(result.request == target) { "Search result does not belong to the current request" }
                stopProgress()
                previous = result
                mutableState.value = HomeSearchUiState.Ready(result)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ensureActive()
                if (current()) {
                    stopProgress()
                    mutableState.value = HomeSearchUiState.Failed(target, previous, HomeSearchStage.Matching, e)
                }
            }
        }
    }

    /** 仅取消本控制器的子任务，不取消调用方 scope；页面离开后释放缓存引用。 */
    override fun close() {
        owner.cancel()
        sourceJob = null
        matchJob = null
        progressJob = null
        snapshot = null
        previous = null
        sourceFailure = null
        mutableState.value = HomeSearchUiState.Pending(request, null, HomeSearchStage.Data, false)
    }
}
