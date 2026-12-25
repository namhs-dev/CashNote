package com.namhs.cashnote.presentation.widget

import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 위젯 크기에 맞춘 버튼 모양과 글자 크기 (#316) */
class ExpenseWidgetLayoutTest {
    // 에뮬레이터에서 잰 값에 맞췄다: 20sp 굵은 "1,511,100원"이 약 107dp.
    // 한글이 있는 줄 높이는 글자 크기의 약 1.45배
    private fun measurer(fontScale: Float) = WidgetTextMeasurer { text, size, _ ->
        val widths = text.map {
            when {
                it.isDigit() -> 0.575f
                it == ',' || it == ' ' -> 0.25f
                else -> 0.87f
            }
        }
        DpSize((size * fontScale * widths.sum()).dp, (size * fontScale * 1.45f).dp)
    }

    private fun layout(
        width: Int,
        amount: String,
        budget: String? = null,
        fontScale: Float = 1f,
        height: Int = TALL
    ): ExpenseWidgetLayout = expenseWidgetLayout(
        widgetSize = DpSize(width.dp, height.dp),
        amountText = amount,
        monthText = "12월 지출",
        budgetText = budget,
        addText = "추가",
        measurer = measurer(fontScale)
    )

    @Test
    fun fourCells_keepsLabelAndFullSize() {
        val layout = layout(FOUR_CELLS, "123,456,789원", "남은 예산 12,345,678원")

        assertEquals(ExpenseWidgetLayout(false, 20, 12, 12), layout)
    }

    @Test
    fun threeCells_showsIconOnlyAndFitsTensOfMillions() {
        val layout = layout(THREE_CELLS, "12,345,678원", "남은 예산 12,345,678원")

        assertEquals(ExpenseWidgetLayout(true, 20, 12, 12), layout)
    }

    @Test
    fun threeCells_shrinksOnlyWhenTextDoesNotFit() {
        assertEquals(20, layout(THREE_CELLS, "1,511,100원", fontScale = 1.15f).amountFontSize)
        assertEquals(18, layout(THREE_CELLS, "12,345,678원", fontScale = 1.15f).amountFontSize)
    }

    @Test
    fun budgetLine_shrinksSeparatelyFromAmount() {
        val layout = layout(THREE_CELLS, "1,511,100원", "남은 예산 123,456,789원", 1.15f)

        assertEquals(20, layout.amountFontSize)
        assertEquals(10, layout.budgetFontSize)
    }

    @Test
    fun lowHeight_shrinksAmountFirst() {
        val normal = layout(THREE_CELLS, "1,511,100원", "남은 예산 0원", height = ONE_CELL)
        val scaled = layout(THREE_CELLS, "1,511,100원", "남은 예산 0원", 1.15f, ONE_CELL)
        val large = layout(THREE_CELLS, "1,511,100원", "남은 예산 0원", 1.3f, ONE_CELL)

        assertEquals(ExpenseWidgetLayout(true, 20, 12, 12), normal)
        assertEquals(normal, scaled)
        assertEquals(ExpenseWidgetLayout(true, 16, 12, 12), large)
    }

    @Test
    fun lowHeight_shrinksCaptionsWhenAmountIsNotEnough() {
        val layout = layout(THREE_CELLS, "1,511,100원", "남은 예산 0원", 1.45f, ONE_CELL)

        assertEquals(11, layout.monthFontSize)
        assertEquals(11, layout.budgetFontSize)
    }

    @Test
    fun tooSmall_usesSmallestSize() {
        val layout = layout(120, "123,456,789원", "남은 예산 123,456,789원", height = 30)

        assertEquals(ExpenseWidgetLayout(true, 14, 10, 10), layout)
    }

    @Test
    fun compactBoundary() {
        assertTrue(layout(249, "0원").isCompact)
        assertFalse(layout(250, "0원").isCompact)
    }

    private companion object {
        const val THREE_CELLS = 221
        const val FOUR_CELLS = 294
        const val ONE_CELL = 84
        const val TALL = 200
    }
}
