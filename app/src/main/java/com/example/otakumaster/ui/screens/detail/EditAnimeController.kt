package com.example.otakumaster.ui.screens.detail

import com.example.otakumaster.data.repository.*
import com.example.otakumaster.ui.screens.add.AddAnimeDraft
import com.example.otakumaster.ui.screens.add.AddAnimeUi
import com.example.otakumaster.ui.screens.add.TitleCheck
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.coroutines.coroutineContext

internal data class EditAnimeUi(
    val original: EditAnimeFields? = null,
    val form: AddAnimeUi,
    val loading: Boolean = true,
    val loadError: String? = null,
    val missing: Boolean = false,
    val conflict: Boolean = false
) {
    fun input(): EditAnimeInput? = original?.let {
        val d = form.draft
        EditAnimeInput(d.id, it, EditAnimeFields(d.title, d.description, d.seriesId, d.tags.toList()))
    }
    val dirty get() = input()?.changed == true
    val canSave get() = dirty && form.canSave && !loading && !missing && !conflict
}

/** 返回栈级编辑会话；仅主线程调用，异步请求使用版本保护。 */
internal class EditAnimeController(
    private val scope: CoroutineScope,
    private val id: String,
    private val loadRecord: suspend () -> EditAnimeRecord?,
    private val lookup: suspend (String) -> String?,
    private val persist: suspend (EditAnimeInput) -> EditAnimeResult
) {
    private val _state = MutableStateFlow(EditAnimeUi(form = AddAnimeUi(AddAnimeDraft(id))))
    val state = _state.asStateFlow()
    private var loadJob: Job? = null
    private var checkJob: Job? = null
    private var generation = 0L

    init { load() }

    /** 仅初次加载或用户明确选择重读时覆盖草稿。 */
    fun load() {
        if (_state.value.form.saving || _state.value.form.saved) return
        loadJob?.cancel(); checkJob?.cancel(); generation++
        _state.value = _state.value.copy(loading = true, loadError = null)
        loadJob = scope.launch {
            try {
                val r = loadRecord()
                coroutineContext.ensureActive()
                if (r == null) {
                    _state.value = _state.value.copy(loading = false, missing = true)
                } else {
                    val f = r.fields.copy(tags = r.fields.tags.toList())
                    _state.value = EditAnimeUi(f, AddAnimeUi(AddAnimeDraft(id, title = f.title,
                        previewTitle = f.title, description = f.description, seriesId = f.seriesId,
                        seriesName = r.seriesName, tags = f.tags, expanded = true)), loading = false)
                    refreshCheck()
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                coroutineContext.ensureActive()
                _state.value = _state.value.copy(loading = false, loadError = "资料加载失败，请重试")
            }
        }
    }

    fun update(transform: (AddAnimeDraft) -> AddAnimeDraft) {
        val old = _state.value
        if (old.original == null || old.loading || old.missing || old.form.saving || old.form.saved) return
        val d = transform(old.form.draft)
        if (d == old.form.draft) return
        _state.value = old.copy(form = old.form.copy(draft = d, error = if (old.conflict) old.form.error else null))
        if (old.form.draft.title.trim() != d.title.trim()) refreshCheck()
    }
    fun setTitle(title: String) = update { it.copy(title = title.replace('\n', ' ').replace('\r', ' ')) }
    fun commitPreview() = update { it.copy(previewTitle = it.title.trim()) }

    fun refreshCheck() {
        val old = _state.value
        if (old.original == null || old.loading || old.missing || old.form.saving || old.form.saved) return
        val title = old.form.draft.title.trim()
        val ticket = ++generation
        checkJob?.cancel()
        _state.value = old.copy(form = old.form.copy(check = if (title.isEmpty()) TitleCheck.Empty else TitleCheck.Checking, duplicateId = null))
        if (title.isEmpty()) return
        checkJob = scope.launch {
            try {
                val duplicate = lookup(title)
                coroutineContext.ensureActive()
                if (ticket == generation) {
                    val now = _state.value
                    _state.value = now.copy(form = now.form.copy(check = if (duplicate == null) TitleCheck.Available else TitleCheck.Duplicate, duplicateId = duplicate))
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                coroutineContext.ensureActive()
                if (ticket == generation) {
                    val now = _state.value
                    _state.value = now.copy(form = now.form.copy(check = TitleCheck.Failed))
                }
            }
        }
    }

    fun save() {
        val old = _state.value
        if (!old.canSave) return
        val input = old.input() ?: return
        checkJob?.cancel(); generation++
        _state.value = old.copy(form = old.form.copy(saving = true, error = null,
            draft = old.form.draft.copy(previewTitle = input.draft.title.trim())))
        scope.launch {
            try {
                val result = persist(input)
                val now = _state.value
                val idle = now.form.copy(saving = false)
                _state.value = when (result) {
                    EditAnimeResult.Saved -> now.copy(form = idle.copy(saved = true))
                    EditAnimeResult.Missing -> now.copy(missing = true, form = idle.copy(error = "番剧已删除或不存在"))
                    EditAnimeResult.InvalidSeries -> now.copy(form = idle.copy(error = "所选系列已失效，请重新选择或清空"))
                    is EditAnimeResult.Duplicate -> now.copy(form = idle.copy(check = TitleCheck.Duplicate, duplicateId = result.id))
                    is EditAnimeResult.Conflict -> now.copy(conflict = true, form = idle.copy(error = "资料已被其他操作修改：${result.fields.joinToString("、")}。请重新加载。"))
                }
            } catch (e: CancellationException) { throw e }
            catch (e: Exception) {
                coroutineContext.ensureActive()
                val now = _state.value
                _state.value = now.copy(form = now.form.copy(saving = false, error = "保存失败，请重试"))
            }
        }
    }
}
