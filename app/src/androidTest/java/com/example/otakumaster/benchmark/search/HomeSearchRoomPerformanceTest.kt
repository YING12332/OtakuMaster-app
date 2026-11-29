package com.example.otakumaster.benchmark.search

import android.os.Bundle
import android.util.Log
import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.otakumaster.data.db.OtakuDatabase
import com.example.otakumaster.data.db.entities.AnimeEntity
import com.example.otakumaster.data.db.entities.AnimeSeriesEntity
import com.example.otakumaster.data.db.entities.AnimeStatusEventEntity
import com.example.otakumaster.data.repository.HomeSearchRepository
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Locale

/** D3：独立内存 Room 的投影读取耗时；建表、种子写入不计入查询时间，绝不打开正式库。 */
@RunWith(AndroidJUnit4::class)
class HomeSearchRoomPerformanceTest {
    @Test fun projectionRead10000() = runBlocking {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val rows = HomeSearchBenchmark.records(10_000, true)
        val db = Room.inMemoryDatabaseBuilder(instrumentation.targetContext, OtakuDatabase::class.java).build()
        try {
            val repo = HomeSearchRepository(db)
            val anime = db.animeDao()
            val series = db.animeSeriesDao()
            val events = db.animeStatusEventDao()
            // 批量事务只用于测试数据准备；真实业务 Repository/DAO 不做任何更改。
            db.withTransaction {
                rows.mapNotNull { r -> r.seriesId?.let { it to requireNotNull(r.seriesName) } }.distinct().forEach { (id, name) ->
                    series.insert(AnimeSeriesEntity(id = id, name = name))
                }
                rows.forEach { r ->
                    anime.insert(AnimeEntity(id = r.id, title = r.title, currentStatus = r.currentStatus,
                        seriesId = r.seriesId, createdAt = r.createdAt))
                    // 当前状态两条事件、其他状态一条更晚的事件，检验原有效更新时间口径。
                    events.insert(AnimeStatusEventEntity("${r.id}-1", r.id, r.currentStatus, r.effectiveUpdatedAt - 1))
                    events.insert(AnimeStatusEventEntity("${r.id}-2", r.id, r.currentStatus, r.effectiveUpdatedAt))
                    val other = if (r.currentStatus == "plan") "watching" else "plan"
                    events.insert(AnimeStatusEventEntity("${r.id}-3", r.id, other, r.effectiveUpdatedAt + 1))
                }
            }
            // 第一次读取不是磁盘冷启动；内存库能隔离 SQL 与 Room 投影成本。
            val firstStart = System.nanoTime()
            val first = repo.getRecords()
            val firstMs = (System.nanoTime() - firstStart) / 1_000_000.0
            check(first == rows)
            repeat(2) { check(repo.getRecords() == rows) }
            val samples = DoubleArray(5) {
                val start = System.nanoTime()
                val actual = repo.getRecords()
                val elapsed = (System.nanoTime() - start) / 1_000_000.0
                check(actual == rows)
                elapsed
            }.sorted()
            val line = String.format(Locale.ROOT,
                "ROOM size=10000 events=30000 series=%d first_read_ms=%.2f n=5 p50_ms=%.2f max_ms=%.2f storage=in_memory",
                rows.mapNotNull { it.seriesId }.distinct().size, firstMs, samples[2], samples.last())
            Log.i("OtakuSearchPerf", line)
            instrumentation.sendStatus(2, Bundle().apply { putString("stream", "$line\n") })
        } finally { db.close() }
    }
}
