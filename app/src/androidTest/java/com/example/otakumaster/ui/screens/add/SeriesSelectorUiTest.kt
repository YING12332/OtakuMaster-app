package com.example.otakumaster.ui.screens.add

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.otakumaster.data.db.OtakuDatabase
import com.example.otakumaster.data.db.entities.AnimeSeriesEntity
import com.example.otakumaster.data.repository.AnimeSeriesRepository
import com.example.otakumaster.ui.components.SeriesQueryCard
import com.example.otakumaster.ui.components.SeriesSelectorDialog
import com.example.otakumaster.ui.theme.OtakuMasterTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference

@RunWith(AndroidJUnit4::class)
class SeriesSelectorUiTest {
    @get:Rule val compose = createComposeRule()
    private fun row(id: String, name: String = id, time: Long = 0) = AnimeSeriesEntity(id = id, name = name, createdAt = time)
    private fun bounds(tag: String) = compose.onNodeWithTag(tag, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
    private fun waitTag(tag: String) = compose.waitUntil(5000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }

    @Test fun selectionFarDownListKeepsOrderScrollPositionAndSnapshot() {
        val records = (1..120).map { row("s$it", "系列 $it", it.toLong()) }
        val loads = AtomicInteger()
        val selected = AtomicReference<AnimeSeriesEntity?>(null)
        compose.setContent { OtakuMasterTheme {
            SeriesSelectorDialog("s1", "系列 1", loadSeries = { loads.incrementAndGet(); records },
                createSeries = { error("不能创建") }, activeSeries = { id -> records.firstOrNull { it.id == id } },
                onDismiss = {}, onConfirm = { selected.set(it) })
        } }
        waitTag("series_option_s120")
        compose.onNodeWithTag("series_option_s1").assertDoesNotExist()
        val list = compose.onNodeWithTag("series_candidate_list")
        // 直接滚动到靠后候选；稳定 key 定位，不假设短屏是否有滚动头部。
        list.performScrollToKey("series:s20")
        val target = compose.onNodeWithTag("series_option_s20")
        val before = bounds("series_option_s20")
        target.performClick().assertIsSelected()
        assertEquals(before, bounds("series_option_s20"))
        // 误选后直接点相邻项，不借助第二次滚动定位。
        val other = compose.onNodeWithTag("series_option_s19").assertIsDisplayed()
        val otherBefore = bounds("series_option_s19")
        other.performClick().assertIsSelected()
        assertEquals(otherBefore, bounds("series_option_s19"))
        assertEquals(before, bounds("series_option_s20"))
        target.assertIsNotSelected()
        assertEquals(1, loads.get())
        compose.onNodeWithText("确定").performClick()
        compose.waitUntil(5000) { selected.get() != null }
        assertEquals("s19", selected.get()?.id)
    }
    @Test fun sameNameDisablesPlusAndPinyinSearchDoesNotReloadOrResetSelection() {
        val records = listOf(row("w", "物语系列", 10), row("f", "Fate 系列", 1))
        val loads = AtomicInteger()
        compose.setContent { OtakuMasterTheme {
            SeriesSelectorDialog("f", "Fate 系列", loadSeries = { loads.incrementAndGet(); records },
                createSeries = { error("不能创建") }, activeSeries = { id -> records.firstOrNull { it.id == id } },
                onDismiss = {}, onConfirm = {})
        } }
        waitTag("series_option_w")
        val input = compose.onNodeWithTag("add_series_search")
        val plus = compose.onNodeWithTag("add_series_create")
        plus.assertIsNotEnabled()
        input.performTextInput(" Fate 系列 ")
        plus.assertIsNotEnabled()
        input.performTextReplacement("wyxl")
        compose.waitUntil(5000) { compose.onAllNodesWithTag("series_option_w").fetchSemanticsNodes().isNotEmpty() &&
            compose.onAllNodesWithTag("series_option_f").fetchSemanticsNodes().isEmpty() }
        plus.assertIsEnabled()
        compose.onNodeWithText("已选：Fate 系列").assertExists()
        input.performTextReplacement("wuyu")
        waitTag("series_option_w")
        compose.onNodeWithTag("add_series_search_clear").performClick()
        waitTag("series_option_f")
        assertEquals(1, loads.get())
        compose.onNodeWithTag("series_option_f").assertIsSelected()
    }
    @Test fun failedLoadAndCreatePreserveDraftAndRetry() {
        val loads = AtomicInteger()
        val attempts = AtomicInteger()
        val old = row("old", "已有系列")
        compose.setContent { OtakuMasterTheme {
            SeriesSelectorDialog("old", old.name, loadSeries = {
                if (loads.incrementAndGet() == 1) error("模拟失败") else listOf(old)
            }, createSeries = { attempts.incrementAndGet(); error("模拟创建失败") },
                activeSeries = { old }, onDismiss = {}, onConfirm = {})
        } }
        compose.waitUntil(5000) { compose.onAllNodesWithText("系列读取失败 · 重试").fetchSemanticsNodes().isNotEmpty() }
        val plus = compose.onNodeWithTag("add_series_create")
        val input = compose.onNodeWithTag("add_series_search")
        plus.assertIsNotEnabled()
        compose.onNodeWithText("确定").assertIsNotEnabled()
        compose.onNodeWithText("系列读取失败 · 重试").performClick()
        waitTag("series_option_old")
        input.performTextInput("新系列")
        plus.assertIsEnabled().performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithText("系列创建失败，请重试").fetchSemanticsNodes().isNotEmpty() }
        input.assertTextContains("新系列")
        compose.onNodeWithText("已选：已有系列").assertExists()
        plus.assertIsEnabled()
        assertEquals(1, attempts.get())
    }
    @Test fun invalidatedSelectionCannotCommitOrSilentlyClear() {
        val loads = AtomicInteger()
        val confirms = AtomicInteger()
        val old = row("old", "已有系列")
        compose.setContent { OtakuMasterTheme {
            SeriesSelectorDialog("old", old.name, loadSeries = { if (loads.incrementAndGet() == 1) listOf(old) else emptyList() },
                createSeries = { null }, activeSeries = { null }, onDismiss = {}, onConfirm = { confirms.incrementAndGet() })
        } }
        waitTag("series_option_old")
        compose.onNodeWithText("确定").assertIsEnabled().performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithText("所选系列已不存在，请重新选择").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("确定").assertIsNotEnabled()
        assertEquals(0, confirms.get())
        compose.onNodeWithText("已选：已有系列").assertExists()
    }
    @Test fun legacyWrapperRetainsExplicitNullConfirmationContract() {
        val db = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext,
            OtakuDatabase::class.java).build()
        try {
            val repo = AnimeSeriesRepository(db)
            val series = runBlocking { repo.createOrGetActiveSeries("旧系列") }
            val visible = mutableStateOf(true)
            val called = AtomicInteger()
            val result = AtomicReference<AnimeSeriesEntity?>(series)
            compose.setContent { OtakuMasterTheme {
                SeriesQueryCard(visible.value, repo, series.id, onDismiss = { visible.value = false },
                    onConfirm = { result.set(it); called.incrementAndGet(); visible.value = false })
            } }
            waitTag("series_option_${series.id}")
            compose.onNodeWithText("无系列").performClick()
            compose.onNodeWithText("确定").performClick()
            compose.waitUntil(5000) { called.get() == 1 }
            assertNull(result.get())
        } finally { db.close() }
    }
    @Test fun directCreationPersistsButCancelDoesNotCommitAssociation() {
        val db = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext,
            OtakuDatabase::class.java).build()
        try {
            val repo = AnimeSeriesRepository(db)
            val original = runBlocking { repo.createOrGetActiveSeries("原系列") }
            val visible = mutableStateOf(true)
            val confirms = AtomicInteger()
            compose.setContent { OtakuMasterTheme {
                if (visible.value) SeriesSelectorDialog(original.id, original.name,
                    loadSeries = { repo.listCreatedAtDesc() },
                    createSeries = { repo.createOrGetActiveSeries(it) }, activeSeries = { repo.getActiveById(it) },
                    onDismiss = { visible.value = false }, onConfirm = { confirms.incrementAndGet() })
            } }
            waitTag("series_option_${original.id}")
            compose.onNodeWithTag("add_series_search").performTextInput("新系列")
            compose.onNodeWithTag("add_series_create").assertIsEnabled().performClick()
            compose.waitUntil(5000) { compose.onAllNodesWithText("已选：新系列").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("取消").performClick()
            compose.onNodeWithTag("add_series_dialog").assertDoesNotExist()
            assertEquals(0, confirms.get())
            assertTrue(runBlocking { repo.existsExactName("新系列") })
            assertNotNull(runBlocking { repo.getActiveById(original.id) })
        } finally { db.close() }
    }

}
