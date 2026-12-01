package com.example.otakumaster.data.repository

/** 只包含允许编辑的资料。保留原始快照用于字段级并发冲突判断。 */
internal data class EditAnimeFields(
    val title: String, val description: String, val seriesId: String?, val tags: List<String>
)
internal data class EditAnimeInput(val id: String, val original: EditAnimeFields, val draft: EditAnimeFields) {
    // 未修改的旧文本保留原始空白；仅实际改变的文本使用 trim 后的值。
    val titleChanged get() = original.title.trim() != draft.title.trim()
    val descriptionChanged get() = original.description.trim() != draft.description.trim()
    val seriesChanged get() = original.seriesId != draft.seriesId
    val tagsChanged get() = original.tags != draft.tags
    val changed get() = titleChanged || descriptionChanged || seriesChanged || tagsChanged

    /** 其他字段的并发变化不属于冲突；同一字段已变为目标值也无需阻止保存。 */
    fun conflicts(current: EditAnimeFields): List<String> = buildList {
        if (titleChanged && current.title != original.title && current.title != draft.title.trim()) add("番剧名称")
        if (descriptionChanged && current.description != original.description && current.description != draft.description.trim()) add("番剧简介")
        if (seriesChanged && current.seriesId != original.seriesId && current.seriesId != draft.seriesId) add("所属系列")
        if (tagsChanged && current.tags != original.tags && current.tags != draft.tags) add("标签")
    }
}
internal data class EditAnimeRecord(val id: String, val fields: EditAnimeFields, val seriesName: String)
internal sealed interface EditAnimeResult {
    data object Saved : EditAnimeResult
    data object Missing : EditAnimeResult
    data object InvalidSeries : EditAnimeResult
    data class Duplicate(val id: String) : EditAnimeResult
    data class Conflict(val fields: List<String>) : EditAnimeResult
}
