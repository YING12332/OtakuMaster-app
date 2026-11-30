package com.example.otakumaster.ui.screens.home.model

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.coroutines.coroutineContext
import kotlin.random.Random

/** 只读卡片数据。候选池只保留 ID，不缓存完整实体或写入 Bundle。 */
internal data class HomeRandomAnime(
    val id: String, val title: String, val status: String,
    val episode: Int?, val tags: List<String>
)

internal enum class HomeRandomOperation { Load, Next, Refresh, Detail }

internal data class HomeRandomUi(
    val current: HomeRandomAnime? = null,
    val currentId: String? = null,
    val drawn: Int = 0,
    val remaining: Int = 0,
    val hidden: Boolean = false,
    val busy: Boolean = false,
    val failed: HomeRandomOperation? = null
) {
    val total: Int get() = drawn + remaining
    val canNext: Boolean get() = !hidden && !busy && (failed != null || remaining > 0)
}

/** 单次弹窗无放回抽取。所有入口及 scope 必须在同一 UI 线程调用。 */
internal class HomeRandomDrawController(
    private val scope: CoroutineScope,
    private val loadIds: suspend () -> List<String>,
    private val lookup: suspend (String) -> HomeRandomAnime?,
    private val random: Random = Random.Default
) {
    private class Session {
        val pending = ArrayDeque<String>()
        var ui = HomeRandomUi()
    }
    private var session: Session? = null
    private var job: Job? = null
    private val _state = MutableStateFlow<HomeRandomUi?>(null)
    val state = _state.asStateFlow()

    fun open() {
        if (session != null) return
        val s = Session()
        session = s
        run(s, HomeRandomOperation.Load) { load(s) }
    }

    fun close() {
        session = null
        job?.cancel()
        job = null
        _state.value = null
    }

    private fun publish(s: Session, ui: HomeRandomUi) {
        if (session !== s) return
        s.ui = ui.copy(remaining = s.pending.size)
        _state.value = s.ui
    }

    private fun run(s: Session, op: HomeRandomOperation, action: suspend () -> Unit) {
        if (s.ui.busy || session !== s) return
        publish(s, s.ui.copy(busy = true, failed = null))
        job = scope.launch {
            try {
                action()
                coroutineContext.ensureActive()
                publish(s, s.ui.copy(busy = false))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                coroutineContext.ensureActive()
                publish(s, s.ui.copy(busy = false, hidden = false,
                    failed = if (op == HomeRandomOperation.Detail) HomeRandomOperation.Refresh else op))
            }
        }
    }

    private suspend fun load(s: Session) {
        val ids = loadIds().distinct().shuffled(random)
        coroutineContext.ensureActive()
        s.pending.clear()
        s.pending.addAll(ids)
        draw(s)
    }

    private suspend fun draw(s: Session) {
        while (s.pending.isNotEmpty()) {
            val id = s.pending.first()
            // 查询失败时不要消费 ID，重试仍从这个候选开始。
            val item = lookup(id)
            coroutineContext.ensureActive()
            s.pending.removeFirst()
            if (item?.id == id && item.status == "plan") {
                publish(s, s.ui.copy(current = item, currentId = id, drawn = s.ui.drawn + 1))
                return
            }
        }
        // 已抽完（包括跳过失效候选）时保留最后一次结果。
        publish(s, s.ui)
    }

    fun nextOrRetry() {
        val s = session ?: return
        if (!s.ui.canNext) return
        when (s.ui.failed) {
            HomeRandomOperation.Load -> run(s, HomeRandomOperation.Load) { load(s) }
            HomeRandomOperation.Refresh, HomeRandomOperation.Detail ->
                run(s, HomeRandomOperation.Refresh) { refresh(s) }
            else -> run(s, HomeRandomOperation.Next) { draw(s) }
        }
    }

    private suspend fun refresh(s: Session) {
        val id = s.ui.currentId
        val item = id?.let { lookup(it) }
        coroutineContext.ensureActive()
        // 已移动到在看等状态的当前作品仍可展示；仅后续抽取限制 plan。
        publish(s, s.ui.copy(current = item?.takeIf { it.id == id }))
    }

    fun openDetail(navigate: (String) -> Unit) {
        val s = session ?: return
        val id = s.ui.current?.id ?: return
        if (s.ui.hidden || s.ui.busy || s.ui.failed != null) return
        run(s, HomeRandomOperation.Detail) {
            val item = lookup(id)?.takeIf { it.id == id }
            coroutineContext.ensureActive()
            if (session !== s) return@run
            publish(s, s.ui.copy(current = item, hidden = item != null, busy = false))
            if (item != null) navigate(id)
        }
    }

    /** 首页返回栈重新 RESUMED 时恢复同一轮，不重读候选池。 */
    fun resume() {
        val s = session ?: return
        if (!s.ui.hidden || s.ui.busy) return
        // 保持旧内容的位置，但刷新期间不允许点击过期记录。
        publish(s, s.ui.copy(hidden = false))
        run(s, HomeRandomOperation.Refresh) { refresh(s) }
    }
}
