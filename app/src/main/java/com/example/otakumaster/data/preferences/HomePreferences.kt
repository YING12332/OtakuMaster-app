package com.example.otakumaster.data.preferences

import android.content.Context
import android.content.SharedPreferences
import com.example.otakumaster.ui.screens.home.model.HomeLibraryDisplayMode

/** OTK-10：仅存展示偏好，不持有 Activity，不保存查询、排序、聚合或业务数据。 */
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

    companion object {
        internal const val FILE_NAME = "otaku_home_preferences"
        internal const val DISPLAY_MODE_KEY = "library_display_mode"
    }
}
