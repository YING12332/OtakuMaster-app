package com.example.otakumaster.ui.screens.home.model

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Test
import kotlin.random.Random

class HomeRandomDrawControllerTest {
    private fun anime(id: String, status: String = "plan") = HomeRandomAnime(id, id, status, null, emptyList())
    private class Fixture(scope: CoroutineScope, val rows: MutableMap<String, HomeRandomAnime>) {
        var loads = 0
        var failLoad = false
        var failLookup = false
        var gate: CompletableDeferred<Unit>? = null
        val controller = HomeRandomDrawController(scope, {
            loads++
            if (failLoad) error("load")
            rows.values.filter { it.status == "plan" }.map { it.id } +
                rows.values.filter { it.status == "plan" }.map { it.id } // 重复 ID 防护
        }, { id ->
            gate?.await()
            if (failLookup) error("lookup")
            rows[id]
        }, Random(42))
        suspend fun ready() = withTimeout(5000) {
            controller.state.first { it != null && !it.busy }!!
        }
    }
    private fun fixture(scope: CoroutineScope, n: Int = 5) = Fixture(scope,
        (1..n).associate { "$it" to anime("$it") }.toMutableMap())

    @Test fun drawsEveryIdOnceAndDoesNotReload() = runBlocking {
        val f = fixture(this, 50)
        f.rows["watch"] = anime("watch", "watching")
        f.controller.open()
        val seen = mutableSetOf<String>()
        repeat(50) { i ->
            val s = f.ready()
            check(s.drawn == i + 1 && s.total == 50)
            check(seen.add(s.current!!.id))
            if (i < 49) f.controller.nextOrRetry()
        }
        check(!f.ready().canNext && f.loads == 1)
        f.controller.nextOrRetry()
        check(f.ready().drawn == 50)
    }
    @Test fun reopeningRebuildsPool() = runBlocking {
        val f = fixture(this, 2)
        f.controller.open(); f.ready(); f.controller.close()
        check(f.controller.state.value == null)
        f.rows["3"] = anime("3")
        f.controller.open()
        check(f.ready().drawn == 1 && f.ready().total == 3 && f.loads == 2)
    }
    @Test fun emptyAndSingleHaveNoNext() = runBlocking {
        for (n in 0..1) {
            val f = fixture(this, n)
            f.controller.open()
            val s = f.ready()
            check(s.drawn == n && s.total == n && !s.canNext)
        }
    }
    @Test fun detailReturnPreservesCurrentAndRemainingOrder() = runBlocking {
        val f = fixture(this)
        val control = fixture(this)
        f.controller.open(); control.controller.open()
        f.ready(); control.ready()
        f.controller.nextOrRetry(); control.controller.nextOrRetry()
        val before = f.ready(); check(before == control.ready())
        var navigated: String? = null
        f.controller.openDetail { navigated = it }
        check(f.ready().hidden && navigated == before.currentId)
        f.controller.resume(); check(f.ready() == before)
        repeat(3) {
            f.controller.nextOrRetry(); control.controller.nextOrRetry()
            check(f.ready() == control.ready())
        }
        check(f.loads == 1)
    }
    @Test fun detailReturnRefreshesStatusAndMetadata() = runBlocking {
        val f = fixture(this)
        f.controller.open(); val old = f.ready()
        f.controller.openDetail {}; f.ready()
        val id = old.currentId!!
        f.rows[id] = anime(id, "watching").copy(title = "更新", tags = listOf("新标签"), episode = 2)
        f.controller.resume(); val updated = f.ready()
        check(updated.current == f.rows[id] && updated.drawn == old.drawn && updated.remaining == old.remaining)
        f.controller.nextOrRetry(); check(f.ready().currentId != id)
    }
    @Test fun deletionOnReturnKeepsProgressAndAllowsNext() = runBlocking {
        val f = fixture(this)
        f.controller.open(); val id = f.ready().currentId!!
        f.controller.openDetail {}; f.ready(); f.rows.remove(id)
        f.controller.resume(); val missing = f.ready()
        check(missing.current == null && missing.currentId == id && missing.drawn == 1 && missing.canNext)
        f.controller.nextOrRetry(); check(f.ready().currentId != id && f.ready().drawn == 2)
    }
    @Test fun invalidRemainingCandidatesAreSkipped() = runBlocking {
        val f = fixture(this)
        f.controller.open(); val initial = f.ready()
        val others = f.rows.keys.filter { it != initial.currentId }
        f.rows.remove(others[0]); f.rows[others[1]] = anime(others[1], "completed")
        val seen = mutableSetOf(initial.currentId)
        while (f.ready().canNext) {
            f.controller.nextOrRetry(); seen.add(f.ready().currentId)
        }
        check(f.ready().total == 3 && f.ready().drawn == 3 && seen.size == 3)
        check(others[0] !in seen && others[1] !in seen)
    }
    @Test fun failuresAreRetryableWithoutConsumingNextId() = runBlocking {
        val f = fixture(this)
        f.failLoad = true; f.controller.open()
        check(f.ready().failed == HomeRandomOperation.Load)
        f.failLoad = false; f.controller.nextOrRetry(); val first = f.ready()
        f.failLookup = true; f.controller.nextOrRetry()
        check(f.ready().failed == HomeRandomOperation.Next && f.ready().remaining == first.remaining)
        f.failLookup = false; f.controller.nextOrRetry()
        check(f.ready().drawn == 2 && f.ready().currentId != first.currentId && f.loads == 2)
    }
    @Test fun rapidClicksAndCloseWhileLoading() = runBlocking {
        val f = fixture(this)
        f.gate = CompletableDeferred()
        f.controller.open(); repeat(20) { f.controller.open(); f.controller.nextOrRetry() }
        yield(); check(f.loads == 1 && f.controller.state.value!!.busy)
        f.controller.close(); f.gate!!.complete(Unit); yield()
        check(f.controller.state.value == null)
        f.controller.open(); check(f.ready().drawn == 1 && f.loads == 2)
        f.gate = CompletableDeferred()
        f.controller.nextOrRetry(); repeat(20) { f.controller.nextOrRetry() }
        f.gate!!.complete(Unit); check(f.ready().drawn == 2)
    }
    @Test fun deletedCardCannotNavigateAndExhaustedSessionSurvivesDetail() = runBlocking {
        val f = fixture(this, 1)
        f.controller.open(); val last = f.ready()
        f.controller.openDetail {}; f.ready(); f.controller.resume()
        check(f.ready() == last && !f.ready().canNext)
        f.rows.clear(); f.controller.openDetail { error("deleted item must not navigate") }
        val s = f.ready(); check(s.current == null && !s.hidden && !s.canNext && s.failed == null)
    }
}
