package com.example.otakumaster.ui.screens.add

import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.otakumaster.data.db.OtakuDatabase
import com.example.otakumaster.data.db.entities.AnimeEntity
import com.example.otakumaster.data.repository.AnimeSeriesRepository
import com.example.otakumaster.ui.theme.OtakuMasterTheme
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SeriesManagementUiTest {
    @get:Rule val compose = createComposeRule()
    private lateinit var db: OtakuDatabase
    private lateinit var repo: AnimeSeriesRepository
    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(InstrumentationRegistry.getInstrumentation().targetContext, OtakuDatabase::class.java).build()
        repo = AnimeSeriesRepository(db)
    }
    @After fun cleanup() { db.close() }
    private fun waitText(text: String) = compose.waitUntil(5000) { compose.onAllNodesWithText(text).fetchSemanticsNodes().isNotEmpty() }
    private fun waitTag(tag: String) = compose.waitUntil(5000) { compose.onAllNodesWithTag(tag).fetchSemanticsNodes().isNotEmpty() }
    private fun waitEnabled(tag: String) = compose.waitUntil(5000) { compose.onAllNodes(hasTestTag(tag) and isEnabled()).fetchSemanticsNodes().isNotEmpty() }

    @Test fun managementSearchCreateAndEmptyFilter() {
        val ids = runBlocking {
            val w = requireNotNull(repo.createManagedSeries("物语系列")); val f = requireNotNull(repo.createManagedSeries("Fate"))
            db.animeDao().insert(AnimeEntity(id = "a", title = "a", currentStatus = "plan", createdAt = 1, seriesId = w.id))
            w.id to f.id
        }
        compose.setContent { OtakuMasterTheme { ManageSeriesScreen(repo, {}, {}) } }
        waitTag("manage_series_more_${ids.first}")
        val input = compose.onNodeWithTag("manage_series_search")
        val plus = compose.onNodeWithTag("manage_series_create")
        plus.assertIsNotEnabled()
        input.performTextReplacement("Fate"); plus.assertIsNotEnabled()
        input.performTextReplacement("wyxl"); waitText("物语系列")
        compose.onNodeWithTag("manage_series_search_clear").performClick()
        waitTag("manage_series_more_${ids.second}")
        compose.onNodeWithTag("manage_series_empty_filter").performClick()
        compose.waitUntil(5000) { compose.onAllNodesWithText("显示 1 / 2 个系列").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("物语系列").assertDoesNotExist()
        input.performTextReplacement("新建系列"); waitEnabled("manage_series_create"); plus.performClick()
        waitText("显示 2 / 3 个系列")
        compose.onNodeWithText("新建系列").assertExists()
        assertEquals(1, runBlocking { db.animeSeriesDao().countByExactNameActive("新建系列") })
    }
    @Test fun deleteHintExactlyMatchesChoiceAndReopenDefaultsUnchecked() {
        val s = runBlocking {
            val series = requireNotNull(repo.createManagedSeries("Fate"))
            repeat(12) { db.animeDao().insert(AnimeEntity(id = "m$it", title = "m$it", currentStatus = "plan", createdAt = 1, seriesId = series.id)) }
            series
        }
        val show = mutableStateOf(true)
        compose.setContent { OtakuMasterTheme {
            if (show.value) SeriesManageDeleteDialog(repo, s.id, s.name, onDismiss = { show.value = false }, onDeleted = { show.value = false })
        } }
        waitText("所有关联番剧均改为无系列")
        val checkbox = compose.onNodeWithTag("manage_series_delete_members")
        checkbox.assertIsOff().performClick().assertIsOn()
        compose.onNodeWithText("将同时删除系列中的12部番剧").assertExists()
        compose.onNodeWithText("所有关联番剧均改为无系列").assertDoesNotExist()
        compose.onNodeWithText("取消").performClick()
        compose.runOnIdle { show.value = true }
        waitText("所有关联番剧均改为无系列")
        checkbox.assertIsOff()
        compose.onNodeWithText("删除").performClick()
        compose.waitUntil(5000) { !show.value }
        assertEquals(12, runBlocking { (0 until 12).count { db.animeDao().getActiveById("m$it")?.let { anime -> anime.seriesId == null } == true } })
    }
    @Test fun renameCapsuleAndDuplicateProtection() {
        val s = runBlocking { repo.createManagedSeries("Other"); requireNotNull(repo.createManagedSeries("Fate")) }
        val show = mutableStateOf(true)
        compose.setContent { OtakuMasterTheme {
            if (show.value) SeriesManageRenameDialog(repo, s.id, s.name, onDismiss = { show.value = false }, onSaved = { show.value = false })
        } }
        waitText("名称未改变")
        compose.onNodeWithTag("manage_series_rename_input_pill", useUnmergedTree = true).assertExists()
        val field = compose.onNodeWithTag("manage_series_rename_input")
        val save = compose.onNodeWithText("保存")
        save.assertIsNotEnabled()
        field.performTextReplacement("Other"); waitText("已存在同名系列"); save.assertIsNotEnabled()
        field.performTextReplacement("Fate New"); save.assertIsEnabled().performClick()
        compose.waitUntil(5000) { !show.value }
        assertEquals("Fate New", runBlocking { repo.getActiveById(s.id)?.name })
    }
}
