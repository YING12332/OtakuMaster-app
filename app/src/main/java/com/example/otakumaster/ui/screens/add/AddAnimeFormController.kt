package com.example.otakumaster.ui.screens.add

import com.example.otakumaster.data.repository.AddAnimeResult
import com.example.otakumaster.data.repository.NewAnimeInput
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.coroutines.coroutineContext

internal enum class TitleCheck { Empty, Checking, Available, Duplicate, Failed }
internal data class AddAnimeDraft(
    val id: String,
    val title: String = "",
    val previewTitle: String = "",
    val status: String = "plan",
    val description: String = "",
    val seriesId: String? = null,
    val seriesName: String = "",
    val tags: List<String> = emptyList(),
    val createdAt: Long? = null,
    val expanded: Boolean = false
) {
    val dirty: Boolean get() = title.isNotBlank() || status != "plan" || description.isNotBlank() ||
        seriesId != null || tags.isNotEmpty() || createdAt != null
    val summary: String get() = listOfNotNull(
        "已填写简介".takeIf { description.isNotBlank() }, "已选系列".takeIf { seriesId != null },
        "${tags.size}个标签".takeIf { tags.isNotEmpty() }, "指定日期".takeIf { createdAt != null }
    ).joinToString(" · ").ifEmpty { "简介、系列、标签、添加时间" }
}
internal data class AddAnimeUi(
    val draft: AddAnimeDraft,
    val check: TitleCheck = TitleCheck.Empty,
    val duplicateId: String? = null,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val error: String? = null
) {
    val canSave get() = check == TitleCheck.Available && draft.title.isNotBlank() && !saving && !saved
}

/** UI 线程调用。即时查重与封面提交分离；过期查询不可覆盖最新输入。 */
internal class AddAnimeFormController(
    private val scope: CoroutineScope,
    id: String,
    private val lookup: suspend (String) -> String?,
    private val persist: suspend (NewAnimeInput) -> AddAnimeResult,
    private val now: () -> Long = System::currentTimeMillis
) {
    private val _state = MutableStateFlow(AddAnimeUi(AddAnimeDraft(id)))
    val state = _state.asStateFlow()
    private var queryJob: Job? = null
    private var generation = 0L

    fun update(transform: (AddAnimeDraft) -> AddAnimeDraft) {
        val old = _state.value
        if (old.saving || old.saved) return
        val draft = transform(old.draft)
        if (draft == old.draft) return
        _state.value = old.copy(draft = draft, error = null)
        if (old.draft.title.trim() != draft.title.trim()) refreshCheck()
    }

    fun setTitle(title: String) = update { it.copy(title = title.replace('\n', ' ').replace('\r', ' ')) }
    fun commitPreview() = update { it.copy(previewTitle = it.title.trim()) }

    fun refreshCheck() {
        val old = _state.value
        if (old.saving || old.saved) return
        val title = old.draft.title.trim()
        val ticket = ++generation
        queryJob?.cancel()
        _state.value = old.copy(check = if (title.isEmpty()) TitleCheck.Empty else TitleCheck.Checking, duplicateId = null)
        if (title.isEmpty()) return
        queryJob = scope.launch {
            try {
                val id = lookup(title)
                coroutineContext.ensureActive()
                if (generation == ticket) _state.value = _state.value.copy(
                    check = if (id == null) TitleCheck.Available else TitleCheck.Duplicate, duplicateId = id)
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                coroutineContext.ensureActive()
                if (generation == ticket) _state.value = _state.value.copy(check = TitleCheck.Failed)
            }
        }
    }

    fun save() {
        val old = _state.value
        if (!old.canSave) return
        val draft = old.draft
        // 固定本次提交快照，快速连点不能创建第二次事务。
        _state.value = old.copy(saving = true, error = null,
            draft = draft.copy(previewTitle = draft.title.trim()))
        val input = NewAnimeInput(draft.id, draft.title.trim(), draft.description.trim(), draft.status,
            draft.tags.toList(), draft.seriesId, draft.createdAt ?: now())
        scope.launch {
            try {
                when (val result = persist(input)) {
                    AddAnimeResult.Saved -> _state.value = _state.value.copy(saving = false, saved = true)
                    is AddAnimeResult.Duplicate -> _state.value = _state.value.copy(saving = false,
                        check = TitleCheck.Duplicate, duplicateId = result.id)
                    AddAnimeResult.InvalidSeries -> _state.value = _state.value.copy(saving = false,
                        draft = _state.value.draft.copy(expanded = true), error = "所选系列已失效，请重新选择或清空")
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                coroutineContext.ensureActive()
                _state.value = _state.value.copy(saving = false, error = "保存失败，请重试")
            }
        }
    }
}

internal fun addAnimeTwoColumns(widthDp: Float, fontScale: Float): Boolean =
    widthDp >= 600f + 280f * (fontScale.coerceAtLeast(1f) - 1f)

internal fun toggleAddAnimeTag(tags: List<String>, value: String): List<String> =
    if (value in tags) tags - value else tags + value

internal fun addCustomAnimeTag(tags: List<String>, value: String): List<String> =
    value.trim().let { if (it.isBlank() || it in tags) tags else tags + it }
