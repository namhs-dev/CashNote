package com.namhs.cashnote.presentation.widget

import com.namhs.cashnote.presentation.widget.ExpenseWidgetMonthScheduler.Companion.delayUntilNextMonth
import java.time.Duration
import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

/** 달 바뀜 작업을 다음 달 1일 0시에 맞춘다 (#113) */
class ExpenseWidgetMonthSchedulerTest {
    private val seoul = ZoneId.of("Asia/Seoul")

    private fun delayFrom(dateTime: LocalDateTime) = delayUntilNextMonth(dateTime.atZone(seoul))

    @Test
    fun midMonth_untilFirstOfNextMonth() {
        assertEquals(
            Duration.ofDays(16).plusHours(14),
            delayFrom(LocalDateTime.of(2026, 12, 15, 10, 0))
        )
    }

    @Test
    fun december_untilJanuaryOfNextYear() {
        assertEquals(Duration.ofMinutes(10), delayFrom(LocalDateTime.of(2026, 12, 31, 23, 50)))
    }

    @Test
    fun leapFebruary_countsTwentyNineDays() {
        assertEquals(Duration.ofDays(29), delayFrom(LocalDateTime.of(2028, 2, 1, 0, 0)))
    }

    @Test
    fun exactlyMidnightOfFirst_waitsWholeMonth() {
        assertEquals(Duration.ofDays(31), delayFrom(LocalDateTime.of(2027, 1, 1, 0, 0)))
    }
}
