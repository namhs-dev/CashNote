package com.namhs.cashnote.presentation.statistics

import androidx.lifecycle.SavedStateHandle
import com.namhs.cashnote.domain.model.Category
import com.namhs.cashnote.domain.model.CategoryExpense
import com.namhs.cashnote.domain.model.StatisticsPeriod
import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.domain.usecase.GetCategoryExpensesUseCase
import com.namhs.cashnote.testing.FakeCategoryRepository
import com.namhs.cashnote.testing.FakeTransactionRepository
import com.namhs.cashnote.testing.MainDispatcherRule
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class StatisticsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    /** 2026-12-11 (금) 10:00, Asia/Seoul */
    private val clock = Clock.fixed(Instant.parse("2026-12-11T01:00:00Z"), ZoneId.of("Asia/Seoul"))
    private val today = LocalDate.of(2026, 12, 11)
    private val december = YearMonth.of(2026, 12)

    private val food = Category(1, "식비", TransactionType.EXPENSE, "food", 0xFFE57373)
    private val transport = Category(2, "교통", TransactionType.EXPENSE, "transport", 0xFF64B5F6)

    private val transactionRepository = FakeTransactionRepository(
        listOf(
            transaction(id = 1, category = food, amount = 30_000, date = date(2026, 12, 1)),
            transaction(id = 2, category = transport, amount = 10_000, date = date(2026, 12, 2)),
            // 오늘이 든 주(12월 7일 ~ 13일)
            transaction(id = 3, category = food, amount = 2_000, date = date(2026, 12, 8)),
            transaction(id = 4, category = transport, amount = 5_000, date = date(2027, 1, 1))
        )
    )
    private val categoryRepository = FakeCategoryRepository(listOf(food, transport))

    private fun date(year: Int, month: Int, day: Int) = LocalDate.of(year, month, day)

    // 처음 상태

    @Test
    fun init_showsThisMonth() {
        val state = viewModel().uiState.value

        assertFalse(state.isLoading)
        assertEquals(StatisticsPeriod.Month(december), state.period)
        assertEquals(StatisticsUnit.MONTH, state.unit)
        assertEquals(today, state.today)
        assertEquals(
            listOf(
                CategoryExpense(food, 32_000, 0.7619048f, 76),
                CategoryExpense(transport, 10_000, 0.23809524f, 24)
            ),
            state.expenses
        )
        assertEquals(42_000L, state.totalExpense)
        assertNull(state.rangePicker)
    }

    // 화살표

    @Test
    fun nextClicked_fromPastMonth_movesToNextMonth() {
        val viewModel = viewModel()
        viewModel.onIntent(StatisticsIntent.PreviousClicked) // 11월

        viewModel.onIntent(StatisticsIntent.NextClicked)

        assertEquals(StatisticsPeriod.Month(december), viewModel.uiState.value.period)
        assertEquals(42_000L, viewModel.uiState.value.totalExpense)
    }

    @Test
    fun nextClicked_onPeriodWithToday_isBlocked() {
        val viewModel = viewModel()
        assertFalse(viewModel.uiState.value.canGoNext)

        viewModel.onIntent(StatisticsIntent.NextClicked)

        assertEquals(StatisticsPeriod.Month(december), viewModel.uiState.value.period)
    }

    @Test
    fun canGoNext_onlyForPastPeriods() {
        val viewModel = viewModel()

        viewModel.onIntent(StatisticsIntent.UnitSelected(StatisticsUnit.WEEK))
        assertFalse(viewModel.uiState.value.canGoNext)
        viewModel.onIntent(StatisticsIntent.PreviousClicked) // 11월 30일 ~ 12월 6일
        assertTrue(viewModel.uiState.value.canGoNext)

        viewModel.onIntent(StatisticsIntent.UnitSelected(StatisticsUnit.YEAR))
        // 지난주의 시작일로 정한 해도 올해(2026년)라 다음 해로 가지 않는다
        assertFalse(viewModel.uiState.value.canGoNext)

        viewModel.onIntent(
            StatisticsIntent.CustomRangeSelected(date(2026, 1, 1), date(2026, 1, 31))
        )
        assertFalse(viewModel.uiState.value.canGoNext)
    }

    @Test
    fun init_withSavedFutureMonth_showsIt_butBlocksNext() {
        val handle = SavedStateHandle(mapOf(StatisticsViewModel.KEY_MONTH to "2027-01"))

        val state = viewModel(handle).uiState.value

        assertEquals(listOf(CategoryExpense(transport, 5_000, 1f, 100)), state.expenses)
        assertFalse(state.canGoNext)
    }

    @Test
    fun previousClicked_toPeriodWithoutExpenses_isEmpty() {
        val viewModel = viewModel()

        viewModel.onIntent(StatisticsIntent.PreviousClicked)

        val state = viewModel.uiState.value
        assertEquals(StatisticsPeriod.Month(december.minusMonths(1)), state.period)
        assertTrue(state.isEmpty)
        assertEquals(0L, state.totalExpense)
    }

    @Test
    fun arrows_doNothingForCustomPeriod() {
        val viewModel = viewModel()
        val custom = StatisticsPeriod.Custom(date(2026, 1, 1), date(2026, 3, 31))
        viewModel.onIntent(StatisticsIntent.CustomRangeSelected(custom.start, custom.endInclusive))

        viewModel.onIntent(StatisticsIntent.PreviousClicked)
        viewModel.onIntent(StatisticsIntent.NextClicked)

        assertEquals(custom, viewModel.uiState.value.period)
    }

    // 단위 바꾸기: 보던 기간에 오늘이 있으면 오늘, 없으면 보던 기간의 시작일이 기준

    @Test
    fun unitSelected_week_fromThisMonth_usesToday() {
        val viewModel = viewModel()

        viewModel.onIntent(StatisticsIntent.UnitSelected(StatisticsUnit.WEEK))

        val state = viewModel.uiState.value
        assertEquals(StatisticsPeriod.Week(date(2026, 12, 7)), state.period)
        assertEquals(StatisticsUnit.WEEK, state.unit)
        assertEquals(listOf(CategoryExpense(food, 2_000, 1f, 100)), state.expenses)
    }

    @Test
    fun unitSelected_year_fromThisMonth_usesToday() {
        val viewModel = viewModel()

        viewModel.onIntent(StatisticsIntent.UnitSelected(StatisticsUnit.YEAR))

        assertEquals(StatisticsPeriod.Year(2026), viewModel.uiState.value.period)
        assertEquals(42_000L, viewModel.uiState.value.totalExpense)
    }

    @Test
    fun unitSelected_week_fromPastMonth_usesPeriodStart() {
        val viewModel = viewModel()
        viewModel.onIntent(StatisticsIntent.PreviousClicked) // 2026년 11월

        viewModel.onIntent(StatisticsIntent.UnitSelected(StatisticsUnit.WEEK))

        // 11월 1일(일)이 든 주는 10월 26일(월)에 시작한다
        assertEquals(StatisticsPeriod.Week(date(2026, 10, 26)), viewModel.uiState.value.period)
    }

    @Test
    fun unitSelected_month_fromPastYear_usesYearStart() {
        val viewModel = viewModel()
        viewModel.onIntent(StatisticsIntent.UnitSelected(StatisticsUnit.YEAR))
        viewModel.onIntent(StatisticsIntent.PreviousClicked) // 2025년

        viewModel.onIntent(StatisticsIntent.UnitSelected(StatisticsUnit.MONTH))

        assertEquals(StatisticsPeriod.Month(YearMonth.of(2025, 1)), viewModel.uiState.value.period)
    }

    @Test
    fun unitSelected_month_fromCustomWithoutToday_usesCustomStart() {
        val viewModel = viewModel()
        viewModel.onIntent(
            StatisticsIntent.CustomRangeSelected(date(2026, 3, 15), date(2026, 5, 10))
        )

        viewModel.onIntent(StatisticsIntent.UnitSelected(StatisticsUnit.MONTH))

        assertEquals(StatisticsPeriod.Month(YearMonth.of(2026, 3)), viewModel.uiState.value.period)
    }

    @Test
    fun unitSelected_week_fromCustomWithToday_usesToday() {
        val viewModel = viewModel()
        viewModel.onIntent(StatisticsIntent.CustomRangeSelected(date(2026, 11, 1), today))

        viewModel.onIntent(StatisticsIntent.UnitSelected(StatisticsUnit.WEEK))

        assertEquals(StatisticsPeriod.Week(date(2026, 12, 7)), viewModel.uiState.value.period)
    }

    // 기간: 지금 보던 기간을 선택한 상태로 날짜 범위 선택 창을 연다

    @Test
    fun unitSelected_custom_opensPickerWithCurrentPeriod_untilToday() {
        val viewModel = viewModel()

        viewModel.onIntent(StatisticsIntent.UnitSelected(StatisticsUnit.CUSTOM))

        val state = viewModel.uiState.value
        // 이번 달 중 오늘 이후는 고를 수 없으므로 끝을 오늘로 줄인다
        assertEquals(DateRangeSelection(date(2026, 12, 1), today), state.rangePicker)
        // 확인하기 전에는 기간이 바뀌지 않는다
        assertEquals(StatisticsPeriod.Month(december), state.period)
    }

    @Test
    fun unitSelected_custom_fromPastWeek_selectsWholeWeek() {
        val viewModel = viewModel()
        viewModel.onIntent(StatisticsIntent.UnitSelected(StatisticsUnit.WEEK))
        viewModel.onIntent(StatisticsIntent.PreviousClicked) // 11월 30일 ~ 12월 6일

        viewModel.onIntent(StatisticsIntent.UnitSelected(StatisticsUnit.CUSTOM))

        assertEquals(
            DateRangeSelection(date(2026, 11, 30), date(2026, 12, 6)),
            viewModel.uiState.value.rangePicker
        )
    }

    @Test
    fun unitSelected_custom_fromFutureMonth_selectsToday() {
        // 다음 화살표로는 미래로 가지 않으므로, 저장해 둔 2027년 1월에서 시작한다
        val viewModel = viewModel(
            SavedStateHandle(mapOf(StatisticsViewModel.KEY_MONTH to "2027-01"))
        )

        viewModel.onIntent(StatisticsIntent.UnitSelected(StatisticsUnit.CUSTOM))

        assertEquals(DateRangeSelection(today, today), viewModel.uiState.value.rangePicker)
    }

    @Test
    fun customRangeSelected_showsCustomPeriodAndClosesPicker() {
        val viewModel = viewModel()
        viewModel.onIntent(StatisticsIntent.UnitSelected(StatisticsUnit.CUSTOM))

        viewModel.onIntent(
            StatisticsIntent.CustomRangeSelected(date(2026, 12, 1), date(2026, 12, 2))
        )

        val state = viewModel.uiState.value
        assertEquals(StatisticsPeriod.Custom(date(2026, 12, 1), date(2026, 12, 2)), state.period)
        assertEquals(StatisticsUnit.CUSTOM, state.unit)
        assertNull(state.rangePicker)
        assertEquals(40_000L, state.totalExpense)
    }

    @Test
    fun customRangeSelected_startOnly_isSingleDay() {
        val viewModel = viewModel()

        viewModel.onIntent(
            StatisticsIntent.CustomRangeSelected(date(2026, 12, 8), date(2026, 12, 8))
        )

        assertEquals(
            StatisticsPeriod.Custom(date(2026, 12, 8), date(2026, 12, 8)),
            viewModel.uiState.value.period
        )
        assertEquals(2_000L, viewModel.uiState.value.totalExpense)
    }

    @Test
    fun rangePickerDismissed_keepsPeriod() {
        val viewModel = viewModel()
        viewModel.onIntent(StatisticsIntent.UnitSelected(StatisticsUnit.CUSTOM))

        viewModel.onIntent(StatisticsIntent.RangePickerDismissed)

        assertNull(viewModel.uiState.value.rangePicker)
        assertEquals(StatisticsPeriod.Month(december), viewModel.uiState.value.period)
    }

    @Test
    fun periodLabelClicked_custom_reopensPickerWithCustomRange() {
        val viewModel = viewModel()
        viewModel.onIntent(
            StatisticsIntent.CustomRangeSelected(date(2026, 1, 1), date(2026, 3, 31))
        )

        viewModel.onIntent(StatisticsIntent.PeriodLabelClicked)

        assertEquals(
            DateRangeSelection(date(2026, 1, 1), date(2026, 3, 31)),
            viewModel.uiState.value.rangePicker
        )
    }

    @Test
    fun periodLabelClicked_month_doesNothing() {
        val viewModel = viewModel()

        viewModel.onIntent(StatisticsIntent.PeriodLabelClicked)

        assertNull(viewModel.uiState.value.rangePicker)
    }

    // 저장과 복원

    @Test
    fun periodChanged_savesToSavedStateHandle() {
        val handle = SavedStateHandle()
        val viewModel = viewModel(handle)

        viewModel.onIntent(StatisticsIntent.UnitSelected(StatisticsUnit.WEEK))

        assertEquals("WEEK", handle.get<String>(StatisticsViewModel.KEY_UNIT))
        assertEquals("2026-12-07", handle.get<String>(StatisticsViewModel.KEY_START))
        assertEquals("2026-12-13", handle.get<String>(StatisticsViewModel.KEY_END))
    }

    @Test
    fun init_withSavedCustomPeriod_restoresIt() {
        val handle = SavedStateHandle(
            mapOf(
                StatisticsViewModel.KEY_UNIT to "CUSTOM",
                StatisticsViewModel.KEY_START to "2026-12-01",
                StatisticsViewModel.KEY_END to "2026-12-02"
            )
        )

        val state = viewModel(handle).uiState.value

        assertEquals(StatisticsPeriod.Custom(date(2026, 12, 1), date(2026, 12, 2)), state.period)
        assertEquals(40_000L, state.totalExpense)
    }

    @Test
    fun init_withSavedWeek_restoresIt() {
        val handle = SavedStateHandle(
            mapOf(
                StatisticsViewModel.KEY_UNIT to "WEEK",
                StatisticsViewModel.KEY_START to "2026-11-30",
                StatisticsViewModel.KEY_END to "2026-12-06"
            )
        )

        assertEquals(
            StatisticsPeriod.Week(date(2026, 11, 30)),
            viewModel(handle).uiState.value.period
        )
    }

    @Test
    fun init_withOldSavedMonth_continuesThatMonth() {
        // #102 전에 저장한 값
        val handle = SavedStateHandle(mapOf(StatisticsViewModel.KEY_MONTH to "2027-01"))

        val state = viewModel(handle).uiState.value

        assertEquals(StatisticsPeriod.Month(YearMonth.of(2027, 1)), state.period)
        assertEquals(5_000L, state.totalExpense)
    }

    @Test
    fun init_withBrokenSavedValue_startsAtThisMonth() {
        val handle = SavedStateHandle(
            mapOf(
                StatisticsViewModel.KEY_UNIT to "CUSTOM",
                StatisticsViewModel.KEY_START to "어제",
                StatisticsViewModel.KEY_END to "2026-12-02"
            )
        )

        assertEquals(StatisticsPeriod.Month(december), viewModel(handle).uiState.value.period)
    }

    private fun viewModel(savedStateHandle: SavedStateHandle = SavedStateHandle()) =
        StatisticsViewModel(
            savedStateHandle = savedStateHandle,
            clock = clock,
            getCategoryExpenses = GetCategoryExpensesUseCase(
                transactionRepository,
                categoryRepository
            )
        )

    private fun transaction(id: Long, category: Category, amount: Long, date: LocalDate) =
        Transaction(
            id = id,
            amount = amount,
            type = category.type,
            categoryId = category.id,
            date = date,
            createdAt = Instant.parse("2026-01-01T00:00:00Z")
        )
}
