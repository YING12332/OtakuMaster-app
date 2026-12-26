package com.example.otakumaster.ui.screens.memories

import com.example.otakumaster.data.db.dao.MemoryRecord
import com.example.otakumaster.OtakuMasterApp
import androidx.compose.runtime.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.activity.ComponentActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.*
import java.time.*
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

internal enum class MemorySection(val route: String, val title: String) {
    Traces("memory/traces", "我的痕迹"), Timeline("memory/timeline", "时光轴"), Works("memory/works", "作品回顾")
}

internal enum class Period(val label: String) {
    Week("周"), Month("月"), Year("年"), All("全部");

    fun first(date: LocalDate) = when (this) {
        Week -> date.with(DayOfWeek.MONDAY)
        Month -> date.withDayOfMonth(1)
        Year -> date.withDayOfYear(1)
        All -> LocalDate.MIN
    }

    fun shift(first: LocalDate, count: Long) = when (this) {
        Week -> first.plusWeeks(count)
        Month -> first.plusMonths(count)
        Year -> first.plusYears(count)
        All -> first
    }

    fun caption(date: LocalDate): String = when (this) {
        Week -> date.toString().replace('-', '.') + " – " + date.plusDays(6).toString().replace('-', '.')
        Month -> "${date.year}年${date.monthValue}月"
        Year -> "${date.year}年"
        All -> label
    }
}

internal fun MemoryRecord.time() = Instant.ofEpochMilli(atMillis).atZone(ZoneId.systemDefault())
internal fun MemoryRecord.date(): LocalDate = time().toLocalDate()
private val stamp = DateTimeFormatter.ofPattern("yyyy年M月d日  HH:mm")
internal fun MemoryRecord.timestamp(): String = stamp.format(time())
internal val statuses = mapOf("plan" to "想看", "watching" to "在看", "completed" to "看完", "dropped" to "弃番")

internal class HistorySeries(events: List<MemoryRecord>, val period: Period) {
    private val buckets = events.filter { it.body in listOf("plan", "watching", "completed") }
        .groupBy { period.first(it.date()) }.mapValues { (_, list) ->
            val groups = list.groupBy { it.body }
            listOf("plan", "watching", "completed").map { status ->
                groups[status].orEmpty().distinctBy { it.animeId }.size
            }
        }
    private val today = period.first(LocalDate.now())
    private val last = maxOf(today, buckets.keys.maxOrNull() ?: today)
    private val unit = if (period == Period.Week) ChronoUnit.WEEKS else ChronoUnit.MONTHS
    private val start = minOf(last, buckets.keys.minOrNull() ?: last)
    val size = unit.between(start, last).toInt() + 1
    fun date(index: Int) = period.shift(start, index.toLong())
    fun counts(index: Int) = buckets[date(index)] ?: listOf(0, 0, 0)
}

// 在快照线程建立索引；日期切换只定位已分组的记录，不再遍历全部历史。
internal class MemoryIndex(
    source: List<MemoryRecord>,
    distinctWorks: Boolean = false,
    timeline: Boolean = false
) {
    // 周、月、全部共享同一份每日事件，不重复建立每日列表。
    private val byDay = if (timeline) source.groupBy { it.date() }.map { (date, events) ->
        TimelineDay(date, events)
    } else emptyList()
    private val dates = if (timeline) byDay.map { it.date } else source.map { it.date() }
    private val periods = Period.entries.filterNot { timeline && it == Period.Year }.associateWith { period ->
        val groups = linkedMapOf<LocalDate, MemorySlice>()
        var start = 0
        while (start < dates.size) {
            val key = period.first(dates[start])
            var end = start + 1
            val next = period.shift(key, 1)
            while (end < dates.size && (period == Period.All || dates[end] >= key && dates[end] < next)) end++
            groups[key] = if (timeline) {
                MemorySlice(emptyList(), byDay.subList(start, end))
            } else {
                val rows = source.subList(start, end)
                MemorySlice(if (distinctWorks) rows.distinctBy { it.animeId } else rows)
            }
            start = end
        }
        MemoryPeriods(groups)
    }

    operator fun get(period: Period): MemoryPeriods = periods.getValue(period)
}

internal class MemoryPeriods(val slices: Map<LocalDate, MemorySlice>) {
    val dates = slices.keys.toList()
    fun indexOf(date: LocalDate): Int {
        val result = dates.binarySearch { date.compareTo(it) }
        return if (result >= 0) result else (-result - 1).coerceAtMost(dates.lastIndex)
    }
}

internal class MemorySlice(val rows: List<MemoryRecord>, private val days: List<TimelineDay> = emptyList()) {
    val entries = if (days.isEmpty()) emptyList() else visibleEntries(emptyList())
    val anchorDate get() = days.firstOrNull()?.date ?: rows.first().date()

    fun visibleEntries(expanded: List<Long>): List<HistoryEntry> = buildList {
        days.forEachIndexed { index, day ->
            val first = days.getOrNull(index - 1)?.date?.year != day.date.year
            val last = days.getOrNull(index + 1)?.date?.year != day.date.year
            if (first) add(HistoryEntry.Year(day.date.year))
            val count = if (day.stamp in expanded) day.events.size else minOf(day.events.size, 8)
            repeat(count) { i ->
                add(HistoryEntry.Event(day, i, first && i == 0, last && i == count - 1,
                    day.events.size > 8 && i == count - 1))
            }
        }
    }
}

internal class TimelineDay(val date: LocalDate, val events: List<MemoryRecord>) {
    val stamp = date.toEpochDay()
}

internal sealed interface HistoryEntry {
    val key: String
    class Year(val year: Int) : HistoryEntry { override val key = "year_$year" }
    class Event(val day: TimelineDay, index: Int, val first: Boolean, val last: Boolean,
        val canToggle: Boolean) : HistoryEntry {
        val row = day.events[index]
        override val key get() = row.kind + row.recordId
    }
}

internal class MemoryData(rows: List<MemoryRecord>) {
    val traces = rows.filter { it.kind == "trace" && it.body.isNotBlank() }
    val works = rows.filter { it.kind == "add" }
    val traceById = traces.associateBy { it.recordId }
    val traceIndex = MemoryIndex(traces)
    val tracedWorks = traces.distinctBy { it.animeId }.size
    val characters = traces.sumOf { row ->
        row.body.codePoints().filter { !Character.isWhitespace(it) && !Character.isSpaceChar(it) }.count()
    }
    private val changes = rows.filter { it.kind == "status" }
    private val recorded = changes.mapTo(hashSetOf()) { it.animeId }
    // 仅完全缺失状态历史时用存档的唯一已知状态，不反推中间状态。
    private val events = changes + works.filterNot { it.animeId in recorded }
    val completed = events.filter { it.body == "completed" }.sortedByDescending { it.atMillis }
    val months = HistorySeries(events, Period.Month)
    val weeks = HistorySeries(events, Period.Week)
    val workIndexes = listOf(MemoryIndex(works), MemoryIndex(completed, distinctWorks = true),
        MemoryIndex(traces, distinctWorks = true))
    val timelineIndex: MemoryIndex

    init {
        val created = works.associateBy { it.animeId }
        val initial = changes.filter { created[it.animeId]?.atMillis == it.atMillis }.associateBy { it.animeId }
        val timeline = (traces + changes.filterNot { it == initial[it.animeId] } + works.map {
            it.copy(body = initial[it.animeId]?.body ?: if (it.animeId in recorded) "" else it.body)
        }).sortedByDescending { it.atMillis }
        timelineIndex = MemoryIndex(timeline, timeline = true)
    }
}

// 三个子页与主视图共享短期快照，离开回忆后释放，避免常驻首页。
internal class MemoryViewModel(application: android.app.Application) : AndroidViewModel(application) {
    val snapshot = (application as OtakuMasterApp).database.animeDao().observeMemories()
        .distinctUntilChanged()
        .map(::MemoryData)
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000, 0), null)
}

@Composable
internal fun rememberMemoryData(): MemoryData? {
    val activity = androidx.activity.compose.LocalActivity.current as ComponentActivity
    val model = remember(activity) { ViewModelProvider(activity)[MemoryViewModel::class.java] }
    return model.snapshot.collectAsStateWithLifecycle().value
}
