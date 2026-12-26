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
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject

internal data class WallpaperEntry(val name: String, val scrim: Int = 36, val blur: Int = 0)
internal data class WallpaperLibrary(val activeName: String?, val recent: List<WallpaperEntry>) {
    val current get() = recent.firstOrNull { it.name == activeName }
}

data class PagePreferences(val start: String = "home", val memories: Boolean = false)

class PersonalizationRepository(private val dao: PersonalizationSettingDao) {
    private val startKey = "navigation.start_page"
    private val planKey = "navigation.plan_default_view"
    val pages = dao.observeSettings(listOf(startKey, planKey)).map { rows ->
        val values = rows.associate { it.key to it.value }
        PagePreferences(values[startKey]?.takeIf { it in listOf("plan", "profile") } ?: "home",
            values[planKey] == "memories")
    }.distinctUntilChanged()

    suspend fun setPages(pages: PagePreferences) = dao.upsertAll(listOf(
        PersonalizationSettingEntity(startKey, pages.start),
        PersonalizationSettingEntity(planKey, if (pages.memories) "memories" else "plan")
    ))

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

    val animations = dao.observe(ANIMATIONS).map { it != "false" }.distinctUntilChanged()
    val haptics = dao.observe(HAPTICS).map { it != "false" }.distinctUntilChanged()
    suspend fun setAnimations(enabled: Boolean) =
        dao.upsert(PersonalizationSettingEntity(ANIMATIONS, enabled.toString()))
    suspend fun setHaptics(enabled: Boolean) =
        dao.upsert(PersonalizationSettingEntity(HAPTICS, enabled.toString()))

    suspend fun setThemeMode(mode: ThemeMode) {
        dao.upsert(PersonalizationSettingEntity(THEME_MODE, mode.storedValue))
    }

    suspend fun setGlassQuality(quality: GlassQuality, location: GlassLocation? = null) {
        dao.upsert(PersonalizationSettingEntity(key(location, GLASS_QUALITY), quality.storedValue))
    }

    suspend fun followGlobal(location: GlassLocation) = dao.remove(key(location, GLASS_QUALITY))

    // 同一次查询读取整组设置，升级前只有文件名和遮罩时，直接把当前图片作为第一条历史。
    internal val wallpapers = dao.observeSettings(listOf(WALLPAPER, SCRIM, BLUR, HISTORY)).map { rows ->
        val values = rows.associate { it.key to it.value }
        val active = values[WALLPAPER]?.takeIf { HomeWallpaperStore.validName.matches(it) }
        val entries = mutableListOf<WallpaperEntry>()
        if (active != null) entries += WallpaperEntry(active,
            values[SCRIM]?.toIntOrNull()?.coerceIn(0, 100) ?: 36,
            values[BLUR]?.toIntOrNull()?.coerceIn(0, 100) ?: 0)
        val history = runCatching { JSONArray(values[HISTORY] ?: "[]") }.getOrNull()
        if (history != null) for (i in 0 until history.length()) {
            if (entries.size >= HISTORY_SIZE) break
            val item = history.optJSONObject(i) ?: continue
            val name = item.optString("name")
            if (!HomeWallpaperStore.validName.matches(name) || entries.any { it.name == name }) continue
            entries += WallpaperEntry(name, item.optInt("scrim", 36).coerceIn(0, 100),
                item.optInt("blur", 0).coerceIn(0, 100))
        }
        WallpaperLibrary(active, entries)
    }.distinctUntilChanged()

    internal suspend fun selectWallpaper(name: String?): Set<String> {
        val previous = wallpapers.first()
        val recent = if (name == null) previous.recent else {
            require(HomeWallpaperStore.validName.matches(name))
            val entry = previous.recent.find { it.name == name } ?: WallpaperEntry(name)
            (listOf(entry) + previous.recent.filterNot { it.name == name }).take(HISTORY_SIZE)
        }
        saveLibrary(WallpaperLibrary(name, recent))
        return recent.mapTo(mutableSetOf()) { it.name }
    }

    internal suspend fun setWallpaperLevels(name: String, scrim: Int, blur: Int) {
        val library = wallpapers.first()
        if (library.activeName != name) return
        saveLibrary(library.copy(recent = library.recent.map {
            if (it.name == name) it.copy(scrim = scrim.coerceIn(0, 100), blur = blur.coerceIn(0, 100)) else it
        }))
    }

    private suspend fun saveLibrary(library: WallpaperLibrary) {
        val history = JSONArray()
        library.recent.forEach {
            history.put(JSONObject().put("name", it.name).put("scrim", it.scrim).put("blur", it.blur))
        }
        val settings = mutableListOf(PersonalizationSettingEntity(HISTORY, history.toString()))
        library.current?.let {
            settings += PersonalizationSettingEntity(WALLPAPER, it.name)
            settings += PersonalizationSettingEntity(SCRIM, it.scrim.toString())
            settings += PersonalizationSettingEntity(BLUR, it.blur.toString())
        }
        dao.saveWallpaper(settings, if (library.activeName == null) WALLPAPER else null)
    }

    private companion object {
        const val ANIMATIONS = "motion.enabled"
        const val HAPTICS = "haptics.enabled"
        const val THEME_MODE = "theme_mode"
        const val GLASS_QUALITY = "glass_quality"
        const val WALLPAPER = "home.wallpaper.file"
        const val HISTORY_SIZE = 5
        const val HISTORY = "home.wallpaper.history"
        const val BLUR = "home.wallpaper.blur"
        const val SCRIM = "home.wallpaper.scrim"
    }
}
