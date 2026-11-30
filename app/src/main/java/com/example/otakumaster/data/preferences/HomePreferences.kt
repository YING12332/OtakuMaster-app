package com.example.otakumaster.data.preferences

import android.content.Context
import android.content.SharedPreferences
import com.example.otakumaster.ui.screens.home.model.HomeLibraryDisplayMode
import com.example.otakumaster.ui.screens.home.model.HomeLibrarySort
import com.example.otakumaster.ui.screens.home.model.HomeSortFilterSettings
import com.example.otakumaster.ui.screens.home.model.HomeTagFilter

/** OTK-10：仅存展示偏好，不持有 Activity，不保存查询、排序、聚合或业务数据。 */
// OTK-12：扩展为排序、聚合、标签偏好；仍不持有业务数据及搜索词。
class HomePreferences internal constructor(private val preferences: SharedPreferences) {
    constructor(context: Context) : this(context.applicationContext.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE))

    fun readDisplayMode(): HomeLibraryDisplayMode {
        // 旧值、未知值及非字符串值均安全回退，避免影响首页启动。
        val name = preferences.all[DISPLAY_MODE_KEY] as? String
        return HomeLibraryDisplayMode.entries.firstOrNull { it.name == name } ?: HomeLibraryDisplayMode.Grid
    }

    fun saveDisplayMode(mode: HomeLibraryDisplayMode) {
        if (preferences.all[DISPLAY_MODE_KEY] == mode.name) return
        preferences.edit().putString(DISPLAY_MODE_KEY, mode.name).apply()
    }

    fun readFolded(): Boolean = preferences.all[FOLD_KEY] as? Boolean ?: false
    fun saveFolded(folded: Boolean) {
        preferences.edit().putBoolean(FOLD_KEY, folded).apply()
    }

    fun readSortFilter(): HomeSortFilterSettings {
        val values = preferences.all
        val sort = HomeLibrarySort.entries.firstOrNull { it.name == values[SORT_KEY] } ?: HomeLibrarySort.Recent
        return HomeSortFilterSettings(sort, HomeTagFilter.restore(values[TAGS_KEY] as? Set<*>, values[MATCH_KEY]))
    }
    fun saveSortFilter(settings: HomeSortFilterSettings) {
        // 一次 Editor 提交，排序与筛选不会分两次生效。
        preferences.edit().putString(SORT_KEY, settings.sort.name)
            .putStringSet(TAGS_KEY, settings.filter.tags.toSet())
            .putString(MATCH_KEY, settings.filter.mode.name).apply()
    }

    companion object {
        internal const val SORT_KEY = "library_sort"
        internal const val TAGS_KEY = "library_filter_tags"
        internal const val MATCH_KEY = "library_tag_match"
        internal const val FOLD_KEY = "library_folded"
        internal const val FILE_NAME = "otaku_home_preferences"
        internal const val DISPLAY_MODE_KEY = "library_display_mode"
    }
}
