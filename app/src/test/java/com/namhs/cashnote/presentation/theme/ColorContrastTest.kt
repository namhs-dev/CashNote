package com.namhs.cashnote.presentation.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.namhs.cashnote.presentation.category.categoryColorPalette
import com.namhs.cashnote.presentation.component.categoryIconColor
import com.namhs.cashnote.presentation.component.categoryIconContainerColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 글자색이 그 위에 놓일 수 있는 모든 표면에서 WCAG AA 일반 글자 기준(4.5:1)을 넘는지 검사한다.
 *
 * 카테고리 아이콘과 예산 막대는 그래픽 기준(3:1)으로 검사한다.
 * 색을 바꿨을 때 대비가 떨어지면 여기서 잡힌다.
 */
class ColorContrastTest {
    @Test
    fun lightTheme_textColorsMeetAa() {
        assertTextColorsReadable("라이트", LightColorScheme, LightCashNoteColors)
    }

    @Test
    fun darkTheme_textColorsMeetAa() {
        assertTextColorsReadable("다크", DarkColorScheme, DarkCashNoteColors)
    }

    @Test
    fun contrastRatio_matchesWcagReference() {
        // WCAG 정의상 검정·흰색은 21:1, 같은 색은 1:1이다
        assertNear(21.0, contrastRatio(Color.Black, Color.White))
        assertNear(1.0, contrastRatio(Color.White, Color.White))
    }

    @Test
    fun lightTheme_categoryIconsMeetGraphicContrast() {
        assertCategoryIconsVisible("라이트", LightColorScheme, isDarkTheme = false)
    }

    @Test
    fun darkTheme_categoryIconsMeetGraphicContrast() {
        assertCategoryIconsVisible("다크", DarkColorScheme, isDarkTheme = true)
    }

    @Test
    fun lightTheme_summaryCardColorsMeetContrast() {
        assertSummaryCardReadable("라이트", LightCashNoteColors.summaryCard)
    }

    @Test
    fun darkTheme_summaryCardColorsMeetContrast() {
        assertSummaryCardReadable("다크", DarkCashNoteColors.summaryCard)
    }

    @Test
    fun mainButton_labelMeetsAaInBothThemes() {
        // 라이트·다크가 같은 진한 초록과 흰 글자를 쓴다 (#342)
        for (colors in listOf(LightCashNoteColors, DarkCashNoteColors)) {
            val ratio = contrastRatio(colors.onMainButton, colors.mainButton)
            assertTrue("주요 버튼 글자 대비 부족: $ratio", ratio >= MIN_TEXT_CONTRAST)
        }
        assertEquals(LightCashNoteColors.mainButton, DarkCashNoteColors.mainButton)
    }

    @Test
    fun selectedChoice_labelMeetsAa() {
        // 선택 버튼·칩의 고른 칸은 secondaryContainer 위에 primary 글자를 쓴다 (#342)
        for (scheme in listOf(LightColorScheme, DarkColorScheme)) {
            val ratio = contrastRatio(scheme.primary, scheme.secondaryContainer)
            assertTrue("선택 글자 대비 부족: $ratio", ratio >= MIN_TEXT_CONTRAST)
        }
    }

    @Test
    fun categoryChipIcons_meetGraphicContrast() {
        // 입력 화면의 고르지 않은 칩은 원 없이 화면 배경에 바로 아이콘을 그린다 (#346).
        // 고른 칩의 아이콘은 글자와 같은 색이라 selectedChoice_labelMeetsAa가 검사한다
        val failures = listOf(LightColorScheme to false, DarkColorScheme to true)
            .flatMap { (scheme, isDarkTheme) ->
                categoryColorPalette.mapNotNull { value ->
                    val name = "dark=$isDarkTheme ${value.toString(16)}"
                    val icon = categoryIconColor(Color(value), isDarkTheme)
                    lowContrast(name, icon, scheme.surface, MIN_GRAPHIC_CONTRAST)
                }
            }
        assertTrue("칩 아이콘 대비 부족: $failures", failures.isEmpty())
    }

    /** 요약 카드의 글자가 그라데이션 양 끝에서 읽히고, 예산 막대가 빈 부분과 구분되는지 검사한다 */
    private fun assertSummaryCardReadable(theme: String, colors: SummaryCardColors) {
        val barColors = mapOf(
            "accent" to colors.accent,
            "warning" to colors.warning,
            "exceeded" to colors.exceeded
        )
        val containers = mapOf("start" to colors.containerStart, "end" to colors.containerEnd)
        val failures = containers.flatMap { (containerName, container) ->
            val track = colors.track.compositeOver(container)
            val texts = (barColors + ("content" to colors.content)).mapNotNull { (name, color) ->
                lowContrast("$name on $containerName", color, container, MIN_TEXT_CONTRAST)
            }
            val bars = barColors.mapNotNull { (name, color) ->
                lowContrast("$name bar on $containerName", color, track, MIN_GRAPHIC_CONTRAST)
            }
            texts + bars
        }
        assertTrue("$theme 테마 요약 카드 대비 부족: $failures", failures.isEmpty())
    }

    /** 대비가 [min]보다 낮으면 알아볼 수 있는 설명을, 충분하면 null을 준다 */
    private fun lowContrast(name: String, color: Color, background: Color, min: Double): String? {
        val ratio = contrastRatio(color, background)
        return if (ratio < min) "$name = ${"%.2f".format(ratio)}" else null
    }

    /** 고를 수 있는 모든 색에서 아이콘이 화면 배경 위의 옅은 원과 구분되는지 검사한다 */
    private fun assertCategoryIconsVisible(
        theme: String,
        scheme: ColorScheme,
        isDarkTheme: Boolean
    ) {
        val failures = categoryColorPalette.mapNotNull { value ->
            val color = Color(value)
            val container = categoryIconContainerColor(color).compositeOver(scheme.surface)
            val ratio = contrastRatio(categoryIconColor(color, isDarkTheme), container)
            if (ratio < MIN_GRAPHIC_CONTRAST) {
                "${value.toString(16)} = ${"%.2f".format(ratio)}"
            } else {
                null
            }
        }
        assertTrue("$theme 테마 아이콘 대비 부족: $failures", failures.isEmpty())
    }

    private fun assertTextColorsReadable(
        theme: String,
        scheme: ColorScheme,
        colors: CashNoteColors
    ) {
        val textColors = mapOf(
            "income" to colors.income,
            "expense" to colors.expense,
            "warning" to colors.warning,
            "onSurface" to scheme.onSurface,
            "onSurfaceVariant" to scheme.onSurfaceVariant,
            "primary" to scheme.primary,
            "error" to scheme.error
        )
        // 목록·화면 배경과 카드·하단 바·다이얼로그 같은 표면 컨테이너
        val surfaces = mapOf(
            "background" to scheme.background,
            "surface" to scheme.surface,
            "surfaceContainerLowest" to scheme.surfaceContainerLowest,
            "surfaceContainerLow" to scheme.surfaceContainerLow,
            "surfaceContainer" to scheme.surfaceContainer,
            "surfaceContainerHigh" to scheme.surfaceContainerHigh,
            "surfaceContainerHighest" to scheme.surfaceContainerHighest
        )
        val failures = textColors.flatMap { (textName, text) ->
            surfaces.mapNotNull { (surfaceName, surface) ->
                val ratio = contrastRatio(text, surface)
                if (ratio < MIN_TEXT_CONTRAST) {
                    "$textName on $surfaceName = ${"%.2f".format(ratio)}"
                } else {
                    null
                }
            }
        }
        assertTrue("$theme 테마 대비 부족: $failures", failures.isEmpty())
    }

    private fun contrastRatio(a: Color, b: Color): Double {
        val lighter = maxOf(a.luminance(), b.luminance())
        val darker = minOf(a.luminance(), b.luminance())
        return (lighter + 0.05) / (darker + 0.05)
    }

    private fun assertNear(expected: Double, actual: Double) {
        assertTrue("expected $expected but was $actual", kotlin.math.abs(expected - actual) < 0.01)
    }

    private companion object {
        /** WCAG 2.1 AA, 일반 크기 글자 */
        const val MIN_TEXT_CONTRAST = 4.5

        /** WCAG 2.1 AA, 아이콘 같은 그래픽 */
        const val MIN_GRAPHIC_CONTRAST = 3.0
    }
}
