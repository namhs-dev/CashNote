package com.namhs.cashnote.presentation.home

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import com.namhs.cashnote.domain.model.Category
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.domain.model.TransactionWithCategory
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import java.time.Instant
import java.time.YearMonth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 달을 옮기면 누른 방향으로 목록이 밀리고, 새 달이 맨 위에서 시작하는지 (#331) */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ko-rKR-w360dp-h740dp")
class HomeMonthSlideTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val food = Category(1, "식비", TransactionType.EXPENSE, "food", 0xFFE57373)
    private val november = YearMonth.of(2026, 11)
    private val december = YearMonth.of(2026, 12)
    private val january = YearMonth.of(2027, 1)

    private var state by mutableStateOf(monthState(december))
    private lateinit var listState: LazyListState
    private lateinit var currentList: State<MonthList>
    private lateinit var scope: CoroutineScope

    // 화면보다 긴 한 달치 내역. 메모로 어느 달의 몇 번째인지 구분한다
    private fun monthState(month: YearMonth) = HomeUiState(
        month = month,
        isLoading = false,
        dailyGroups = listOf(20, 10).map { day ->
            val date = month.atDay(day)
            DailyTransactions(
                date,
                (1..15).map { index ->
                    TransactionWithCategory(
                        Transaction(
                            id = month.monthValue * 10_000L + day * 100 + index,
                            amount = 1_000,
                            type = TransactionType.EXPENSE,
                            categoryId = food.id,
                            memo = "${month.monthValue}월 $day-$index",
                            date = date,
                            paymentMethod = PaymentMethod.CASH,
                            createdAt = Instant.EPOCH
                        ),
                        food
                    )
                }
            )
        }
    )

    private fun setScreen() {
        composeRule.setContent {
            scope = rememberCoroutineScope()
            listState = rememberMonthListState(state.contentMonth)
            // Route처럼 화면에 그려진 달과 목록을 짝지어 둔다
            currentList = rememberUpdatedState(MonthList(state.contentMonth, listState))
            CashNoteTheme {
                HomeScreen(state = state, onIntent = {}, listState = listState)
            }
        }
        composeRule.waitForIdle()
    }

    /** [month]로 옮기고, 새 달이 들어오기 시작한 뒤 밀리는 도중에 멈춘다 */
    private fun moveAndPauseMidway(month: YearMonth) {
        composeRule.mainClock.autoAdvance = false
        state = monthState(month)
        composeRule.mainClock.advanceTimeUntil {
            composeRule.onAllNodesWithText("${month.monthValue}월 20일", substring = true)
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeRule.mainClock.advanceTimeBy(150)
    }

    private fun finishSlide() {
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()
    }

    private fun headerLeft(text: String) =
        composeRule.onNodeWithText(text).fetchSemanticsNode().positionInRoot.x

    @Test
    fun nextMonth_slidesToLeft() {
        setScreen()
        val restingLeft = headerLeft("12월 20일 (일)")

        moveAndPauseMidway(january)

        assertTrue(headerLeft("12월 20일 (일)") < restingLeft)
        assertTrue(headerLeft("1월 20일 (수)") > restingLeft)
        finishSlide()
        assertEquals(restingLeft, headerLeft("1월 20일 (수)"))
        composeRule.onNodeWithText("12월 20일 (일)").assertDoesNotExist()
    }

    @Test
    fun previousMonth_slidesToRight() {
        setScreen()
        val restingLeft = headerLeft("12월 20일 (일)")

        moveAndPauseMidway(november)

        assertTrue(headerLeft("12월 20일 (일)") > restingLeft)
        assertTrue(headerLeft("11월 20일 (금)") < restingLeft)
    }

    @Test
    fun waitingForTransactions_keepsPreviousMonthInPlace() {
        setScreen()
        val restingLeft = headerLeft("12월 20일 (일)")

        // 달 이름만 먼저 바뀌고 내역은 아직 오지 않았다
        state = state.copy(month = january)
        composeRule.waitForIdle()

        assertEquals(restingLeft, headerLeft("12월 20일 (일)"))
    }

    @Test
    fun movingQuicklyBackAndForth_endsAtLastMonth() {
        setScreen()

        listOf(january, december, november, december, january).forEach(::moveAndPauseMidway)
        finishSlide()

        composeRule.onNodeWithText("1월 20-1", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("12월 20일 (일)").assertDoesNotExist()
        composeRule.onNodeWithText("11월 20일 (금)").assertDoesNotExist()
    }

    @Test
    fun newMonth_startsAtTop() {
        setScreen()
        composeRule.runOnIdle { runBlocking { listState.scrollToItem(10) } }

        state = monthState(january)
        composeRule.waitForIdle()

        assertEquals(0, listState.firstVisibleItemIndex)
        composeRule.onNodeWithText("1월 20-1", substring = true).assertIsDisplayed()
    }

    // 취소 안내를 누르면 달을 옮기고 곧바로 그 날짜로 스크롤한다. 이전 달 목록을 스크롤하면 안 된다 (#130)
    @Test
    fun awaitMonthList_waitsForMovedMonth() {
        setScreen()
        val before = listState
        var found: LazyListState? = null

        composeRule.runOnIdle {
            scope.launch {
                found = awaitMonthList(january, index = 16) { currentList.value }
                found?.scrollToItem(16)
            }
            state = monthState(january)
        }
        composeRule.waitForIdle()

        assertEquals(listState, found)
        assertTrue(before !== found)
        assertEquals(16, listState.firstVisibleItemIndex)
    }
}
