package com.example.otakumaster.data.repository

import com.example.otakumaster.core.GlassQuality
import com.example.otakumaster.core.ThemeMode
import com.example.otakumaster.data.db.dao.PersonalizationSettingDao
import com.example.otakumaster.data.db.entities.PersonalizationSettingEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class PersonalizationRepository(private val dao: PersonalizationSettingDao) {
    // 旧存档缺少设置项或遇到未知值时仅在读取时回退，保留原始数据。
    val themeMode: Flow<ThemeMode> = dao.observe(THEME_MODE)
        .map { raw -> ThemeMode.entries.firstOrNull { it.storedValue == raw } ?: ThemeMode.System }
        .distinctUntilChanged()

    val glassQuality: Flow<GlassQuality> = dao.observe(GLASS_QUALITY)
        .map { raw -> GlassQuality.entries.firstOrNull { it.storedValue == raw } ?: GlassQuality.Standard }
        .distinctUntilChanged()

    suspend fun setThemeMode(mode: ThemeMode) {
        dao.upsert(PersonalizationSettingEntity(THEME_MODE, mode.storedValue))
    }

    suspend fun setGlassQuality(quality: GlassQuality) {
        dao.upsert(PersonalizationSettingEntity(GLASS_QUALITY, quality.storedValue))
    }

    private companion object {
        const val THEME_MODE = "theme_mode"
        const val GLASS_QUALITY = "glass_quality"
    }
}
