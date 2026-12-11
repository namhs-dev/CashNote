package com.namhs.cashnote.domain.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

/**
 * 통계를 볼 기간 (#102). [start] 이상 [endExclusive] 미만의 날짜를 집계한다.
 *
 * 주·월·년은 화살표로 이전·다음 기간으로 옮기고, 사용자가 고른 기간([Custom])은 옮기지 않는다.
 */
sealed interface StatisticsPeriod {
    /** 기간의 첫날 */
    val start: LocalDate

    /** 기간 다음 날. 이 날은 포함하지 않는다 */
    val endExclusive: LocalDate

    /** 화살표로 옮길 이전 기간. 옮기지 않는 기간이면 null */
    fun previous(): StatisticsPeriod?

    /** 화살표로 옮길 다음 기간. 옮기지 않는 기간이면 null */
    fun next(): StatisticsPeriod?

    /** 월요일부터 일요일까지 한 주 */
    data class Week(override val start: LocalDate) : StatisticsPeriod {
        init {
            require(start.dayOfWeek == DayOfWeek.MONDAY) { "주는 월요일에 시작해야 한다: $start" }
        }

        override val endExclusive: LocalDate
            get() = start.plusWeeks(1)

        /** 일요일 */
        val endInclusive: LocalDate
            get() = start.plusDays(6)

        override fun previous(): Week = Week(start.minusWeeks(1))

        override fun next(): Week = Week(start.plusWeeks(1))

        companion object {
            /** [date]가 속한 주 */
            fun containing(date: LocalDate): Week =
                Week(date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)))
        }
    }

    /** 한 달 */
    data class Month(val month: YearMonth) : StatisticsPeriod {
        override val start: LocalDate
            get() = month.atDay(1)

        override val endExclusive: LocalDate
            get() = month.plusMonths(1).atDay(1)

        override fun previous(): Month = Month(month.minusMonths(1))

        override fun next(): Month = Month(month.plusMonths(1))

        companion object {
            /** [date]가 속한 달 */
            fun containing(date: LocalDate): Month = Month(YearMonth.from(date))
        }
    }

    /** 한 해 */
    data class Year(val year: Int) : StatisticsPeriod {
        override val start: LocalDate
            get() = LocalDate.of(year, 1, 1)

        override val endExclusive: LocalDate
            get() = LocalDate.of(year + 1, 1, 1)

        override fun previous(): Year = Year(year - 1)

        override fun next(): Year = Year(year + 1)

        companion object {
            /** [date]가 속한 해 */
            fun containing(date: LocalDate): Year = Year(date.year)
        }
    }

    /** 사용자가 고른 기간. [start]부터 [endInclusive]까지(끝일 포함). 화살표로 옮기지 않는다 */
    data class Custom(override val start: LocalDate, val endInclusive: LocalDate) :
        StatisticsPeriod {
        init {
            require(start <= endInclusive) { "시작일이 끝일보다 늦다: $start ~ $endInclusive" }
        }

        override val endExclusive: LocalDate
            get() = endInclusive.plusDays(1)

        override fun previous(): StatisticsPeriod? = null

        override fun next(): StatisticsPeriod? = null
    }
}
