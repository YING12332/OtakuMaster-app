package com.example.otakumaster.ui.screens.settings

import com.example.otakumaster.data.repository.PagePreferences
import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.otakumaster.OtakuMasterApp
import com.example.otakumaster.core.GlassQuality
import com.example.otakumaster.core.GlassLocation
import com.example.otakumaster.core.GlassProfile
import com.example.otakumaster.core.GlassSettings
import com.example.otakumaster.data.repository.HomeWallpaperStore
import com.example.otakumaster.ui.screens.home.layout.WallpaperBlurCache
import com.example.otakumaster.core.GlassTuning
import com.example.otakumaster.core.ThemeMode
import com.example.otakumaster.data.repository.PersonalizationRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.first
import com.example.otakumaster.data.repository.WallpaperEntry
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class Appearance(val mode: ThemeMode, val glass: GlassSettings,
    val animations: Boolean = true, val haptics: Boolean = true, val pages: PagePreferences = PagePreferences())
internal data class WallpaperState(
    val bitmap: Bitmap? = null,
    val current: WallpaperEntry? = null,
    val recent: List<WallpaperEntry> = emptyList(),
    val blurCache: WallpaperBlurCache? = null
) {
    val missing get() = current != null && bitmap == null
    val scrim get() = current?.scrim ?: 36
    val blur get() = current?.blur ?: 0
}

/** 使用 Activity 的生命周期，返回上一页或旋转时不会取消正在保存的选择。 */
class AppearanceViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as OtakuMasterApp
    private val repository = app.personalizationRepository
    private val writes = Mutex()

    val appearance = combine(repository.themeMode, repository.glassSettings,
        repository.animations, repository.haptics, repository.pages) { mode, glass, animations, haptics, pages ->
        Appearance(mode, glass, animations, haptics, pages)
    }
        .distinctUntilChanged()
        .catch { error ->
            Log.e("Appearance", "读取外观设置失败", error)
            emit(Appearance(ThemeMode.System, GlassSettings(GlassProfile(GlassQuality.Standard, GlassTuning.Full))))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun changePages(value: PagePreferences) = save { setPages(value) }
    fun setMode(mode: ThemeMode) = save { setThemeMode(mode) }
    fun changeAnimations(enabled: Boolean) = save { setAnimations(enabled) }
    fun changeHaptics(enabled: Boolean) = save { setHaptics(enabled) }
    fun setQuality(quality: GlassQuality, location: GlassLocation?) = save { setGlassQuality(quality, location) }
    fun inherit(location: GlassLocation) = save { followGlobal(location) }
    fun applyCustom(tuning: GlassTuning, location: GlassLocation?) = save { saveCustomGlass(tuning, location) }

    private val images = HomeWallpaperStore(app)
    private val importing = MutableStateFlow(false)
    val wallpaperBusy = importing.asStateFlow()
    internal val wallpaper = flow {
        var state = WallpaperState()
        repository.wallpapers.collect { library ->
            // 调整遮罩与模糊度只更新绘制参数，不重复解码大图。
            val bitmap = if (library.activeName == state.current?.name && !state.missing)
                state.bitmap else images.read(library.activeName)
            val blur = library.current?.blur ?: 0
            val cache = when {
                bitmap == null || blur == 0 -> null
                bitmap === state.bitmap && blur == state.blur -> state.blurCache
                else -> WallpaperBlurCache(bitmap, blur)
            }
            state = WallpaperState(bitmap, library.current, library.recent, cache)
            emit(state)
        }
    }.catch { error ->
        Log.e("Appearance", "读取背景设置失败", error)
        emit(WallpaperState())
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000, 0), WallpaperState())

    fun saveWallpaperLevels(name: String, scrim: Int, blur: Int) =
        save { setWallpaperLevels(name, scrim, blur) }

    internal suspend fun thumbnail(name: String) = images.read(name, thumbnail = true)

    fun changeWallpaper(uri: Uri?) = updateWallpaper {
        uri?.let { images.importImage(it, repository.wallpapers.first().recent.map { entry -> entry.name }) }
    }

    internal fun restoreWallpaper(name: String) = updateWallpaper {
        check(repository.wallpapers.first().recent.any { it.name == name })
        check(images.read(name, thumbnail = true) != null)
        name
    }

    private fun updateWallpaper(resolve: suspend () -> String?) {
        if (!importing.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                val name = resolve()
                val retained = writes.withLock { repository.selectWallpaper(name) }
                images.pruneExcept(retained)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e("Appearance", "更新背景失败", error)
                Toast.makeText(app, "背景未更新，请检查图片或可用空间", Toast.LENGTH_SHORT).show()
            } finally {
                importing.value = false
            }
        }
    }

    private fun save(change: suspend PersonalizationRepository.() -> Unit) {
        viewModelScope.launch {
            try {
                writes.withLock { app.personalizationRepository.change() }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                Log.e("Appearance", "保存外观设置失败", error)
                Toast.makeText(app, "设置未保存，请重试", Toast.LENGTH_SHORT).show()
            }
        }
    }
}
