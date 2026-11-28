package com.example.otakumaster.ui.screens.home.model

import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.example.otakumaster.data.query.LibraryStatistics
import com.example.otakumaster.data.repository.AnimeRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.coroutineContext

/**
 * 共享头部统计状态。Loading / Error 不携带伪造的零值。
 * Ready 中的零是数据库查询成功后得到的真实结果。
 */
@Immutable
sealed interface HomeStatisticsState {
    object Loading : HomeStatisticsState
    data class Ready(
        val statistics: LibraryStatistics,
        // 观察失败时保留最近真实快照，并提示用户可能不是最新数据。
        val refreshFailed: Boolean = false
    ) : HomeStatisticsState
    object Error : HomeStatisticsState
}

/**
 * 在首页顶层创建，独立于番剧库与回忆视图、搜索、分类和展示方式。
 * Room Flow 在订阅时查询，相关表变动后重新查询。
 * retryKey 由外层重试按钮递增；离开组合时取消订阅。
 * 不使用 rememberSaveable 保存数据库统计，恢复时重新读取真实数据。
 * 本批次只提供能力，G 批次接入正式 HomeScreen。
 */
@Composable
fun rememberHomeStatisticsState(
    repository: AnimeRepository,
    retryKey: Int = 0
): State<HomeStatisticsState> {
    // 每次重试或 Repository 变化使用独立容器，防止旧订阅覆盖新结果。
    // 同一个 Repository 重试时保留最后一次真实数据；不同 Repository 不复用旧数据。
    val lastGood = remember(repository) { mutableStateOf<LibraryStatistics?>(null) }
    val state = remember(repository, retryKey) {
        mutableStateOf<HomeStatisticsState>(
            lastGood.value?.let { HomeStatisticsState.Ready(it) } ?: HomeStatisticsState.Loading
        )
    }
    LaunchedEffect(repository, retryKey) {
        fun publish(statistics: LibraryStatistics) {
            lastGood.value = statistics
            state.value = HomeStatisticsState.Ready(statistics)
        }
        fun reportFailure(stage: String, error: Exception) {
            Log.e("OtakuHomeStats", "首页统计失败：$stage", error)
            state.value = lastGood.value?.let { HomeStatisticsState.Ready(it, refreshFailed = true) }
                ?: HomeStatisticsState.Error
        }
        // G-R1：先读取真实数据库快照，再订阅 Room Flow。
        // 即使 Flow 未及时发出首个值，也不让首页永远停留在占位符。
        try {
            val initial = withTimeoutOrNull(10_000L) { repository.getLibraryStatistics() }
                ?: error("首页统计首次读取超时")
            coroutineContext.ensureActive()
            publish(initial)
            Log.d("OtakuHomeStats", "首次统计快照已读取")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            coroutineContext.ensureActive()
            reportFailure("首次读取", e)
        }
        try {
            repository.observeLibraryStatistics().collect { statistics ->
                coroutineContext.ensureActive()
                publish(statistics)
                Log.d("OtakuHomeStats", "统计观察已更新")
            }
            // Room 的长期观察通常不会正常结束；结束也应提示并允许重试。
            coroutineContext.ensureActive()
            reportFailure("观察结束", IllegalStateException("统计观察提前结束"))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            coroutineContext.ensureActive()
            reportFailure("持续观察", e)
        }
    }
    return state
}
