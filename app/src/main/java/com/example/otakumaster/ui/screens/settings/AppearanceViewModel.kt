package com.example.otakumaster.ui.screens.settings

import android.app.Application
import android.util.Log
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.otakumaster.OtakuMasterApp
import com.example.otakumaster.core.GlassQuality
import com.example.otakumaster.core.GlassTuning
import com.example.otakumaster.core.ThemeMode
import com.example.otakumaster.data.repository.PersonalizationRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

data class Appearance(val mode: ThemeMode, val quality: GlassQuality, val tuning: GlassTuning = GlassTuning.Full)

/** 使用 Activity 的生命周期，返回上一页或旋转时不会取消正在保存的选择。 */
class AppearanceViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as OtakuMasterApp
    private val repository = app.personalizationRepository
    private val writes = Mutex()

    val appearance = combine(repository.themeMode, repository.glassProfile) { mode, glass ->
        Appearance(mode, glass.quality, glass.tuning)
    }
        .distinctUntilChanged()
        .catch { error ->
            Log.e("Appearance", "读取外观设置失败", error)
            emit(Appearance(ThemeMode.System, GlassQuality.Standard))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setMode(mode: ThemeMode) = save { setThemeMode(mode) }
    fun setQuality(quality: GlassQuality) = save { setGlassQuality(quality) }
    fun applyCustom(tuning: GlassTuning) = save { saveCustomGlass(tuning) }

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
