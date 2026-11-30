package com.example.otakumaster.ui.screens.home

import android.content.Context
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.example.otakumaster.data.preferences.HomePreferences
import com.example.otakumaster.ui.screens.home.model.HomeLibraryDisplayMode
import java.util.UUID
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** 独立测试包的临时偏好文件，不读写用户的正式首页偏好。 */
// R1：临时文件改为目标应用 Context 下的随机名称；instrumentation Context 可能无写入权限。
@RunWith(AndroidJUnit4::class)
class HomeDisplayPreferencesTest {
    @Test fun restoresBothModesFromNewWrapper() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "test_home_" + UUID.randomUUID()
        try {
            val prefs = context.getSharedPreferences(name, Context.MODE_PRIVATE)
            val first = HomePreferences(prefs)
            assertEquals(HomeLibraryDisplayMode.Grid, first.readDisplayMode())
            first.saveDisplayMode(HomeLibraryDisplayMode.List)
            assertEquals(HomeLibraryDisplayMode.List,
                HomePreferences(context.getSharedPreferences(name, Context.MODE_PRIVATE)).readDisplayMode())
            // 两种模式均实际落盘；不同标记值确保不是无修改的空 commit。
            assertTrue("List 临时偏好文件写入失败：$name", prefs.edit().putInt("test_flush", 1).commit())
            first.saveDisplayMode(HomeLibraryDisplayMode.Grid)
            assertEquals(HomeLibraryDisplayMode.Grid, HomePreferences(prefs).readDisplayMode())
            // 等待已提交的 apply 写入；不模拟进程被杀，重启验收另行执行。
            // 写入独立测试标记并检查真实 commit 结果，不能只断言内存中的值。
            assertTrue("临时偏好文件写入失败：$name", prefs.edit().putInt("test_flush", 2).commit())
        } finally { context.deleteSharedPreferences(name) }
    }
    @Test fun unknownOrWrongTypeFallsBackAndCanBeReplaced() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "test_home_" + UUID.randomUUID()
        try {
            val prefs = context.getSharedPreferences(name, Context.MODE_PRIVATE)
            val store = HomePreferences(prefs)
            assertTrue(prefs.edit().putString(HomePreferences.DISPLAY_MODE_KEY, "future_mode").commit())
            assertEquals(HomeLibraryDisplayMode.Grid, store.readDisplayMode())
            assertTrue(prefs.edit().putInt(HomePreferences.DISPLAY_MODE_KEY, 42).commit())
            assertEquals(HomeLibraryDisplayMode.Grid, store.readDisplayMode())
            store.saveDisplayMode(HomeLibraryDisplayMode.List)
            assertEquals(HomeLibraryDisplayMode.List, store.readDisplayMode())
            // 写入独立测试标记并检查真实 commit 结果，不能只断言内存中的值。
            assertTrue("临时偏好文件写入失败：$name", prefs.edit().putBoolean("test_flush", true).commit())
        } finally { context.deleteSharedPreferences(name) }
    }
    @Test fun sortFilterAndFoldedPersistWithoutChangingDisplayMode() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "otaku_sort_filter_test_" + java.util.UUID.randomUUID()
        val prefs = context.getSharedPreferences(name, android.content.Context.MODE_PRIVATE)
        try {
            val wrapper = HomePreferences(prefs)
            val settings = com.example.otakumaster.ui.screens.home.model.HomeSortFilterSettings(
                com.example.otakumaster.ui.screens.home.model.HomeLibrarySort.TraceOldest,
                com.example.otakumaster.ui.screens.home.model.HomeTagFilter.of(listOf("A, B", "校园"),
                    com.example.otakumaster.ui.screens.home.model.HomeTagMatchMode.Any))
            wrapper.saveDisplayMode(HomeLibraryDisplayMode.List)
            wrapper.saveFolded(true)
            wrapper.saveSortFilter(settings)
            assertTrue(prefs.edit().putInt("test_flush", 1).commit())
            val restored = HomePreferences(context.getSharedPreferences(name, android.content.Context.MODE_PRIVATE))
            assertEquals(settings, restored.readSortFilter())
            assertTrue(restored.readFolded())
            assertEquals(HomeLibraryDisplayMode.List, restored.readDisplayMode())
            assertTrue(prefs.edit().putInt(HomePreferences.SORT_KEY, 7).putBoolean(HomePreferences.TAGS_KEY, true)
                .putInt(HomePreferences.FOLD_KEY, 1).putString(HomePreferences.MATCH_KEY, "invalid").commit())
            assertEquals(com.example.otakumaster.ui.screens.home.model.HomeSortFilterSettings(), restored.readSortFilter())
            assertFalse(restored.readFolded())
        } finally { context.deleteSharedPreferences(name) }
    }
}
