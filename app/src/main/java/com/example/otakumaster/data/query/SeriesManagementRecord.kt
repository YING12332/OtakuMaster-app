package com.example.otakumaster.data.query

/** 仅管理页需要的轻量投影，既不是实体也不改变 Room Schema。 */
data class SeriesManagementRecord(val id: String, val name: String, val createdAt: Long, val animeCount: Int)

data class SeriesDeletePreview(val id: String, val name: String, val activeIds: List<String>) {
    val animeCount: Int get() = activeIds.size
}

enum class SeriesRenameResult { Applied, Unchanged, Duplicate, Changed, Missing }

sealed interface SeriesDeleteResult {
    data class Deleted(val animeCount: Int) : SeriesDeleteResult
    data class Changed(val preview: SeriesDeletePreview) : SeriesDeleteResult
    data object Missing : SeriesDeleteResult
}
