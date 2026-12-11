package com.namhs.cashnote.presentation.statistics

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.namhs.cashnote.domain.model.StatisticsPeriod
import com.namhs.cashnote.domain.usecase.GetCategoryExpensesUseCase
import com.namhs.cashnote.presentation.base.MviViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeParseException
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

@HiltViewModel
class StatisticsViewModel @Inject constructor(
    private val savedStateHandle: SavedStateHandle,
    clock: Clock,
    private val getCategoryExpenses: GetCategoryExpensesUseCase
) : MviViewModel<StatisticsUiState, StatisticsIntent, StatisticsSideEffect>(
    LocalDate.now(clock).let { today ->
        // 프로세스가 정리됐다가 복원되면 보던 기간에서 다시 시작한다
        StatisticsUiState(
            period = restorePeriod(savedStateHandle) ?: StatisticsPeriod.Month.containing(today),
            today = today
        )
    }
) {

    init {
        observePeriod()
    }

    override fun onIntent(intent: StatisticsIntent) {
        when (intent) {
            is StatisticsIntent.UnitSelected -> selectUnit(intent.unit)

            StatisticsIntent.PreviousClicked -> currentState.period.previous()?.let(::showPeriod)

            StatisticsIntent.NextClicked -> {
                if (currentState.canGoNext) currentState.period.next()?.let(::showPeriod)
            }

            StatisticsIntent.PeriodLabelClicked -> {
                // 화살표가 없는 사용자 지정 기간만 글자를 눌러 다시 고른다
                if (currentState.period is StatisticsPeriod.Custom) openRangePicker()
            }

            is StatisticsIntent.CustomRangeSelected -> {
                val (start, end) = listOf(intent.start, intent.end).sorted()
                setState { copy(rangePicker = null) }
                showPeriod(StatisticsPeriod.Custom(start, end))
            }

            StatisticsIntent.RangePickerDismissed -> setState { copy(rangePicker = null) }
        }
    }

    // 기간이 바뀔 때마다 그 기간의 카테고리별 지출을 다시 구독한다. 이전 구독은 flatMapLatest가 취소한다
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observePeriod() {
        viewModelScope.launch {
            uiState.map { it.period }
                .distinctUntilChanged()
                .flatMapLatest { period -> getCategoryExpenses(period) }
                .collect { expenses -> setState { copy(isLoading = false, expenses = expenses) } }
        }
    }

    /**
     * 주·월·년은 기준 날짜가 든 기간으로 바꾼다. 보던 기간에 오늘이 들어 있으면 오늘, 아니면 보던 기간의 시작일이다.
     * 기간(사용자 지정)은 지금 보던 기간을 선택한 상태로 날짜 범위 선택 창을 연다. 확인해야 바뀐다
     */
    private fun selectUnit(unit: StatisticsUnit) {
        val state = currentState
        if (unit == state.unit && unit != StatisticsUnit.CUSTOM) return
        val anchor = anchorDate(state.period, state.today)
        when (unit) {
            StatisticsUnit.WEEK -> showPeriod(StatisticsPeriod.Week.containing(anchor))
            StatisticsUnit.MONTH -> showPeriod(StatisticsPeriod.Month.containing(anchor))
            StatisticsUnit.YEAR -> showPeriod(StatisticsPeriod.Year.containing(anchor))
            StatisticsUnit.CUSTOM -> openRangePicker()
        }
    }

    /** 오늘 이후는 고를 수 없으므로, 보던 기간에서 오늘 이후 부분은 오늘로 줄여 선택해 둔다 */
    private fun openRangePicker() {
        val state = currentState
        val today = state.today
        val period = state.period
        val selection = DateRangeSelection(
            start = minOf(period.start, today),
            end = minOf(period.endExclusive.minusDays(1), today)
        )
        setState { copy(rangePicker = selection) }
    }

    private fun showPeriod(period: StatisticsPeriod) {
        savePeriod(period)
        setState { copy(period = period) }
    }

    private fun savePeriod(period: StatisticsPeriod) {
        savedStateHandle[KEY_UNIT] = currentUnitName(period)
        savedStateHandle[KEY_START] = period.start.toString()
        savedStateHandle[KEY_END] = period.endExclusive.minusDays(1).toString()
    }

    companion object {
        // 홈과 따로 기억하도록 다른 키를 쓴다. 날짜는 "2026-12-11" 형식 문자열
        internal const val KEY_UNIT = "statisticsPeriodUnit"
        internal const val KEY_START = "statisticsPeriodStart"
        internal const val KEY_END = "statisticsPeriodEnd"

        /** #102 전에 저장하던 월 ("2026-11"). 이 값만 있으면 그 달에서 이어 간다 */
        internal const val KEY_MONTH = "statisticsMonth"

        /** 보던 기간에 오늘이 들어 있으면 오늘, 아니면 보던 기간의 시작일 */
        internal fun anchorDate(period: StatisticsPeriod, today: LocalDate): LocalDate =
            if (today >= period.start && today < period.endExclusive) today else period.start

        private fun currentUnitName(period: StatisticsPeriod): String = when (period) {
            is StatisticsPeriod.Week -> StatisticsUnit.WEEK
            is StatisticsPeriod.Month -> StatisticsUnit.MONTH
            is StatisticsPeriod.Year -> StatisticsUnit.YEAR
            is StatisticsPeriod.Custom -> StatisticsUnit.CUSTOM
        }.name

        /** 저장해 둔 기간. 없거나 읽을 수 없으면 null */
        private fun restorePeriod(handle: SavedStateHandle): StatisticsPeriod? = try {
            val unit = handle.get<String>(KEY_UNIT)
                ?.let { name -> StatisticsUnit.entries.firstOrNull { it.name == name } }
            val start = handle.get<String>(KEY_START)?.let(LocalDate::parse)
            val end = handle.get<String>(KEY_END)?.let(LocalDate::parse)
            if (unit != null && start != null && end != null) {
                when (unit) {
                    StatisticsUnit.WEEK ->
                        if (start.dayOfWeek == DayOfWeek.MONDAY) {
                            StatisticsPeriod.Week(start)
                        } else {
                            StatisticsPeriod.Week.containing(start)
                        }

                    StatisticsUnit.MONTH -> StatisticsPeriod.Month.containing(start)

                    StatisticsUnit.YEAR -> StatisticsPeriod.Year.containing(start)

                    StatisticsUnit.CUSTOM ->
                        if (start <= end) StatisticsPeriod.Custom(start, end) else null
                }
            } else {
                handle.get<String>(KEY_MONTH)?.let { StatisticsPeriod.Month(YearMonth.parse(it)) }
            }
        } catch (e: DateTimeParseException) {
            null
        }
    }
}
