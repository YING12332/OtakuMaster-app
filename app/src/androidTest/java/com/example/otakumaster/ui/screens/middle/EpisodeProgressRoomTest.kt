package com.example.otakumaster.ui.screens.middle

import androidx.room.Room
import androidx.room.withTransaction
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.otakumaster.data.db.OtakuDatabase
import com.example.otakumaster.data.db.entities.AnimeEntity
import com.example.otakumaster.data.repository.AnimeRepository
import com.example.otakumaster.data.repository.EpisodeAdjustmentResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class EpisodeProgressRoomTest {
    // 只使用独立的内存数据库，不读取、不修改真实番剧存档。
    private suspend fun fixture(block: suspend (OtakuDatabase, AnimeRepository) -> Unit) {
        val db = Room.inMemoryDatabaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            OtakuDatabase::class.java
        ).build()
        try {
            block(db, AnimeRepository(db))
        } finally {
            db.close()
        }
    }

    private fun anime(id: String, episode: Int?, deleted: Boolean = false) = AnimeEntity(
        id = id, title = "测试$id", description = "保留简介", currentStatus = "watching",
        tags = listOf("测试标签"), createdAt = 1L, episode = episode, isDeleted = deleted
    )

    @Test fun concurrentIncrementsReadLatestEpisodeAndPreserveOtherFields() = runBlocking<Unit> {
        fixture { db, repo ->
            val original = anime("a", 10)
            db.animeDao().insert(original)
            coroutineScope {
                repeat(40) {
                    launch(Dispatchers.Default) {
                        assertEquals(EpisodeAdjustmentResult.Updated, repo.adjustEpisode("a", 1))
                    }
                }
            }
            assertEquals(original.copy(episode = 50), repo.getById("a"))
            val observed = withTimeout(10_000) {
                repo.observeWatchingAnime().first { it.singleOrNull()?.episode == 50 }
            }
            assertEquals(original.copy(episode = 50), observed.single())
        }
    }

    @Test fun slowFirstWriteDoesNotLoseClicksAndCompleteRunsAfterAllAdjustments() = runBlocking<Unit> {
        fixture { db, repo ->
            db.animeDao().insert(anime("a", 10))
            val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
            val firstStarted = CompletableDeferred<Unit>()
            val releaseFirst = CompletableDeferred<Unit>()
            val completed = CompletableDeferred<Boolean>()
            val messages = mutableListOf<String>()
            try {
                val queue = EpisodeActionQueue(scope,
                    adjust = { id, delta ->
                        if (firstStarted.complete(Unit)) releaseFirst.await()
                        if (id == "fail") error("模拟单次写入失败")
                        repo.adjustEpisode(id, delta)
                    },
                    complete = { id ->
                        db.withTransaction { repo.changeStatus(id, "completed") }
                    },
                    onMessage = {
                        messages.add(it)
                        if (it == "移动成功") completed.complete(true)
                        if (it == "移动失败") completed.complete(false)
                    }
                )

                // 首次写入被人为阻塞，后续操作全部发生于旧计数仍为 10 的时候。
                queue.adjust("a", 1)
                withTimeout(10_000) { firstStarted.await() }
                // 此时应该先处理 -25：即使后续有 +25，该次操作仍应因负数而拒绝。
                queue.adjust("a", -25)
                repeat(9) { queue.adjust("a", 1) }
                queue.adjust("a", 5)
                queue.adjust("a", -1)
                queue.adjust("fail", 1) // 单次错误不能杀死队列。
                queue.adjust("a", 25)
                queue.complete("a")
                assertEquals(10, repo.getById("a")!!.episode)
                releaseFirst.complete(Unit)
                assertTrue(withTimeout(10_000) { completed.await() })
                assertEquals(49, repo.getById("a")!!.episode)
                assertEquals("completed", repo.getById("a")!!.currentStatus)
                assertEquals(listOf("无法小于0", "修改失败", "移动成功"), messages.toList())
                assertTrue(withTimeout(10_000) { repo.observeWatchingAnime().first() }.isEmpty())
            } finally {
                scope.coroutineContext[Job]!!.cancelAndJoin()
            }
        }
    }

    @Test fun invalidAdjustmentsDoNotChangeStoredEpisode() = runBlocking<Unit> {
        fixture { db, repo ->
            db.animeDao().insert(anime("zero", 0))
            db.animeDao().insert(anime("null", null))
            db.animeDao().insert(anime("max", Int.MAX_VALUE))
            db.animeDao().insert(anime("deleted", 5, deleted = true))
            assertEquals(EpisodeAdjustmentResult.BelowZero, repo.adjustEpisode("zero", -1))
            assertEquals(EpisodeAdjustmentResult.NotRecorded, repo.adjustEpisode("null", 1))
            assertEquals(EpisodeAdjustmentResult.Overflow, repo.adjustEpisode("max", 1))
            assertEquals(EpisodeAdjustmentResult.NotFound, repo.adjustEpisode("deleted", 1))
            assertEquals(EpisodeAdjustmentResult.NotFound, repo.adjustEpisode("missing", 1))
            assertEquals(0, repo.getById("zero")!!.episode)
            assertNull(repo.getById("null")!!.episode)
            assertEquals(Int.MAX_VALUE, repo.getById("max")!!.episode)
            assertEquals(5, repo.getById("deleted")!!.episode)
            assertEquals(EpisodeAdjustmentResult.Updated, repo.adjustEpisode("zero", 1))
            assertEquals(EpisodeAdjustmentResult.Updated, repo.adjustEpisode("zero", -1))
            assertEquals(0, repo.getById("zero")!!.episode)
        }
    }
}
