package com.example.otakumaster.data.repository

import com.example.otakumaster.core.GlassQuality
import com.example.otakumaster.core.GlassParameter
import com.example.otakumaster.core.GlassTuning
import com.example.otakumaster.core.GlassProfile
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

    val glassProfile: Flow<GlassProfile> = dao.observeSettings(
        listOf(GLASS_QUALITY) + GlassParameter.entries.map { it.key }
    ).map { rows ->
        val values = rows.associate { it.key to it.value }
        val quality = GlassQuality.entries.firstOrNull { it.storedValue == values[GLASS_QUALITY] }
            ?: GlassQuality.Standard
        val tuning = GlassTuning.from { values[it.key]?.toIntOrNull() }
        GlassProfile(if (quality == GlassQuality.Custom) tuning.quality else quality, tuning)
    }.distinctUntilChanged()

    val glassQuality: Flow<GlassQuality> = glassProfile.map { it.quality }.distinctUntilChanged()

    // Room 将列表写入同一个事务，拖动时不写库，应用时一次提交整个配置。
    suspend fun saveCustomGlass(tuning: GlassTuning) {
        dao.upsertAll(GlassParameter.entries.map {
            PersonalizationSettingEntity(it.key, tuning[it].toString())
        } + PersonalizationSettingEntity(GLASS_QUALITY, tuning.quality.storedValue))
    }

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
