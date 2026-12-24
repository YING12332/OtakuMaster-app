package com.example.otakumaster.ui.screens.settings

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
import com.example.otakumaster.core.GlassTuning
import com.example.otakumaster.core.ThemeMode
import com.example.otakumaster.data.repository.PersonalizationRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class Appearance(val mode: ThemeMode, val glass: GlassSettings)
data class WallpaperState(val bitmap: Bitmap? = null, val missing: Boolean = false, val scrim: Int = 36)

/** 使用 Activity 的生命周期，返回上一页或旋转时不会取消正在保存的选择。 */
class AppearanceViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as OtakuMasterApp
    private val repository = app.personalizationRepository
    private val writes = Mutex()

    val appearance = combine(repository.themeMode, repository.glassSettings) { mode, glass ->
        Appearance(mode, glass)
    }
        .distinctUntilChanged()
        .catch { error ->
            Log.e("Appearance", "读取外观设置失败", error)
            emit(Appearance(ThemeMode.System, GlassSettings(GlassProfile(GlassQuality.Standard, GlassTuning.Full))))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setMode(mode: ThemeMode) = save { setThemeMode(mode) }
    fun setQuality(quality: GlassQuality, location: GlassLocation?) = save { setGlassQuality(quality, location) }
    fun inherit(location: GlassLocation) = save { followGlobal(location) }
    fun applyCustom(tuning: GlassTuning, location: GlassLocation?) = save { saveCustomGlass(tuning, location) }

    private val images = HomeWallpaperStore(app)
    private val importing = MutableStateFlow(false)
    val wallpaperBusy = importing.asStateFlow()
    val wallpaper = repository.wallpaperName.map { name ->
        val image = images.read(name)
        WallpaperState(image, missing = name != null && image == null)
    }.combine(repository.scrimPercent) { image, percent -> image.copy(scrim = percent) }
        .catch { error ->
            Log.e("Appearance", "读取背景设置失败", error)
            emit(WallpaperState(missing = true))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000, 0), WallpaperState())

    fun saveScrim(percent: Int) = save { setScrim(percent) }

    fun changeWallpaper(uri: Uri?) {
        if (!importing.compareAndSet(false, true)) return
        viewModelScope.launch {
            try {
                val name = uri?.let { images.importImage(it) }
                writes.withLock { repository.setWallpaper(name) }
                images.pruneExcept(name)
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
