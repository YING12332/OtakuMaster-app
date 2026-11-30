package com.example.otakumaster.ui.screens.home

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.otakumaster.ui.screens.home.model.*
import com.example.otakumaster.ui.screens.home.components.HomeLibraryToolbar
import com.example.otakumaster.ui.theme.OtakuMasterTheme
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.runner.RunWith
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import com.example.otakumaster.data.query.HomeSearchRecord
import com.example.otakumaster.ui.screens.home.search.HomeSearchSession
import com.example.otakumaster.ui.screens.home.search.HomeSearchEngine
import com.example.otakumaster.ui.screens.home.search.HomeSearchRequest
import kotlinx.coroutines.runBlocking

@RunWith(AndroidJUnit4::class)
class HomeSortFilterUiTest {
    @get:Rule val compose = createComposeRule()
    private val options = listOf(HomeTagOption("校园", 5), HomeTagOption("恋爱", 3))

    @Test fun draftChangesOnlyApplyTogether() {
        var applied: HomeSortFilterSettings? = null
        compose.setContent { OtakuMasterTheme { HomeSortFilterContent(HomeSortFilterSettings(), options,
            onBack = {}, onApply = { applied = it }) } }
        compose.onNodeWithTag("sort_basis_Title").performClick()
        compose.onNodeWithTag("sort_filter_content").performScrollToNode(hasTestTag("sort_direction_ASC"))
        compose.onNodeWithTag("sort_direction_ASC").performClick()
        compose.onNodeWithTag("sort_filter_content").performScrollToNode(hasTestTag("tag_option_校园"))
        compose.onNodeWithTag("tag_option_校园").performClick()
        compose.runOnIdle { assertNull(applied) }
        compose.onNodeWithTag("sort_filter_apply").performClick()
        compose.runOnIdle { assertEquals(HomeSortFilterSettings(HomeLibrarySort.NameAscending, HomeTagFilter.of(listOf("校园"))), applied) }
    }
    @Test fun resetRemainsDraftUntilApplyAndBackDoesNotApply() {
        var backed = false
        var applied: HomeSortFilterSettings? = null
        val initial = HomeSortFilterSettings(HomeLibrarySort.TraceOldest, HomeTagFilter.of(listOf("校园"), HomeTagMatchMode.Any))
        compose.setContent { OtakuMasterTheme { HomeSortFilterContent(initial, options,
            onBack = { backed = true }, onApply = { applied = it }) } }
        compose.onNodeWithTag("sort_filter_reset").performClick()
        compose.onNodeWithContentDescription("返回").performClick()
        compose.runOnIdle { assertTrue(backed); assertNull(applied) }
        compose.onNodeWithTag("sort_filter_apply").performClick()
        compose.runOnIdle { assertEquals(HomeSortFilterSettings(), applied) }
    }
    @Test fun formalToolbarOpensPageInsteadOfMenu() {
        var opens = 0
        compose.setContent { OtakuMasterTheme { HomeLibraryToolbar(AnimeStatusTab.ALL, {}, false, {},
            HomeLibrarySort.Recent, {}, HomeLibraryDisplayMode.Grid, {}, onOpenSortFilter = { opens++ }) } }
        compose.onNodeWithContentDescription("排序与筛选：最近变更").performClick()
        compose.runOnIdle { assertEquals(1, opens) }
        compose.onNodeWithText("名称 A–Z").assertDoesNotExist()
    }
    @Test fun actualAndroidIcuMixedInitialsEnglishFirstBothDirections() = runBlocking {
        val titles = listOf("不不不", "abc", "啊不啊", "bbb", "不啊不", "啊啊啊", "aaa")
        val session = HomeSearchSession()
        val rows = titles.mapIndexed { i, title ->
            HomeSearchRecord(i.toString(), title, "plan", null, null, 1, 1)
        }
        val snapshot = session.prepare(rows, null)
        // 模拟新首页控制器没有 previous，仍复用同一返回栈的成功快照。
        assertSame(snapshot, session.prepare(rows, null))
        suspend fun ordered(sort: HomeLibrarySort) = HomeSearchEngine.search(snapshot,
            HomeSearchRequest.fromRaw(sort = sort)).items.map { it.displayTitle }
        assertEquals(listOf("aaa", "啊啊啊", "啊不啊", "abc", "不啊不", "bbb", "不不不"), ordered(HomeLibrarySort.NameAscending))
        assertEquals(listOf("bbb", "不不不", "不啊不", "abc", "啊不啊", "aaa", "啊啊啊"), ordered(HomeLibrarySort.NameDescending))
    }
}
