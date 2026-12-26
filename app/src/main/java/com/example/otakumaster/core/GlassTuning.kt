package com.example.otakumaster.core

/** 100 表示相应材质在完整档的值。存档键独立于枚举名称和排列顺序。 */
enum class GlassParameter(val key: String) {
    Refraction("glass.refraction"),
    Dispersion("glass.dispersion"),
    Depth("glass.depth"),
    LensHeight("glass.lens_height"),
    Blur("glass.blur"),
    Saturation("glass.saturation"),
    Transparency("glass.transparency"),
    Highlight("glass.highlight"),
    EdgeWidth("glass.edge_width"),
    EdgeSoftness("glass.edge_softness"),
    Reflection("glass.reflection"),
    Shadow("glass.shadow"),
    ShadowRadius("glass.shadow_radius"),
    ShadowOffset("glass.shadow_offset"),
    InnerShadow("glass.inner_shadow"),
    InnerRadius("glass.inner_radius"),
    InnerOffset("glass.inner_offset")
}

data class GlassTuning private constructor(private val levels: Map<GlassParameter, Int>) {
    operator fun get(parameter: GlassParameter): Int = levels.getValue(parameter)
    fun factor(parameter: GlassParameter): Float = get(parameter) / 100f
    fun withLevel(parameter: GlassParameter, level: Int) =
        GlassTuning(levels + (parameter to level.coerceIn(0, MAX)))
    val quality: GlassQuality
        get() = if (levels.values.all { it == 0 }) GlassQuality.Off else GlassQuality.Custom

    companion object {
        const val MAX = 200
        fun from(read: (GlassParameter) -> Int?) =
            GlassTuning(GlassParameter.entries.associateWith { (read(it) ?: 100).coerceIn(0, MAX) })
        val Full = from { 100 }
        val Zero = from { 0 }
    }
}

data class GlassProfile(val quality: GlassQuality, val tuning: GlassTuning)

enum class GlassLocation(val key: String) {
    Navigation("navigation"),
    Header("home_header"),
    Controls("home_controls"),
    Cards("home_cards"),
    AnimeDetail("anime_detail"),
    SeriesDetail("series_detail"),
    Plan("plan"),
    Memories("memories"),
    Forms("forms"),
    Filters("filters"),
    Dialogs("dialogs"),
    Profile("profile")
}

/** 未设置质量即跟随全局。切换到其他档位时保留此位置上次调节的数值。 */
data class GlassSettings(
    val global: GlassProfile,
    val overrides: Map<GlassLocation, GlassQuality> = emptyMap(),
    val adjustments: Map<GlassLocation, GlassTuning> = emptyMap()
) {
    fun tuning(location: GlassLocation?) = adjustments[location] ?: global.tuning

    fun resolve(location: GlassLocation?): GlassProfile {
        val quality = overrides[location] ?: return global
        val tuning = tuning(location)
        return GlassProfile(if (quality == GlassQuality.Custom) tuning.quality else quality, tuning)
    }
}
