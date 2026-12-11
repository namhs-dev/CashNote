package com.namhs.cashnote.domain.model

import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StatisticsPeriodTest {
    private fun date(year: Int, month: Int, day: Int) = LocalDate.of(year, month, day)

    @Test
    fun week_containing_startsOnMonday() {
        // 2026-12-11은 금요일
        val week = StatisticsPeriod.Week.containing(date(2026, 12, 11))
        assertEquals(date(2026, 12, 7), week.start)
        assertEquals(date(2026, 12, 13), week.endInclusive)
        assertEquals(date(2026, 12, 14), week.endExclusive)
        assertEquals(week, StatisticsPeriod.Week.containing(date(2026, 12, 7)))
        assertEquals(week, StatisticsPeriod.Week.containing(date(2026, 12, 13)))
    }

    @Test
    fun week_crossingYear_movesByWeek() {
        val week = StatisticsPeriod.Week.containing(date(2027, 1, 1))
        assertEquals(date(2026, 12, 28), week.start)
        assertEquals(date(2027, 1, 3), week.endInclusive)
        assertEquals(date(2026, 12, 21), week.previous().start)
        assertEquals(date(2027, 1, 4), week.next().start)
    }

    @Test(expected = IllegalArgumentException::class)
    fun week_notMonday_throws() {
        StatisticsPeriod.Week(date(2026, 12, 8))
    }

    @Test
    fun month_rangeAndMoves_leapFebruary() {
        val feb = StatisticsPeriod.Month(YearMonth.of(2028, 2))
        assertEquals(date(2028, 2, 1), feb.start)
        assertEquals(date(2028, 3, 1), feb.endExclusive)
        assertEquals(YearMonth.of(2028, 1), feb.previous().month)
        assertEquals(YearMonth.of(2028, 3), feb.next().month)
        assertEquals(
            StatisticsPeriod.Month(YearMonth.of(2026, 12)),
            StatisticsPeriod.Month.containing(date(2026, 12, 31))
        )
    }

    @Test
    fun year_rangeAndMoves() {
        val year = StatisticsPeriod.Year.containing(date(2026, 12, 11))
        assertEquals(date(2026, 1, 1), year.start)
        assertEquals(date(2027, 1, 1), year.endExclusive)
        assertEquals(2025, year.previous().year)
        assertEquals(2027, year.next().year)
    }

    @Test
    fun custom_includesEndDate_andDoesNotMove() {
        val custom = StatisticsPeriod.Custom(date(2026, 1, 1), date(2026, 3, 31))
        assertEquals(date(2026, 4, 1), custom.endExclusive)
        assertNull(custom.previous())
        assertNull(custom.next())
    }

    @Test
    fun custom_singleDay() {
        val day = StatisticsPeriod.Custom(date(2026, 12, 11), date(2026, 12, 11))
        assertEquals(date(2026, 12, 12), day.endExclusive)
    }

    @Test(expected = IllegalArgumentException::class)
    fun custom_startAfterEnd_throws() {
        StatisticsPeriod.Custom(date(2026, 12, 12), date(2026, 12, 11))
    }
}
