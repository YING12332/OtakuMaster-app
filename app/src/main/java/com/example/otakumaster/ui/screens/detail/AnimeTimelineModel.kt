package com.example.otakumaster.ui.screens.detail

import androidx.room.withTransaction
import com.example.otakumaster.data.db.OtakuDatabase
import com.example.otakumaster.data.db.entities.AnimeEntity
import com.example.otakumaster.data.db.entities.AnimeStatusEventEntity
import com.example.otakumaster.data.db.entities.AnimeTextEntryEntity
import com.example.otakumaster.data.repository.AnimeStatusEventRepository
import com.example.otakumaster.data.repository.AnimeTextEntryRepository
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** OTK-24/25：只读时间线。复合键防止状态和痕迹碰巧使用相同 ID。 */
internal sealed interface AnimeTimelineEvent {
    val id: String
    val time: Long
    val key: String

    data class Status(override val id: String, override val time: Long, val status: String) : AnimeTimelineEvent {
        override val key: String get() = "status_$id"
    }

    // timeAt 在编辑时被覆盖；不能恢复或虚构原始添加时间。正文只用于本次只读时间线展示。
    data class Trace(override val id: String, override val time: Long, val edited: Boolean, val content: String) : AnimeTimelineEvent {
        override val key: String get() = "trace_$id"
    }
}

internal data class AnimeTimelineSnapshot(
    val title: String,
    val currentStatus: String,
    val events: List<AnimeTimelineEvent>
) {
    val statusCount: Int = events.count { it is AnimeTimelineEvent.Status }
    val traceCount: Int = events.size - statusCount
    // 同毫秒的状态记录没有可验证的先后关系，不任意指定其中一条为最新。
    val latestStatusKey: String? = events.filterIsInstance<AnimeTimelineEvent.Status>().let { statuses ->
        statuses.firstOrNull()?.takeIf { first -> statuses.count { it.time == first.time } == 1 }?.key
    }
}

/** 当前状态取番剧主表，不从历史推导；不去重、不补造历史、不改变数据库。 */
internal fun buildAnimeTimeline(
    anime: AnimeEntity,
    statuses: List<AnimeStatusEventEntity>,
    traces: List<AnimeTextEntryEntity>
): AnimeTimelineSnapshot {
    val events = buildList<AnimeTimelineEvent> {
        statuses.filter { it.animeId == anime.id }.forEach {
            add(AnimeTimelineEvent.Status(it.id, it.changedAt, it.status))
        }
        traces.filter { it.animeId == anime.id && !it.isDeleted }.forEach {
            add(AnimeTimelineEvent.Trace(it.id, it.timeAt, it.isEdited == 1, it.content))
        }
    }.sortedWith(compareByDescending<AnimeTimelineEvent> { it.time }.thenBy { it.key })
    // 同毫秒：按类型、ID 稳定展示；这不是实际发生顺序。
    return AnimeTimelineSnapshot(anime.title, anime.currentStatus, events)
}

/** 一次事务读取同一时刻的番剧、状态和痕迹；开启/关闭开关只在内存中过滤。 */
internal suspend fun readAnimeTimeline(db: OtakuDatabase, animeId: String): AnimeTimelineSnapshot? = db.withTransaction {
    val anime = db.animeDao().getActiveById(animeId) ?: return@withTransaction null
    buildAnimeTimeline(anime, AnimeStatusEventRepository(db).timelineDesc(animeId),
        AnimeTextEntryRepository(db).listByAnimeTimeDesc(animeId))
}

internal sealed interface AnimeTimelineRow {
    val key: String
    data class Year(val year: Int) : AnimeTimelineRow {
        override val key: String get() = "year_$year"
    }
    data class Event(val event: AnimeTimelineEvent, val date: String, val clock: String,
                     val firstInYear: Boolean, val lastInYear: Boolean) : AnimeTimelineRow {
        override val key: String get() = event.key
    }
}

/** 使用本地时区分年、显示日期和时分。年份边界与真实显示时间一致。 */
internal fun animeTimelineRows(snapshot: AnimeTimelineSnapshot, showTraces: Boolean,
                              zone: ZoneId = ZoneId.systemDefault()): List<AnimeTimelineRow> {
    val dateFormat = DateTimeFormatter.ofPattern("MM/dd", Locale.ROOT)
    val clockFormat = DateTimeFormatter.ofPattern("HH:mm", Locale.ROOT)
    val groups = snapshot.events.filter { showTraces || it is AnimeTimelineEvent.Status }
        .groupBy { Instant.ofEpochMilli(it.time).atZone(zone).year }
    return buildList {
        groups.forEach { (year, events) ->
            add(AnimeTimelineRow.Year(year))
            events.forEachIndexed { index, event ->
                val local = Instant.ofEpochMilli(event.time).atZone(zone)
                add(AnimeTimelineRow.Event(event, dateFormat.format(local), clockFormat.format(local),
                    firstInYear = index == 0, lastInYear = index == events.lastIndex))
            }
        }
    }
}

internal fun animeTimelineStatusLabel(status: String): String = when (status) {
    "plan" -> "想看"
    "watching" -> "在看"
    "completed" -> "看完"
    "dropped" -> "弃番"
    else -> "未知状态"
}
