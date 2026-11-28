package com.example.otakumaster.ui.components.cover

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * OtakuMaster 封面样式专项单元测试。
 *
 * 测试范围：
 *
 * 1. Unicode 首字符提取；
 * 2. 前导字符处理；
 * 3. 空白及异常输入；
 * 4. 稳定配色计算；
 * 5. UUID 与标题修改；
 * 6. 深浅色配色；
 * 7. 封面比例；
 * 8. 前景与背景对比度。
 *
 * 不依赖数据库或 Android Activity。
 *
 * 这里只验证纯计算行为，
 * 实际 Compose 布局仍需 Preview 及真机检查。
 */
class OtakuCoverStyleTest {

    // ---------- 首字符提取 ----------

    @Test
    fun chineseTitle() {
        assertEquals(
            "葬",
            extractOtakuCoverInitial("葬送的芙莉莲")
        )
    }

    @Test
    fun japaneseTitle() {
        assertEquals(
            "け",
            extractOtakuCoverInitial("けいおん！")
        )
    }

    @Test
    fun uppercaseEnglishTitle() {
        assertEquals(
            "C",
            extractOtakuCoverInitial("CLANNAD")
        )
    }

    @Test
    fun lowercaseEnglishTitle() {
        assertEquals(
            "C",
            extractOtakuCoverInitial("clannad")
        )
    }

    @Test
    fun mixedLanguageTitle() {
        assertEquals(
            "R",
            extractOtakuCoverInitial(
                "Re:ゼロから始める異世界生活"
            )
        )
    }

    @Test
    fun titleStartsWithDigit() {
        assertEquals(
            "8",
            extractOtakuCoverInitial(
                "86－不存在的战区－"
            )
        )
    }

    @Test
    fun leadingWhitespace() {
        assertEquals(
            "F",
            extractOtakuCoverInitial("   Fate/Zero")
        )
    }

    @Test
    fun leadingChineseBrackets() {
        assertEquals(
            "我",
            extractOtakuCoverInitial("【我推的孩子】")
        )
    }

    @Test
    fun leadingBookTitleMarks() {
        assertEquals(
            "你",
            extractOtakuCoverInitial("《你的名字。》")
        )
    }

    @Test
    fun leadingDecorativeSymbols() {
        assertEquals(
            "夏",
            extractOtakuCoverInitial("★★★ 夏目友人帐")
        )
    }

    @Test
    fun fullWidthEnglishCharacters() {
        assertEquals(
            "A",
            extractOtakuCoverInitial("ＡＮＩＭＥ")
        )
    }

    @Test
    fun fullWidthDigit() {
        assertEquals(
            "8",
            extractOtakuCoverInitial("８６")
        )
    }

    @Test
    fun supplementaryUnicodeCharacter() {
        assertEquals(
            "𠮷",
            extractOtakuCoverInitial("𠮷野家")
        )
    }

    @Test
    fun supplementaryCharacterIsNotSplit() {
        val initial = extractOtakuCoverInitial("𠮷野家")

        assertEquals(
            1,
            initial.codePointCount(0, initial.length)
        )

        assertEquals(
            2,
            initial.length
        )
    }

    @Test
    fun emptyTitleUsesFallback() {
        assertEquals(
            "?",
            extractOtakuCoverInitial("")
        )
    }

    @Test
    fun blankTitleUsesFallback() {
        assertEquals(
            "?",
            extractOtakuCoverInitial("   \n\t")
        )
    }

    @Test
    fun symbolsOnlyUsesFallback() {
        assertEquals(
            "?",
            extractOtakuCoverInitial("★★★")
        )
    }

    @Test
    fun emojiOnlyUsesFallback() {
        assertEquals(
            "?",
            extractOtakuCoverInitial("🎀🌸")
        )
    }

    @Test
    fun emojiBeforeTitleIsSkipped() {
        assertEquals(
            "葬",
            extractOtakuCoverInitial("🌸 葬送的芙莉莲")
        )
    }

    @Test
    fun veryLongTitleStillUsesFirstCharacter() {
        val title = "异" + "世界冒险故事".repeat(300)

        assertEquals(
            "异",
            extractOtakuCoverInitial(title)
        )
    }

    @Test
    fun titleIsNotModified() {
        val title = "【clannad】"

        extractOtakuCoverInitial(title)

        assertEquals(
            "【clannad】",
            title
        )
    }

    // ---------- 配色数量及稳定性 ----------

    @Test
    fun paletteCollectionContainsTwelveColors() {
        assertEquals(
            12,
            OtakuCoverPalettes.all.size
        )
    }

    @Test
    fun paletteNamesAreUnique() {
        val names = OtakuCoverPalettes.all.map {
            it.name
        }

        assertEquals(
            names.size,
            names.distinct().size
        )
    }

    @Test
    fun sameKeyProducesSamePaletteIndex() {
        val key = "anime-stable-uuid"

        assertEquals(
            calculateOtakuCoverPaletteIndex(key),
            calculateOtakuCoverPaletteIndex(key)
        )
    }

    @Test
    fun paletteIndexAlwaysWithinRange() {
        repeat(1000) { index ->

            val paletteIndex =
                calculateOtakuCoverPaletteIndex(
                    stableKey = "anime-$index"
                )

            assertTrue(
                paletteIndex in OtakuCoverPalettes.all.indices
            )
        }
    }

    @Test
    fun emptyKeyStillProducesValidIndex() {
        val index =
            calculateOtakuCoverPaletteIndex("")

        assertTrue(
            index in OtakuCoverPalettes.all.indices
        )
    }

    @Test
    fun customPaletteCountIsSupported() {
        repeat(100) { index ->

            val result =
                calculateOtakuCoverPaletteIndex(
                    stableKey = "test-$index",
                    paletteCount = 3
                )

            assertTrue(
                result in 0..2
            )
        }
    }

    @Test
    fun singlePaletteAlwaysReturnsZero() {
        assertEquals(
            0,
            calculateOtakuCoverPaletteIndex(
                stableKey = "test",
                paletteCount = 1
            )
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun zeroPaletteCountIsRejected() {
        calculateOtakuCoverPaletteIndex(
            stableKey = "test",
            paletteCount = 0
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun negativePaletteCountIsRejected() {
        calculateOtakuCoverPaletteIndex(
            stableKey = "test",
            paletteCount = -1
        )
    }

    @Test
    fun keyNormalizationHandlesWhitespace() {
        assertEquals(
            calculateOtakuCoverPaletteIndex("anime-id"),
            calculateOtakuCoverPaletteIndex(" anime-id ")
        )
    }

    @Test
    fun keyNormalizationHandlesEnglishCase() {
        assertEquals(
            calculateOtakuCoverPaletteIndex("anime-id"),
            calculateOtakuCoverPaletteIndex("ANIME-ID")
        )
    }

    @Test
    fun keyNormalizationHandlesFullWidthCharacters() {
        assertEquals(
            calculateOtakuCoverPaletteIndex("ABC"),
            calculateOtakuCoverPaletteIndex("ＡＢＣ")
        )
    }

    // ---------- UUID 优先配色 ----------

    @Test
    fun renameDoesNotChangePaletteWhenIdExists() {

        val original = resolveOtakuCoverPalette(
            title = "Re:Zero",
            stableKey = "same-anime-uuid"
        )

        val renamed = resolveOtakuCoverPalette(
            title = "从零开始的异世界生活",
            stableKey = "same-anime-uuid"
        )

        assertEquals(
            original,
            renamed
        )
    }

    @Test
    fun renameUpdatesInitial() {

        assertEquals(
            "R",
            extractOtakuCoverInitial("Re:Zero")
        )

        assertEquals(
            "从",
            extractOtakuCoverInitial("从零开始的异世界生活")
        )
    }

    @Test
    fun nullStableKeyFallsBackToTitle() {

        val automatic = resolveOtakuCoverPalette(
            title = "CLANNAD"
        )

        val explicit = resolveOtakuCoverPalette(
            title = "CLANNAD",
            stableKey = "CLANNAD"
        )

        assertEquals(
            explicit,
            automatic
        )
    }

    @Test
    fun blankStableKeyFallsBackToTitle() {

        val automatic = resolveOtakuCoverPalette(
            title = "CLANNAD",
            stableKey = "  "
        )

        val explicit = resolveOtakuCoverPalette(
            title = "CLANNAD",
            stableKey = "CLANNAD"
        )

        assertEquals(
            explicit,
            automatic
        )
    }

    @Test
    fun animePaletteUsesAnimeNamespace() {

        val expectedIndex =
            calculateOtakuCoverPaletteIndex(
                "Anime:shared-id"
            )

        val actual = resolveOtakuCoverPalette(
            title = "作品",
            stableKey = "shared-id",
            coverType = OtakuCoverType.Anime
        )

        assertEquals(
            OtakuCoverPalettes.all[expectedIndex],
            actual
        )
    }

    @Test
    fun seriesPaletteUsesSeriesNamespace() {

        val expectedIndex =
            calculateOtakuCoverPaletteIndex(
                "Series:shared-id"
            )

        val actual = resolveOtakuCoverPalette(
            title = "系列",
            stableKey = "shared-id",
            coverType = OtakuCoverType.Series
        )

        assertEquals(
            OtakuCoverPalettes.all[expectedIndex],
            actual
        )
    }

    @Test
    fun titleFallbackIsDeterministic() {

        val first = resolveOtakuCoverPalette(
            title = "葬送的芙莉莲"
        )

        val second = resolveOtakuCoverPalette(
            title = "葬送的芙莉莲"
        )

        assertEquals(
            first,
            second
        )
    }

    // ---------- 深浅色 ----------

    @Test
    fun lightThemeResolvesLightColors() {

        OtakuCoverPalettes.all.forEach { palette ->

            val colors = resolveOtakuCoverColors(
                palette = palette,
                darkTheme = false
            )

            assertEquals(
                palette.lightStart,
                colors.start
            )

            assertEquals(
                palette.lightEnd,
                colors.end
            )

            assertEquals(
                palette.lightForeground,
                colors.foreground
            )
        }
    }

    @Test
    fun darkThemeResolvesDarkColors() {

        OtakuCoverPalettes.all.forEach { palette ->

            val colors = resolveOtakuCoverColors(
                palette = palette,
                darkTheme = true
            )

            assertEquals(
                palette.darkStart,
                colors.start
            )

            assertEquals(
                palette.darkEnd,
                colors.end
            )

            assertEquals(
                palette.darkForeground,
                colors.foreground
            )
        }
    }

    @Test
    fun lightPalettesAreOpaque() {

        OtakuCoverPalettes.all.forEach { palette ->

            assertEquals(
                1f,
                palette.lightStart.alpha,
                0.001f
            )

            assertEquals(
                1f,
                palette.lightEnd.alpha,
                0.001f
            )

            assertEquals(
                1f,
                palette.lightForeground.alpha,
                0.001f
            )
        }
    }

    @Test
    fun darkPalettesAreOpaque() {

        OtakuCoverPalettes.all.forEach { palette ->

            assertEquals(
                1f,
                palette.darkStart.alpha,
                0.001f
            )

            assertEquals(
                1f,
                palette.darkEnd.alpha,
                0.001f
            )

            assertEquals(
                1f,
                palette.darkForeground.alpha,
                0.001f
            )
        }
    }

    // ---------- 封面比例 ----------

    @Test
    fun landscapeRatioIsSixteenByNine() {
        assertEquals(
            16f / 9f,
            OtakuCoverFormat.Landscape.aspectRatio,
            0.0001f
        )
    }

    @Test
    fun portraitRatioIsThreeByFour() {
        assertEquals(
            3f / 4f,
            OtakuCoverFormat.Portrait.aspectRatio,
            0.0001f
        )
    }

    @Test
    fun squareRatioIsOne() {
        assertEquals(
            1f,
            OtakuCoverFormat.Square.aspectRatio,
            0.0001f
        )
    }

    @Test
    fun allFormatsHavePositiveRatio() {
        OtakuCoverFormat.entries.forEach { format ->

            assertTrue(
                format.aspectRatio > 0f
            )

            assertTrue(
                format.aspectRatio.isFinite()
            )
        }
    }

    // ---------- 对比度基础检查 ----------

    /**
     * 计算两种不透明颜色的相对亮度对比度。
     */
    private fun contrastRatio(
        first: Color,
        second: Color
    ): Float {

        val firstLuminance = first.luminance()

        val secondLuminance = second.luminance()

        return (
                maxOf(firstLuminance, secondLuminance) + 0.05f
                ) / (
                minOf(firstLuminance, secondLuminance) + 0.05f
                )
    }

    /**
     * 检查浅色渐变两端与首字符的对比度。
     *
     * 3:1 作为当前装饰性封面字符的基础设计目标，
     * 并不代表整个应用满足完整无障碍验收。
     */
    @Test
    fun lightCoverEndpointContrast() {

        OtakuCoverPalettes.all.forEach { palette ->

            val startContrast = contrastRatio(
                palette.lightStart,
                palette.lightForeground
            )

            val endContrast = contrastRatio(
                palette.lightEnd,
                palette.lightForeground
            )

            assertTrue(
                "${palette.name} light start contrast: $startContrast",
                startContrast >= 3f
            )

            assertTrue(
                "${palette.name} light end contrast: $endContrast",
                endContrast >= 3f
            )
        }
    }

    /**
     * 检查深色渐变两端与首字符的对比度。
     */
    @Test
    fun darkCoverEndpointContrast() {

        OtakuCoverPalettes.all.forEach { palette ->

            val startContrast = contrastRatio(
                palette.darkStart,
                palette.darkForeground
            )

            val endContrast = contrastRatio(
                palette.darkEnd,
                palette.darkForeground
            )

            assertTrue(
                "${palette.name} dark start contrast: $startContrast",
                startContrast >= 3f
            )

            assertTrue(
                "${palette.name} dark end contrast: $endContrast",
                endContrast >= 3f
            )
        }
    }
}