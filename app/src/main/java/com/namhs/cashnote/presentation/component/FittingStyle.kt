package com.namhs.cashnote.presentation.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.sp

/**
 * [text]가 [maxWidth](px) 안에 한 줄로 들어가도록 글자를 줄인 스타일. 들어가면 [style] 그대로다.
 * 금액이 길거나 글꼴이 클 때 숫자가 잘리지 않게 한다. RollingAmountText처럼 글자별 폭을 더해 잰다.
 * [minFontSize](sp)보다 작게는 줄이지 않는다
 */
@Composable
internal fun fittingStyle(
    text: String,
    style: TextStyle,
    maxWidth: Int,
    minFontSize: Int = MIN_AMOUNT_FONT_SIZE
): TextStyle {
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    return remember(text, style, maxWidth, minFontSize, measurer, density) {
        generateSequence(style) { it.copy(fontSize = (it.fontSize.value - 1).sp) }
            .takeWhile { it.fontSize.value >= minFontSize }
            .firstOrNull { candidate ->
                val widths = text.toSet().associateWith {
                    measurer.measure(it.toString(), candidate, density = density).size.width
                }
                text.sumOf(widths::getValue) <= maxWidth
            }
            ?: style.copy(fontSize = minFontSize.sp)
    }
}

// 금액을 줄일 수 있는 가장 작은 크기(sp)
private const val MIN_AMOUNT_FONT_SIZE = 10
