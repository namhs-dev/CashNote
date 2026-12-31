package com.namhs.cashnote.presentation.statistics

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * 전체 지출에서 차지하는 비율만큼 채운 막대 (#362). 도넛 차트와 같은 [progress]로 함께 차오른다.
 * 값은 옆의 글자로 읽히므로 스크린리더에는 알리지 않는다
 */
@Composable
internal fun ExpenseRatioBar(
    ratio: Float,
    color: Color,
    progress: State<Float>,
    modifier: Modifier = Modifier
) {
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    Spacer(
        modifier = modifier
            .height(6.dp)
            .drawBehind {
                val radius = CornerRadius(size.height / 2)
                drawRoundRect(color = trackColor, cornerRadius = radius)
                val width = ratioBarWidth(size.width, size.height, ratio, progress.value)
                if (width > 0f) {
                    drawRoundRect(
                        color = color,
                        size = Size(width, size.height),
                        cornerRadius = radius
                    )
                }
            }
    )
}

/** 채울 길이. 비율이 아주 작아도 다 차면 [minWidth]짜리 점 하나로는 보이게 한다 */
internal fun ratioBarWidth(
    trackWidth: Float,
    minWidth: Float,
    ratio: Float,
    progress: Float
): Float {
    if (ratio <= 0f) return 0f
    return (trackWidth * ratio).coerceIn(minWidth, trackWidth) * progress
}
