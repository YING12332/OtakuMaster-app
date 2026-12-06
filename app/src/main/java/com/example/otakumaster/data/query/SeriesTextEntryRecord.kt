package com.example.otakumaster.data.query

import androidx.room.Embedded
import com.example.otakumaster.data.db.entities.AnimeTextEntryEntity

/** 系列详情只读投影：痕迹仍归属番剧，同时携带当前有效成员的真实标题。 */
data class SeriesTextEntryRecord(
    @Embedded val entry: AnimeTextEntryEntity,
    val animeTitle: String
)
