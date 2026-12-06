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
import com.example.otakumaster.data.query.SeriesTextEntryRecord
import com.example.otakumaster.data.repository.AnimeRepository
import com.example.otakumaster.data.repository.AnimeTextEntryRepository
import com.example.otakumaster.ui.screens.home.search.HomeSeriesDistribution
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 系列详情一次发布系列、活动成员及其有效痕迹，刷新期间保留旧快照。 */
internal data class SeriesDetailSnapshot(
    val series: AnimeSeriesEntity,
    val animeList: List<AnimeEntity>,
    val traces: List<SeriesTextEntryRecord>
) {
    val distribution: HomeSeriesDistribution get() = seriesDistribution(animeList)
}

/** 只按当前有效成员的 currentStatus 统计；未知值保留为中性数量，不推断历史状态。 */
internal fun seriesDistribution(animeList: List<AnimeEntity>): HomeSeriesDistribution =
    HomeSeriesDistribution(
        plan = animeList.count { it.currentStatus == "plan" },
        watching = animeList.count { it.currentStatus == "watching" },
        completed = animeList.count { it.currentStatus == "completed" },
        dropped = animeList.count { it.currentStatus == "dropped" },
        unknown = animeList.count { it.currentStatus !in setOf("plan", "watching", "completed", "dropped") }
    )

/** 每个系列详情返回栈拥有独立会话；重新 RESUME 时刷新，不清空正在显示的旧快照。 */
internal class SeriesDetailSession : ViewModel() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    var snapshot by mutableStateOf<SeriesDetailSnapshot?>(null)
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
    var selectedAnimeId by mutableStateOf<String?>(null)
        private set
    var traceToDelete by mutableStateOf<AnimeTextEntryEntity?>(null)
        private set

    val canAct: Boolean get() = snapshot != null && !refreshing && !busy && error == null && !deleted

    fun consumeMessage() { message = null }

    fun refresh(app: OtakuMasterApp, id: String) {
        if (refreshing || busy || deleted) return
        refreshing = true
        scope.launch { read { loadSnapshot(app, id) } }
    }

    private suspend fun loadSnapshot(app: OtakuMasterApp, id: String): SeriesDetailSnapshot? =
        withContext(Dispatchers.IO) {
            val db = app.database
            db.withTransaction {
                val series = db.animeSeriesDao().getActiveById(id)
                    ?: return@withTransaction null
                val animeList = AnimeRepository(db).listBySeriesId(id)
                val traces = AnimeTextEntryRepository(db).listBySeriesTimeDesc(id)
                SeriesDetailSnapshot(series, animeList, traces)
            }
        }

    private suspend fun read(load: suspend () -> SeriesDetailSnapshot?) {
        refreshing = true
        error = null
        try {
            val result = load()
            snapshot = result
            loaded = true
            if (result == null) {
                traceDraft = null
                selectedAnimeId = null
                traceToDelete = null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // 保留上次快照供阅读；错误状态下 canAct=false，避免对过期数据写入。
            error = e.message ?: "未知错误"
        } finally {
            refreshing = false
        }
    }

    fun updateSeriesName(name: String) {
        val current = snapshot ?: return
        snapshot = current.copy(series = current.series.copy(name = name))
    }

    fun markDeleted() {
        deleted = true
        traceDraft = null
        selectedAnimeId = null
        traceToDelete = null
    }

    fun openTrace(record: SeriesTextEntryRecord? = null) {
        if (!canAct) return
        val item = record?.entry
        traceDraft = AnimeTraceDraft(original = item, text = item?.content.orEmpty())
        selectedAnimeId = item?.animeId
    }

    fun updateTrace(text: String) {
        if (!busy) traceDraft = traceDraft?.copy(text = text)
    }

    fun selectTraceAnime(animeId: String) {
        if (busy || traceDraft?.original != null) return
        if (snapshot?.animeList?.any { it.id == animeId } == true) selectedAnimeId = animeId
    }

    fun toggleTraceFullscreen() {
        if (!busy) traceDraft = traceDraft?.let { it.copy(fullscreen = !it.fullscreen) }
    }

    fun closeTrace() {
        if (busy) return
        traceDraft = null
        selectedAnimeId = null
    }

    fun dismissTraceEditor() {
        if (busy) return
        if (traceDraft?.fullscreen == true) toggleTraceFullscreen() else closeTrace()
    }

    fun askDeleteTrace(item: AnimeTextEntryEntity) {
        if (canAct) traceToDelete = item
    }

    fun closeTraceDelete() {
        if (!busy) traceToDelete = null
    }

    private fun mutate(
        app: OtakuMasterApp,
        seriesId: String,
        failure: String,
        work: suspend (OtakuDatabase) -> String,
        onSuccess: () -> Unit = {}
    ) {
        if (!canAct) return
        busy = true
        scope.launch {
            try {
                message = withContext(Dispatchers.IO) { work(app.database) }
                onSuccess()
                if (!deleted) read { loadSnapshot(app, seriesId) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                message = "$failure：${e.message ?: "未知错误"}"
                read { loadSnapshot(app, seriesId) }
            } finally {
                busy = false
            }
        }
    }

    fun saveTrace(app: OtakuMasterApp, seriesId: String) {
        val draft = traceDraft ?: return
        if (!draft.canSave) return
        val targetAnimeId = draft.original?.animeId ?: selectedAnimeId ?: return
        val text = draft.text.trim()
        mutate(app, seriesId, "保存痕迹失败", work = { db ->
            db.withTransaction {
                check(db.animeSeriesDao().getActiveById(seriesId) != null) { "系列已删除或不存在" }
                val anime = checkNotNull(db.animeDao().getActiveById(targetAnimeId)) { "所属番剧已删除或不存在" }
                check(anime.seriesId == seriesId) { "所属番剧已不属于当前系列" }
                val repo = AnimeTextEntryRepository(db)
                val original = draft.original
                if (original == null) {
                    repo.addText(targetAnimeId, text)
                    "添加成功"
                } else {
                    val active = repo.getActiveById(original.id)
                    check(active != null && active == original && active.animeId == targetAnimeId) {
                        "痕迹已变化或删除，请重新打开编辑"
                    }
                    check(repo.editText(original.id, text)) { "痕迹已不存在" }
                    "保存成功"
                }
            }
        }, onSuccess = {
            traceDraft = null
            selectedAnimeId = null
        })
    }

    fun deleteTrace(app: OtakuMasterApp, seriesId: String) {
        val item = traceToDelete ?: return
        mutate(app, seriesId, "删除痕迹失败", work = { db ->
            db.withTransaction {
                check(db.animeSeriesDao().getActiveById(seriesId) != null) { "系列已删除或不存在" }
                val anime = checkNotNull(db.animeDao().getActiveById(item.animeId)) { "所属番剧已删除或不存在" }
                check(anime.seriesId == seriesId) { "所属番剧已不属于当前系列" }
                val repo = AnimeTextEntryRepository(db)
                val active = repo.getActiveById(item.id)
                check(active != null && active == item) { "痕迹已变化或删除，请重新确认" }
                repo.softDeleteText(item.id)
                "删除成功"
            }
        }, onSuccess = { traceToDelete = null })
    }

    override fun onCleared() {
        scope.cancel()
        super.onCleared()
    }
}
