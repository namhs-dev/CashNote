package com.namhs.cashnote.presentation.statistics

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.namhs.cashnote.R
import com.namhs.cashnote.presentation.theme.CashNoteTheme

/** 도넛 차트 조각 하나. [ratio]는 0~1, 한 차트의 비율을 모두 더하면 1이다 */
data class DonutSlice(val color: Color, val ratio: Float)

/**
 * 비율대로 조각을 그리는 도넛 차트. 12시 방향에서 시작해 시계 방향으로 [slices] 순서대로 그린다.
 * 차트 자체는 [contentDescription] 하나로 읽히므로, 실제 값은 범례 등 텍스트로 따로 보여 준다.
 * 처음 그릴 때와 [slices]가 바뀔 때 12시부터 시계 방향으로 조각이 차례로 이어지며 채워진다 (#226).
 *
 * @param progress 채워진 정도 0~1. 다른 그림과 함께 차오르게 하려면 [rememberFillProgress]를 나눠 쓴다
 */
@Composable
internal fun DonutChart(
    slices: List<DonutSlice>,
    contentDescription: String,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 32.dp,
    progress: State<Float> = rememberFillProgress(slices),
    centerContent: @Composable () -> Unit = {}
) {
    Box(modifier = modifier.aspectRatio(1f), contentAlignment = Alignment.Center) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .semantics { this.contentDescription = contentDescription }
        ) {
            val stroke = strokeWidth.toPx()
            // 선 두께의 절반만큼 안쪽에 그려야 바깥 테두리가 잘리지 않는다
            val diameter = size.minDimension - stroke
            val topLeft = Offset((size.width - diameter) / 2, (size.height - diameter) / 2)
            // 전체에서 지금까지 채운 각도. 각 조각은 이 각도를 넘지 않는 만큼만 그려서 앞 조각부터 차례로 찬다
            val filledAngle = progress.value * 360f
            var startAngle = 0f
            slices.forEach { slice ->
                val sweepAngle = slice.ratio * 360f
                val visibleSweep = (filledAngle - startAngle).coerceIn(0f, sweepAngle)
                if (visibleSweep > 0f) {
                    drawArc(
                        color = slice.color,
                        // 0도가 3시 방향이라 -90도를 더해 12시에서 시작한다
                        startAngle = startAngle - 90f,
                        sweepAngle = visibleSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = Size(diameter, diameter),
                        style = Stroke(width = stroke)
                    )
                }
                startAngle += sweepAngle
            }
        }
        // 가운데 내용이 고리에 닿지 않게 고리 안쪽 폭까지만 쓰게 한다 (#365)
        Box(
            modifier = Modifier.padding(strokeWidth + CENTER_PADDING),
            contentAlignment = Alignment.Center
        ) {
            centerContent()
        }
    }
}

/**
 * 처음 그릴 때와 [key]가 바뀔 때 0에서 1로 차오르는 값 (#226).
 * 그릴 때만 읽어야 애니메이션 중에 다시 컴포지션하지 않는다
 */
@Composable
internal fun rememberFillProgress(key: Any): State<Float> {
    val progress = remember { Animatable(0f) }
    LaunchedEffect(key) {
        progress.snapTo(0f)
        progress.animateTo(1f, tween(FILL_DURATION_MILLIS))
    }
    return progress.asState()
}

// 반복해서 볼 때 답답하지 않을 만큼만 (#226)
private const val FILL_DURATION_MILLIS = 600

// 가운데 글자는 위아래 두 줄이라 원의 가장 넓은 곳보다 좁은 자리에 놓인다. 그만큼 더 띄운다
private val CENTER_PADDING = 12.dp

@Preview
@Composable
private fun DonutChartPreview() {
    CashNoteTheme {
        Surface {
            DonutChart(
                slices = listOf(
                    DonutSlice(Color(0xFFE57373), 0.5f),
                    DonutSlice(Color(0xFF64B5F6), 0.3f),
                    DonutSlice(Color(0xFF81C784), 0.15f),
                    DonutSlice(Color(0xFFFFB74D), 0.05f)
                ),
                contentDescription = stringResource(R.string.statistics_chart_description),
                modifier = Modifier
                    .padding(16.dp)
                    .size(200.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("총 지출", style = MaterialTheme.typography.bodyMedium)
                    Text("40,000원", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}
