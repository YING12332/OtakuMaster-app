package com.example.otakumaster.benchmark.search

import com.example.otakumaster.core.search.SearchDocumentBuilder
import com.example.otakumaster.core.search.pinyin.PinyinProvider
import com.example.otakumaster.data.query.HomeSearchRecord
import com.example.otakumaster.ui.screens.home.model.AnimeStatusTab
import com.example.otakumaster.ui.screens.home.model.HomeLibrarySort
import com.example.otakumaster.ui.screens.home.search.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import java.util.Locale

/** D3：可在宿主 JVM 与 Android 上使用同一套合成数据、请求及计时口径。仅测试源码。 */
internal object HomeSearchBenchmark {
    private val titles = listOf(
        "夏日重现", "Fate/stay night", "葬送的芙莉莲", "魔法少女小圆", "CLANNAD",
        "轻音少女！", "【我推的孩子】", "Re:从零开始的异世界生活", "STEINS;GATE",
        "愛麗絲與藏六", "86－不存在的战区", "あの日見た花の名前を僕達はまだ知らない。",
        "Angel Beats!", "孤独摇滚", "夏目友人帐", "进击的巨人", "重启人生",
        "Fate/Zero 命运之夜", "世界 100%", "A👩‍💻B Cafe\u0301", "長門有希ちゃんの消失",
        "四月是你的谎言", "安达与岛村", "异世界归来的舅舅"
    )
    private val statuses = listOf("plan", "watching", "completed", "dropped")
    private val longTitle = "重长行乐朝还觉数藏".repeat(32) + "：特别篇👩‍💻"

    /** unique 用不同编号确保不同原标题；长标题仅占约 1%，避免数据不切实际。 */
    fun records(size: Int, unique: Boolean): List<HomeSearchRecord> = List(size) { i ->
        val n = if (unique) i else i % 120
        val base = if (n % 101 == 100) longTitle else titles[n % titles.size]
        val title = "$base · ${n / titles.size + 1}"
        val series = if (i % 5 < 3) "s${i / 5}" else null
        HomeSearchRecord("a${i.toString().padStart(6, '0')}", title, statuses[(i / 7) % 4],
            series, series?.let { "系列 $it" }, i.toLong(), size.toLong() - i)
    }

    private data class Workload(val name: String, val request: HomeSearchRequest)
    private val workloads = listOf(
        Workload("pinyin_initial", HomeSearchRequest.fromRaw("xrcx")),
        Workload("full_pinyin", HomeSearchRequest.fromRaw("xia")),
        Workload("english_initial", HomeSearchRequest.fromRaw("fs")),
        Workload("broad_letter", HomeSearchRequest.fromRaw("a")),
        Workload("no_hit", HomeSearchRequest.fromRaw("§§不存在§§")),
        Workload("all_name_sort", HomeSearchRequest.fromRaw(sort = HomeLibrarySort.NameAscending)),
        Workload("category_fold", HomeSearchRequest.fromRaw("a", AnimeStatusTab.PLAN, true, HomeLibrarySort.NameDescending))
    )
    private fun ms(start: Long): Double = (System.nanoTime() - start) / 1_000_000.0
    private fun fmt(value: Double): String = String.format(Locale.ROOT, "%.2f", value)
    private fun heap(): Long = Runtime.getRuntime().let { it.totalMemory() - it.freeMemory() }
    private fun mib(value: Long): String = fmt(value / 1048576.0)
    // GC 只用于估算保留堆，不在计时样本内执行；不是精确分配统计或进程 RSS。
    private fun settledHeap(): Long { System.gc(); Thread.sleep(100); return heap() }

    suspend fun run(size: Int, unique: Boolean, provider: PinyinProvider,
                    samples: Int = 5, emit: (String) -> Unit) {
        require(size >= 100 && samples >= 3)
        val records = records(size, unique)
        val baseline = settledHeap()
        val index = HomeSearchIndex(SearchDocumentBuilder(provider))
        val start = System.nanoTime()
        val snapshot = index.prepare(records)
        val buildMs = ms(start)
        check(snapshot.recordCount == size)
        check(snapshot.distinctTitleCount == if (unique) size else minOf(size, 120))
        val retained = settledHeap() - baseline
        emit("DATA size=$size unique=$unique titles=${snapshot.distinctTitleCount} build_ms=${fmt(buildMs)} retained_heap_delta_mib=${mib(retained)} max_heap_mib=${mib(Runtime.getRuntime().maxMemory())}")
        for (work in workloads) {
            // 每种请求各自预热；样本包含匹配、高亮、筛选、排序、聚合及 dispatcher 切换。
            repeat(2) { HomeSearchEngine.search(snapshot, work.request) }
            val times = DoubleArray(samples)
            var count = -1
            var groups = -1
            repeat(samples) { i ->
                val begin = System.nanoTime()
                val result = HomeSearchEngine.search(snapshot, work.request)
                times[i] = ms(begin)
                check(result.request == work.request && result.libraryCount == size)
                check(result.animeCount <= result.categoryCount)
                check(result.items.size == if (work.request.folded) result.groupCount else result.animeCount)
                if (count >= 0) check(count == result.animeCount && groups == result.groupCount)
                count = result.animeCount; groups = result.groupCount
                if (work.name == "no_hit") check(count == 0)
                if (work.name == "all_name_sort") check(count == size)
                if (work.name == "pinyin_initial" || work.name == "english_initial") check(count > 0)
                if (work.name == "broad_letter") check(result.items.all { it.displayTitle.contains("a", ignoreCase = true) })
                if (work.name == "full_pinyin") {
                    check(count > 0)
                    check(result.items.none { it.displayTitle.startsWith("魔法少女小圆") })
                }
            }
            times.sort()
            emit("QUERY size=$size unique=$unique case=${work.name} hits=$count groups=$groups n=$samples p50_ms=${fmt(times[times.size / 2])} max_ms=${fmt(times.last())}")
        }
        val unchangedStart = System.nanoTime()
        check(index.prepare(records, snapshot) === snapshot)
        val unchangedMs = ms(unchangedStart)
        val updated = records.toMutableList().apply { this[0] = this[0].copy(title = "新增标题 · 独立修订版本") }
        val updateStart = System.nanoTime()
        val changed = index.prepare(updated, snapshot)
        val updateMs = ms(updateStart)
        check(changed.entries[0].document !== snapshot.entries[0].document)
        check(changed.entries[1].document === snapshot.entries[1].document)
        val status = updated.toMutableList().apply { this[0] = this[0].copy(currentStatus = "dropped") }
        val statusStart = System.nanoTime()
        val statusSnapshot = index.prepare(status, changed)
        val statusMs = ms(statusStart)
        check(statusSnapshot.entries[0].document === changed.entries[0].document)
        emit("UPDATE size=$size unique=$unique unchanged_ms=${fmt(unchangedMs)} rename_ms=${fmt(updateMs)} status_ms=${fmt(statusMs)}")
        if (size == 10_000 && unique) burst(records, index, snapshot, emit)
        emit("DONE size=$size unique=$unique")
    }

    /** 真实控制器快速输入，预建索引复用；不把输入节奏当作防抖。 */
    private suspend fun burst(records: List<HomeSearchRecord>, index: HomeSearchIndex,
                              snapshot: HomeSearchSnapshot, emit: (String) -> Unit) = coroutineScope {
        var subscriptions = 0
        var started = 0
        var cancelled = 0
        val controller = HomeSearchController(this, { subscriptions++; flowOf(records) },
            { rows, old -> index.prepare(rows, old ?: snapshot) }, search = { s, q ->
                started++
                try { HomeSearchEngine.search(s, q) } catch (e: CancellationException) { cancelled++; throw e }
            })
        try {
            suspend fun ready(keyword: String) = withTimeout(60_000L) {
                controller.state.filterIsInstance<HomeSearchUiState.Ready>().first { it.request.keyword == keyword }
            }
            ready("")
            val first = started
            for (q in listOf("x", "xr", "xrc")) {
                controller.updateRequest(HomeSearchRequest.fromRaw(q)); delay(8)
            }
            val begin = System.nanoTime()
            controller.updateRequest(HomeSearchRequest.fromRaw("xrcx"))
            val result = ready("xrcx").result
            val elapsed = ms(begin)
            check(result.animeCount > 0 && subscriptions == 1)
            emit("BURST size=10000 started=${started - first} cancelled=$cancelled subscriptions=$subscriptions final_ready_ms=${fmt(elapsed)} hits=${result.animeCount}")
        } finally { controller.close() }
    }
}
