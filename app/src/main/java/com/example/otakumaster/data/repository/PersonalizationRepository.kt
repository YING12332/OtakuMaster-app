package com.example.otakumaster.data.repository

import com.example.otakumaster.core.GlassQuality
import com.example.otakumaster.core.GlassParameter
import com.example.otakumaster.core.GlassTuning
import com.example.otakumaster.core.GlassProfile
import com.example.otakumaster.core.GlassLocation
import com.example.otakumaster.core.GlassSettings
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

    private fun key(location: GlassLocation?, name: String) =
        if (location == null) name else "location.${location.key}.$name"

    val glassSettings: Flow<GlassSettings> = dao.observeSettings(buildList {
        for (location in listOf(null) + GlassLocation.entries) {
            add(key(location, GLASS_QUALITY))
            GlassParameter.entries.forEach { add(key(location, it.key)) }
        }
    }).map { rows ->
        val values = rows.associate { it.key to it.value }
        fun selected(location: GlassLocation?) = GlassQuality.entries.firstOrNull {
            it.storedValue == values[key(location, GLASS_QUALITY)]
        }
        val quality = selected(null) ?: GlassQuality.Standard
        val tuning = GlassTuning.from { values[it.key]?.toIntOrNull() }
        val global = GlassProfile(if (quality == GlassQuality.Custom) tuning.quality else quality, tuning)
        val overrides = mutableMapOf<GlassLocation, GlassQuality>()
        val adjustments = mutableMapOf<GlassLocation, GlassTuning>()
        for (location in GlassLocation.entries) {
            selected(location)?.let { overrides[location] = it }
            if (GlassParameter.entries.any { key(location, it.key) in values }) {
                adjustments[location] = GlassTuning.from { values[key(location, it.key)]?.toIntOrNull() }
            }
        }
        GlassSettings(global, overrides, adjustments)
    }.distinctUntilChanged()

    val glassProfile: Flow<GlassProfile> = glassSettings.map { it.global }.distinctUntilChanged()

    val glassQuality: Flow<GlassQuality> = glassProfile.map { it.quality }.distinctUntilChanged()

    // Room 将列表写入同一个事务，拖动时不写库，应用时一次提交整个配置。
    suspend fun saveCustomGlass(tuning: GlassTuning, location: GlassLocation? = null) {
        dao.upsertAll(GlassParameter.entries.map {
            PersonalizationSettingEntity(key(location, it.key), tuning[it].toString())
        } + PersonalizationSettingEntity(key(location, GLASS_QUALITY), tuning.quality.storedValue))
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dao.upsert(PersonalizationSettingEntity(THEME_MODE, mode.storedValue))
    }

    suspend fun setGlassQuality(quality: GlassQuality, location: GlassLocation? = null) {
        dao.upsert(PersonalizationSettingEntity(key(location, GLASS_QUALITY), quality.storedValue))
    }

    suspend fun followGlobal(location: GlassLocation) = dao.remove(key(location, GLASS_QUALITY))

    val wallpaperName = dao.observe(WALLPAPER).distinctUntilChanged()
    val scrimPercent = dao.observe(SCRIM).map { it?.toIntOrNull()?.coerceIn(0, 100) ?: 36 }
        .distinctUntilChanged()

    suspend fun setWallpaper(name: String?) {
        if (name == null) dao.remove(WALLPAPER)
        else dao.upsert(PersonalizationSettingEntity(WALLPAPER, name))
    }

    suspend fun setScrim(percent: Int) {
        dao.upsert(PersonalizationSettingEntity(SCRIM, percent.coerceIn(0, 100).toString()))
    }

    private companion object {
        const val THEME_MODE = "theme_mode"
        const val GLASS_QUALITY = "glass_quality"
        const val WALLPAPER = "home.wallpaper.file"
        const val SCRIM = "home.wallpaper.scrim"
    }
}
