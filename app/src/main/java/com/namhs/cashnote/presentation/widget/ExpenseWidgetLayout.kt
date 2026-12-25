package com.namhs.cashnote.presentation.widget

import android.content.Context
import android.graphics.Typeface
import android.os.Build
import android.text.StaticLayout
import android.text.TextPaint
import android.util.TypedValue
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import kotlin.math.ceil

/**
 * 위젯 크기에 맞춘 버튼 모양과 글자 크기 (#316).
 *
 * 위젯 글자는 옆으로 넘치면 "1,511,1…"로 잘리고 아래로 넘치면 마지막 줄이 잘린다. Glance에는 글자를 크기에
 * 맞춰 줄이는 기능이 없어 그리기 전에 재서 정한다. 글자 크기는 sp다
 */
internal data class ExpenseWidgetLayout(
    /** true면 버튼을 [+ 추가] 대신 [+]만 보인다 */
    val isCompact: Boolean,
    val amountFontSize: Int,
    /** "12월 지출" */
    val monthFontSize: Int,
    val budgetFontSize: Int
)

/** 글자 하나를 그릴 때의 크기(dp)를 잰다 */
internal fun interface WidgetTextMeasurer {
    fun measure(text: String, fontSize: Int, isBold: Boolean): DpSize
}

internal fun expenseWidgetLayout(
    widgetSize: DpSize,
    amountText: String,
    monthText: String,
    budgetText: String?,
    addText: String,
    measurer: WidgetTextMeasurer
): ExpenseWidgetLayout {
    val isCompact = widgetSize.width < COMPACT_WIDTH
    val buttonWidth = if (isCompact) {
        ICON_BUTTON_WIDTH
    } else {
        ADD_BUTTON_EXTRA_WIDTH + measurer.measure(addText, ADD_BUTTON_FONT_SIZE, false).width
    }
    val maxWidth = widgetSize.width - WIDGET_HORIZONTAL_PADDING * 2 - WIDGET_BUTTON_GAP -
        buttonWidth - SAFETY_MARGIN
    val maxHeight = widgetSize.height - WIDGET_VERTICAL_PADDING * 2

    fun amount(size: Int) = measurer.measure(amountText, size, true)
    fun month(size: Int) = measurer.measure(monthText, size, false)
    fun budget(size: Int) = budgetText?.let { measurer.measure(it, size, false) } ?: DpSize.Zero

    // 폭에 맞는 가장 큰 크기에서 시작해, 세 줄 높이가 넘치면 금액부터 줄이고 그래도 넘치면 작은 글자를 줄인다
    val fitting = ExpenseWidgetLayout(
        isCompact = isCompact,
        amountFontSize = AMOUNT_FONT_SIZES.firstOrLast { amount(it).width <= maxWidth },
        monthFontSize = CAPTION_FONT_SIZES.first(),
        budgetFontSize = CAPTION_FONT_SIZES.firstOrLast { budget(it).width <= maxWidth }
    )
    val candidates = CAPTION_FONT_SIZES.flatMap { caption ->
        AMOUNT_FONT_SIZES.map { amount ->
            fitting.copy(
                amountFontSize = minOf(amount, fitting.amountFontSize),
                monthFontSize = caption,
                budgetFontSize = minOf(caption, fitting.budgetFontSize)
            )
        }
    }
    return candidates.firstOrLast {
        val height = amount(it.amountFontSize).height + month(it.monthFontSize).height +
            budget(it.budgetFontSize).height
        height <= maxHeight
    }
}

/**
 * 휴대폰의 글꼴과 글자 크기 설정까지 넣어 잰다.
 *
 * 한글은 숫자와 다른 글꼴로 그려져 줄이 더 높다. 글꼴 크기만 보면 낮게 나오므로 TextView처럼 배치해서 잰다
 */
internal fun widgetTextMeasurer(context: Context): WidgetTextMeasurer {
    val metrics = context.resources.displayMetrics
    return WidgetTextMeasurer { text, fontSize, isBold ->
        val paint = TextPaint().apply {
            typeface = if (isBold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
            textSize =
                TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, fontSize.toFloat(), metrics)
        }
        val width = paint.measureText(text)
        val layout = StaticLayout.Builder
            .obtain(text, 0, text.length, paint, ceil(width).toInt())
            .setMaxLines(1)
            .apply {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    setUseLineSpacingFromFallbacks(true)
                }
            }
            .build()
        DpSize(
            width = (width / metrics.density).dp,
            height = (layout.height / metrics.density).dp
        )
    }
}

/** 조건에 맞는 첫 값. 맞는 것이 없으면 가장 작은 마지막 값 */
private fun <T> List<T>.firstOrLast(predicate: (T) -> Boolean): T = firstOrNull(predicate) ?: last()

internal val WIDGET_HORIZONTAL_PADDING = 16.dp

/** 내용은 세로 가운데에 놓이므로 보통은 이보다 넓게 비고, 글자를 키우면 이만큼까지 쓴다 */
internal val WIDGET_VERTICAL_PADDING = 4.dp

/** 글자와 버튼 사이 */
internal val WIDGET_BUTTON_GAP = 8.dp

/** 이보다 좁으면 [+]만 보인다. [+ 추가]를 두고도 천만 원대 금액(약 119dp)이 들어가는 폭이다 */
private val COMPACT_WIDTH = 250.dp

/** Glance CircleIconButton의 크기 */
private val ICON_BUTTON_WIDTH = 48.dp

/** Glance FilledButton에서 글자를 뺀 폭(좌우 여백, 아이콘, 아이콘과 글자 사이) */
private val ADD_BUTTON_EXTRA_WIDTH = 66.dp
private const val ADD_BUTTON_FONT_SIZE = 14

/** 홈 앱이 그리는 폭과 앱에서 잰 폭의 작은 차이를 덮는다 */
private val SAFETY_MARGIN = 2.dp

private val AMOUNT_FONT_SIZES = listOf(20, 18, 16, 14)
private val CAPTION_FONT_SIZES = listOf(12, 11, 10)
