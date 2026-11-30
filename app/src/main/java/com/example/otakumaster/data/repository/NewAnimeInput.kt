package com.example.otakumaster.data.repository

/** 创建专用输入，ID 提前生成以使封面预览和最终卡片使用同一稳定键。 */
internal data class NewAnimeInput(
    val id: String, val title: String, val description: String, val status: String,
    val tags: List<String>, val seriesId: String?, val createdAt: Long
)

internal sealed interface AddAnimeResult {
    data object Saved : AddAnimeResult
    data class Duplicate(val id: String) : AddAnimeResult
    data object InvalidSeries : AddAnimeResult
}

