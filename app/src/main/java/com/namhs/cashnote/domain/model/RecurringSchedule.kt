package com.namhs.cashnote.domain.model

import java.time.LocalDate
import java.time.YearMonth

/**
 * 반복 거래의 결제일 계산 (#104). Android에 의존하지 않는 순수 함수다.
 *
 * - 매달 한 번, [RecurringTransaction.dayOfMonth]에 기록한다. 그 달에 없는 날(31일, 2월 29일 등)이면 그 달 마지막 날이다.
 * - 시작일보다 앞선 결제일은 기록하지 않는다.
 * - 마지막 기록일이 있는 달까지는 기록하지 않는다. 달 단위로 보므로 결제일을 바꿔도 같은 달에 두 번 기록되지 않는다.
 */
object RecurringSchedule {
    /** [month]의 결제일 */
    fun dueDateIn(month: YearMonth, dayOfMonth: Int): LocalDate =
        month.atDay(minOf(dayOfMonth, month.lengthOfMonth()))

    /**
     * [today]까지 아직 기록하지 않은 결제일을 오래된 순서로 돌려준다. 빠진 달이 여러 개면 달마다 하나씩이다.
     * 꺼져 있으면 빈 목록이다.
     */
    fun dueDates(recurring: RecurringTransaction, today: LocalDate): List<LocalDate> {
        if (!recurring.enabled || recurring.startDate > today) return emptyList()

        val startMonth = YearMonth.from(recurring.startDate)
        val afterRecorded = recurring.lastRecordedDate?.let { YearMonth.from(it).plusMonths(1) }
        var month = afterRecorded?.takeIf { it > startMonth } ?: startMonth
        val lastMonth = YearMonth.from(today)

        val dates = mutableListOf<LocalDate>()
        while (month <= lastMonth) {
            val date = dueDateIn(month, recurring.dayOfMonth)
            if (date >= recurring.startDate && date <= today) dates += date
            month = month.plusMonths(1)
        }
        return dates
    }

    /**
     * [today]보다 앞선 가장 최근 결제일. 시작일보다 앞이면 null이다.
     *
     * 추가하거나 켜거나 결제일을 바꿀 때 이 날까지를 처리한 것으로 표시해, 그 전 결제일을 소급해 기록하지 않는다.
     * 오늘이 결제일이면 오늘은 포함하지 않으므로 오늘 바로 기록된다.
     */
    fun latestDueDateBefore(recurring: RecurringTransaction, today: LocalDate): LocalDate? {
        val thisMonth = YearMonth.from(today)
        val inThisMonth = dueDateIn(thisMonth, recurring.dayOfMonth)
        val latest = if (inThisMonth < today) {
            inThisMonth
        } else {
            dueDateIn(thisMonth.minusMonths(1), recurring.dayOfMonth)
        }
        return latest.takeIf { it >= recurring.startDate }
    }
}
