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
