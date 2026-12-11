package com.namhs.cashnote.presentation.statistics

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.namhs.cashnote.domain.model.StatisticsPeriod
import com.namhs.cashnote.presentation.component.NO_BREAK_SPACE
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 통계 기간 표시와 단위 버튼·화살표 (#102) */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StatisticsScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val today = LocalDate.of(2026, 12, 11)
    private val intents = mutableListOf<StatisticsIntent>()

    private fun date(year: Int, month: Int, day: Int) = LocalDate.of(year, month, day)

    private fun setScreen(period: StatisticsPeriod) {
        composeRule.setContent {
            CashNoteTheme {
                StatisticsScreen(
                    state = StatisticsUiState(period = period, today = today, isLoading = false),
                    onIntent = { intents += it }
                )
            }
        }
    }

    /** 화면 글자: 날짜 안과 "~" 앞은 줄바꿈 없는 공백이다 */
    private fun label(plain: String): String {
        val parts = plain.split(" ~ ")
        return parts.joinToString("$NO_BREAK_SPACE~ ") { it.replace(' ', NO_BREAK_SPACE) }
    }

    // 기간 표시

    @Test
    fun label_weekInSameMonth() {
        setScreen(StatisticsPeriod.Week(date(2026, 12, 7)))
        composeRule.onNodeWithText(label("12월 7일 ~ 13일")).assertExists()
    }

    @Test
    fun label_weekAcrossMonths() {
        setScreen(StatisticsPeriod.Week(date(2026, 11, 30)))
        composeRule.onNodeWithText(label("11월 30일 ~ 12월 6일")).assertExists()
    }

    @Test
    fun label_weekAcrossYears() {
        setScreen(StatisticsPeriod.Week(date(2026, 12, 28)))
        composeRule.onNodeWithText(label("2026년 12월 28일 ~ 2027년 1월 3일")).assertExists()
    }

    @Test
    fun label_weekOfPastYear_hasYear() {
        setScreen(StatisticsPeriod.Week(date(2025, 12, 1)))
        composeRule.onNodeWithText(label("2025년 12월 1일 ~ 7일")).assertExists()
    }

    @Test
    fun label_monthAndYear() {
        setScreen(StatisticsPeriod.Month(YearMonth.of(2026, 12)))
        composeRule.onNodeWithText("2026년 12월").assertExists()
    }

    @Test
    fun label_year() {
        setScreen(StatisticsPeriod.Year(2026))
        composeRule.onNodeWithText("2026년").assertExists()
    }

    @Test
    fun label_customRangeAndSingleDay() {
        setScreen(StatisticsPeriod.Custom(date(2026, 1, 1), date(2026, 3, 31)))
        composeRule.onNodeWithText(label("1월 1일 ~ 3월 31일")).assertExists()
    }

    @Test
    fun label_customSingleDay() {
        setScreen(StatisticsPeriod.Custom(date(2026, 12, 8), date(2026, 12, 8)))
        composeRule.onNodeWithText(label("12월 8일")).assertExists()
    }

    // 단위 버튼

    @Test
    fun unitButtons_selectedStateIsExposed() {
        setScreen(StatisticsPeriod.Month(YearMonth.of(2026, 12)))

        // 스크린리더는 선택된 버튼을 "선택됨"으로 읽는다
        composeRule.onNodeWithText("월").assertIsSelected()
        composeRule.onNodeWithText("주").assertIsNotSelected()
        composeRule.onNodeWithText("년").assertIsNotSelected()
        composeRule.onNodeWithText("기간").assertIsNotSelected()
    }

    @Test
    fun unitButtons_sendUnitSelected() {
        setScreen(StatisticsPeriod.Month(YearMonth.of(2026, 12)))

        composeRule.onNodeWithText("주").performClick()
        composeRule.onNodeWithText("기간").performClick()

        assertEquals(
            listOf(
                StatisticsIntent.UnitSelected(StatisticsUnit.WEEK),
                StatisticsIntent.UnitSelected(StatisticsUnit.CUSTOM)
            ),
            intents
        )
    }

    // 화살표

    @Test
    fun arrows_describeUnit() {
        setScreen(StatisticsPeriod.Week(date(2026, 11, 30)))

        composeRule.onNodeWithContentDescription("이전 주").assertIsEnabled()
        composeRule.onNodeWithContentDescription("다음 주").assertIsEnabled()
    }

    @Test
    fun arrows_year() {
        setScreen(StatisticsPeriod.Year(2025))

        composeRule.onNodeWithContentDescription("이전 해").assertExists()
        composeRule.onNodeWithContentDescription("다음 해").assertIsEnabled()
    }

    @Test
    fun nextArrow_disabledOnPeriodWithToday() {
        setScreen(StatisticsPeriod.Month(YearMonth.of(2026, 12)))

        composeRule.onNodeWithContentDescription("이전 달").assertIsEnabled()
        composeRule.onNodeWithContentDescription("다음 달").assertIsNotEnabled()
    }

    @Test
    fun custom_hidesArrows_andLabelReopensPicker() {
        setScreen(StatisticsPeriod.Custom(date(2026, 1, 1), date(2026, 3, 31)))

        composeRule.onNodeWithContentDescription("이전 달").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("다음 달").assertDoesNotExist()
        composeRule.onNodeWithText(label("1월 1일 ~ 3월 31일")).performClick()

        assertEquals(listOf(StatisticsIntent.PeriodLabelClicked), intents)
    }
}
