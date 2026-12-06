package com.example.otakumaster.ui.screens.detail

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.room.withTransaction
import com.example.otakumaster.OtakuMasterApp
import com.example.otakumaster.data.db.OtakuDatabase
import com.example.otakumaster.data.db.entities.AnimeEntity
import com.example.otakumaster.data.db.entities.AnimeSeriesEntity
import com.example.otakumaster.data.db.entities.AnimeTextEntryEntity
import com.example.otakumaster.data.repository.AnimeRepository
import com.example.otakumaster.data.repository.AnimeTextEntryRepository
import com.example.otakumaster.data.repository.EditAnimeRepository
import kotlinx.coroutines.*

/** 一个完整的展示快照；刷新时一次发布，不分别清空番剧、系列和痕迹。 */
internal data class AnimeDetailSnapshot(
    val anime: AnimeEntity,
    val series: AnimeSeriesEntity?,
    val traces: List<AnimeTextEntryEntity>
) {
    val sourceTitle: String get() = series?.name?.takeIf { it.isNotBlank() } ?: anime.title
}

internal data class AnimeTraceDraft(
    val original: AnimeTextEntryEntity? = null,
    val text: String = "",
    val fullscreen: Boolean = false
) {
    // 与实际写入规则一致：首尾空白不构成内容变化，未修改不更新编辑时间。
    // 与保存语义相同，但清空已有痕迹也属于未保存修改（即使当前不能保存）。
    val hasUnsavedChanges: Boolean get() = text.trim() != original?.content.orEmpty().trim()
    val canSave: Boolean get() = text.trim().isNotEmpty() && hasUnsavedChanges
}

/**
 * 每个详情返回栈拥有自己的会话；从编辑/系列详情返回时复用已加载的快照。
 * 读取和写入串行执行，使用当前数据库实例，不持有 Application getter 创建的临时 Repository。
 * 旋转不取消正在进行的操作；真正退出该返回栈时才释放会话。
 */
internal class AnimeDetailSession : ViewModel() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    var snapshot by mutableStateOf<AnimeDetailSnapshot?>(null)
        private set
    var loaded by mutableStateOf(false)
        private set
    var refreshing by mutableStateOf(false)
        private set
    var busy by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set
    var message by mutableStateOf<String?>(null)
        private set
    var deleted by mutableStateOf(false)
        private set
    var traceDraft by mutableStateOf<AnimeTraceDraft?>(null)
        private set
    var traceToDelete by mutableStateOf<AnimeTextEntryEntity?>(null)
        private set

    val canAct: Boolean get() = snapshot != null && !refreshing && !busy && error == null && !deleted

    fun consumeMessage() { message = null }

    fun refresh(app: OtakuMasterApp, id: String) = refresh { loadSnapshot(app, id) }

    // 同一个发布路径用于正式数据库读取与刷新状态测试。
    internal fun refresh(load: suspend () -> AnimeDetailSnapshot?) {
        if (refreshing || busy || deleted) return
        refreshing = true
        scope.launch { read(load) }
    }

    private suspend fun loadSnapshot(app: OtakuMasterApp, id: String): AnimeDetailSnapshot? = withContext(Dispatchers.IO) {
        val db = app.database
        db.withTransaction {
            // 临时单条读取：repo.list(ALL) 再 find（旧方案）；现在按 ID 读取活动记录。
            val anime = db.animeDao().getActiveById(id) ?: return@withTransaction null
            val series = anime.seriesId?.let { db.animeSeriesDao().getActiveById(it) }
            val traces = AnimeTextEntryRepository(db).listByAnimeTimeDesc(id)
                .sortedWith(compareByDescending<AnimeTextEntryEntity> { it.timeAt }.thenBy { it.id })
            AnimeDetailSnapshot(anime, series, traces)
        }
    }

    private suspend fun read(load: suspend () -> AnimeDetailSnapshot?) {
        refreshing = true
        error = null
        try {
            val result = load()
            snapshot = result
            loaded = true
            if (result == null) { traceDraft = null; traceToDelete = null }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // 保留旧快照供阅读，错误时禁止继续写入，用户可重试。
            error = e.message ?: "未知错误"
        } finally {
            refreshing = false
        }
    }

    private fun mutate(app: OtakuMasterApp, id: String, failure: String,
                       work: suspend (OtakuDatabase) -> String, onSuccess: () -> Unit = {}) {
        if (!canAct) return
        busy = true
        scope.launch {
            try {
                message = withContext(Dispatchers.IO) { work(app.database) }
                onSuccess()
                if (!deleted) read { loadSnapshot(app, id) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "$failure：${e.message ?: "未知错误"}"
                // 失败也核对当前记录是否仍有效；草稿保持原样。
                read { loadSnapshot(app, id) }
            } finally {
                busy = false
            }
        }
    }

    fun changeStatus(app: OtakuMasterApp, id: String, to: String) {
        if (to !in listOf("plan", "watching", "completed", "dropped") || snapshot?.anime?.currentStatus == to) return
        mutate(app, id, "修改状态失败", work = { db ->
            // 保留现有状态操作规则；从事务内开始读取，避免本详情页的旧实体覆盖编辑资料。
            val changed = db.withTransaction { AnimeRepository(db).changeStatus(id, to, System.currentTimeMillis()) }
            if (changed) "已移动到：${to.toDetailZhStatus()}" else "番剧已删除或不存在"
        })
    }

    /** 无有效系列时直接关联；选择弹窗取消不写入，确认仅更新 seriesId。 */
    fun addToSeries(app: OtakuMasterApp, id: String, seriesId: String) {
        val current = snapshot ?: return
        if (current.series != null) return
        mutate(app, id, "加入系列失败", work = { db ->
            attachDetailSeries(db, id, current.anime.seriesId, seriesId)
            "已加入系列"
        })
    }

    fun deleteAnime(app: OtakuMasterApp, id: String) {
        mutate(app, id, "删除失败", work = { db ->
            if (EditAnimeRepository(db).delete(id)) "已删除" else "番剧已删除或不存在"
        }, onSuccess = {
            // 退出动画期间保留快照，避免跳为“不存在”。
            deleted = true
        })
    }

    fun openTrace(item: AnimeTextEntryEntity? = null) {
        if (canAct) traceDraft = AnimeTraceDraft(item, item?.content.orEmpty())
    }
    fun updateTrace(text: String) { if (!busy) traceDraft = traceDraft?.copy(text = text) }
    fun toggleTraceFullscreen() {
        if (!busy) traceDraft = traceDraft?.let { it.copy(fullscreen = !it.fullscreen) }
    }
    fun closeTrace() { if (!busy) traceDraft = null }
    fun dismissTraceEditor() {
        if (busy) return
        if (traceDraft?.fullscreen == true) toggleTraceFullscreen() else closeTrace()
    }
    fun askDeleteTrace(item: AnimeTextEntryEntity) { if (canAct) traceToDelete = item }
    fun closeTraceDelete() { if (!busy) traceToDelete = null }

    fun saveTrace(app: OtakuMasterApp, id: String) {
        val draft = traceDraft ?: return
        if (!draft.canSave) return
        val text = draft.text.trim()
        mutate(app, id, "保存失败", work = { db ->
            db.withTransaction {
                check(db.animeDao().getActiveById(id) != null) { "番剧已删除或不存在" }
                val repo = AnimeTextEntryRepository(db)
                val original = draft.original
                if (original == null) {
                    repo.addText(id, text)
                    "添加成功"
                } else {
                    val active = repo.getActiveById(original.id)
                    check(active != null && active.animeId == id) { "痕迹已删除或不存在" }
                    check(active == original) { "痕迹已变化，请重新打开编辑" }
                    check(repo.editText(original.id, text)) { "痕迹已不存在" }
                    "保存成功"
                }
            }
        }, onSuccess = { traceDraft = null })
    }

    fun deleteTrace(app: OtakuMasterApp, id: String) {
        val item = traceToDelete ?: return
        mutate(app, id, "删除失败", work = { db ->
            db.withTransaction {
                check(db.animeDao().getActiveById(id) != null) { "番剧已删除或不存在" }
                val repo = AnimeTextEntryRepository(db)
                val active = repo.getActiveById(item.id)
                check(active != null && active.animeId == id) { "痕迹已删除或不存在" }
                check(active == item) { "痕迹已变化，请重新确认" }
                repo.softDeleteText(item.id)
                "删除成功"
            }
        }, onSuccess = { traceToDelete = null })
    }

    override fun onCleared() { scope.cancel(); super.onCleared() }
}

/** 事务内校验双方有效性与旧关联，避免选择期间其他操作把番剧转移到另一系列。 */
internal suspend fun attachDetailSeries(db: OtakuDatabase, animeId: String, expectedSeriesId: String?, seriesId: String) {
    db.withTransaction {
        val dao = db.animeDao()
        val anime = checkNotNull(dao.getActiveById(animeId)) { "番剧已删除或不存在" }
        val seriesDao = db.animeSeriesDao()
        check(seriesDao.getActiveById(seriesId) != null) { "系列已删除或不存在" }
        check(anime.seriesId == expectedSeriesId) { "系列关联已变化，请重新选择" }
        if (anime.seriesId == seriesId) return@withTransaction
        check(anime.seriesId?.let { seriesDao.getActiveById(it) } == null) { "番剧已加入其他系列，请重新查看" }
        check(dao.editSeries(animeId, seriesId) == 1) { "番剧已删除或不存在" }
    }
}
