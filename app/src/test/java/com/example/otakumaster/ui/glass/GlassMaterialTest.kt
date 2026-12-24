package com.example.otakumaster.ui.glass

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import org.junit.Assert.*
import org.junit.Test

class GlassMaterialTest {
    @Test fun offIsOpaqueAndHasNoEffects() {
        for (style in GlassStyle.entries) {
            val material = resolveGlassMaterial(style, GlassQuality.Off, false, Color.White)
            assertEquals(Color.White, material.tint)
            assertEquals(0.dp, material.blur)
            assertEquals(0.dp, material.lensHeight)
            assertEquals(0.dp, material.refraction)
            assertFalse(material.innerShadow)
        }
    }

    @Test fun materialOrderAndThemeTintAreConsistent() {
        for (quality in listOf(GlassQuality.Standard, GlassQuality.Full)) {
            val light = GlassStyle.entries.map { resolveGlassMaterial(it, quality, false, Color.White) }
            val dark = GlassStyle.entries.map { resolveGlassMaterial(it, quality, true, Color.Black) }
            for (materials in listOf(light, dark)) {
                materials.zipWithNext().forEach { (a, b) ->
                    assertTrue(a.blur < b.blur)
                    assertTrue(a.tint.alpha < b.tint.alpha)
                    assertTrue(a.refraction > b.refraction)
                }
            }
            light.zip(dark).forEach { (a, b) ->
                assertTrue(b.tint.alpha > a.tint.alpha)
                assertTrue(b.highlightAlpha < a.highlightAlpha)
            }
        }
    }

    @Test fun fullAddsInnerShadowAndStrongerRefraction() {
        for (style in GlassStyle.entries) {
            val standard = resolveGlassMaterial(style, GlassQuality.Standard, false, Color.White)
            val full = resolveGlassMaterial(style, GlassQuality.Full, false, Color.White)
            assertTrue(full.innerShadow)
            assertFalse(standard.innerShadow)
            assertTrue(full.refraction > standard.refraction)
            assertEquals(style == GlassStyle.Frosted, standard.lensHeight == 0.dp)
        }
    }
}
