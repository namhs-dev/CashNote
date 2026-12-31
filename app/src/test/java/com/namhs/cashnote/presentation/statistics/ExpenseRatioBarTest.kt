package com.namhs.cashnote.presentation.statistics

import org.junit.Assert.assertEquals
import org.junit.Test

/** 통계 목록 막대의 길이 (#362) */
class ExpenseRatioBarTest {
    private fun width(ratio: Float, progress: Float = 1f) =
        ratioBarWidth(trackWidth = 200f, minWidth = 6f, ratio = ratio, progress = progress)

    @Test
    fun fullProgress_matchesRatio() {
        assertEquals(70f, width(0.35f), 0.01f)
        assertEquals(200f, width(1f), 0.01f)
    }

    @Test
    fun halfProgress_isHalfOfFinalWidth() {
        assertEquals(0f, width(0.35f, progress = 0f), 0.01f)
        assertEquals(35f, width(0.35f, progress = 0.5f), 0.01f)
    }

    @Test
    fun tinyRatio_isStillVisible() {
        assertEquals(6f, width(0.001f), 0.01f)
        assertEquals(0f, width(0f), 0.01f)
    }
}
