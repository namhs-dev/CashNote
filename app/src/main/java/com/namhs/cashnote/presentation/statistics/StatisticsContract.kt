package com.namhs.cashnote.presentation.statistics

import com.namhs.cashnote.domain.model.CategoryExpense
import com.namhs.cashnote.domain.model.StatisticsPeriod
import java.time.LocalDate

/** 통계를 볼 기간 단위 (#102). 화면의 "주 · 월 · 년 · 기간" 버튼 */
enum class StatisticsUnit {
    WEEK,
    MONTH,
    YEAR,

    /** 사용자가 날짜 범위 선택 창에서 고른 기간 */
    CUSTOM
}

/** 날짜 범위 선택 창에 처음 선택해 둘 범위. [end]는 포함한다 */
data class DateRangeSelection(val start: LocalDate, val end: LocalDate)

/** 통계 화면 상태 */
data class StatisticsUiState(
    /** 표시 중인 기간. 홈과 별개로 이 화면이 기억한다 */
    val period: StatisticsPeriod,
    /** 오늘. 날짜 범위 선택 창에서 오늘 이후를 막고, 기간 표시에서 올해인지 판단하는 데 쓴다 */
    val today: LocalDate,
    val isLoading: Boolean = true,
    /** 카테고리별 지출. 금액이 큰 순서 */
    val expenses: List<CategoryExpense> = emptyList(),
    /** null이 아니면 날짜 범위 선택 창을 이 범위가 선택된 상태로 띄운다 */
    val rangePicker: DateRangeSelection? = null
) {
    val unit: StatisticsUnit
        get() = when (period) {
            is StatisticsPeriod.Week -> StatisticsUnit.WEEK
            is StatisticsPeriod.Month -> StatisticsUnit.MONTH
            is StatisticsPeriod.Year -> StatisticsUnit.YEAR
            is StatisticsPeriod.Custom -> StatisticsUnit.CUSTOM
        }

    /**
     * 다음 기간 화살표를 누를 수 있다. 사용자 지정 기간이나, 오늘이 든 기간(또는 그 뒤)에서는 막는다.
     * 앞으로의 지출은 아직 없으므로 미래 기간으로 넘어가지 않게 한다
     */
    val canGoNext: Boolean
        get() = period.next() != null && period.endExclusive <= today

    /** 이 기간의 총 지출 */
    val totalExpense: Long
        get() = expenses.sumOf { it.amount }

    /** 불러오기가 끝났는데 지출이 하나도 없다 */
    val isEmpty: Boolean
        get() = !isLoading && expenses.isEmpty()
}

/** 통계 화면에서 발생하는 사용자 의도 */
sealed interface StatisticsIntent {
    /**
     * 단위 버튼. 주·월·년은 기준 날짜가 든 기간으로 바로 바꾸고,
     * 기간([StatisticsUnit.CUSTOM])은 날짜 범위 선택 창을 연다
     */
    data class UnitSelected(val unit: StatisticsUnit) : StatisticsIntent

    /** 상단 바의 이전 기간 화살표. 사용자 지정 기간에는 없다 */
    data object PreviousClicked : StatisticsIntent

    /** 상단 바의 다음 기간 화살표. 사용자 지정 기간에는 없다 */
    data object NextClicked : StatisticsIntent

    /** 사용자 지정 기간일 때 상단 바의 기간 글자를 눌렀다. 날짜 범위 선택 창을 다시 연다 */
    data object PeriodLabelClicked : StatisticsIntent

    /** 날짜 범위 선택 창에서 확인. 시작일만 골랐으면 [end]는 [start]와 같다 */
    data class CustomRangeSelected(val start: LocalDate, val end: LocalDate) : StatisticsIntent

    /** 날짜 범위 선택 창을 취소하거나 바깥을 눌러 닫았다 */
    data object RangePickerDismissed : StatisticsIntent
}

/** 통계 화면의 일회성 이벤트. 지금은 없다 */
sealed interface StatisticsSideEffect
