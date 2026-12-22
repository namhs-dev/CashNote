package com.namhs.cashnote.presentation.statistics

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 도넛이 12시부터 시계 방향으로 조각이 차례로 이어지며 채워지는지 (#226) */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "mdpi")
class DonutChartFillTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val first = Color.Red
    private val second = Color.Blue

    private fun setChart() {
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            Box(
                Modifier
                    .size(CHART_SIZE.dp)
                    .background(Color.White)
                    .testTag("chart")
            ) {
                DonutChart(
                    slices = listOf(DonutSlice(first, 0.5f), DonutSlice(second, 0.5f)),
                    contentDescription = "차트",
                    strokeWidth = STROKE.dp
                )
            }
        }
    }

    // 12시에서 시계 방향으로 degrees만큼 간 링 위 점의 색
    private fun colorAt(degrees: Float): Color {
        val pixels = composeRule.onNodeWithTag("chart").captureToImage().toPixelMap()
        val center = CHART_SIZE / 2f
        val radius = (CHART_SIZE - STROKE) / 2f
        val radians = Math.toRadians(degrees.toDouble())
        val x = center + radius * sin(radians).toFloat()
        val y = center - radius * cos(radians).toFloat()
        return pixels[x.toInt(), y.toInt()]
    }

    private fun assertColor(expected: Color, degrees: Float) {
        assertEquals("${degrees}도 방향", expected, colorAt(degrees))
    }

    @Test
    fun fillsClockwiseFromTwelve_sliceBySlice() {
        setChart()

        // 시작: 링 위 모든 점이 비어 있다
        composeRule.mainClock.advanceTimeByFrame()
        RING_POINTS.forEach { assertColor(Color.White, it) }

        // 300ms: 이징 때문에 이미 80% 가까이 찼지만 11시 방향은 아직 비어 있다.
        // 5시 방향(150도)이 첫 조각 색이면, 조각들이 동시에 자라지 않고 차례로 채워진 것이다
        composeRule.mainClock.advanceTimeBy(300)
        assertColor(first, 45f)
        assertColor(first, 150f)
        assertColor(Color.White, 330f)

        // 끝: 모든 점이 채워지고, 앞 절반은 첫 조각, 뒤 절반은 둘째 조각이다
        composeRule.mainClock.advanceTimeBy(400)
        RING_POINTS.forEach { assertColor(if (it < 180f) first else second, it) }
    }

    private companion object {
        const val CHART_SIZE = 200
        const val STROKE = 32

        // 이음매(0, 180도)를 피한 링 위 점들
        val RING_POINTS = listOf(45f, 90f, 150f, 210f, 270f, 330f)
    }
}
