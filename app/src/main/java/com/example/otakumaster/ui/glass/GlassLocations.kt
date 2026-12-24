package com.example.otakumaster.ui.glass

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import com.example.otakumaster.core.GlassLocation
import com.example.otakumaster.core.GlassProfile
import com.example.otakumaster.core.GlassSettings

internal val LocalGlassSettings = compositionLocalOf<GlassSettings?> { null }

@Composable
internal fun glassAt(location: GlassLocation?): GlassProfile =
    LocalGlassSettings.current?.resolve(location)
        ?: GlassProfile(LocalGlassQuality.current, LocalGlassTuning.current)

@Composable
internal fun GlassScope(location: GlassLocation?, content: @Composable () -> Unit) {
    val profile = glassAt(location)
    CompositionLocalProvider(
        LocalGlassQuality provides profile.quality,
        LocalGlassTuning provides profile.tuning,
        content = content
    )
}
