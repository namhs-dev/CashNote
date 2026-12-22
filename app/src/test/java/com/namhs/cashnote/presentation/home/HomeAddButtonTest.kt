package com.namhs.cashnote.presentation.home

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.width
import com.namhs.cashnote.domain.model.Category
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.domain.model.TransactionWithCategory
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 홈 추가 버튼이 목록 맨 위에서만 글자와 함께 펼쳐지는지 (#225) */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HomeAddButtonTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val food = Category(1, "식비", TransactionType.EXPENSE, "food", 0xFFE57373)
    private val day = LocalDate.of(2026, 12, 5)
    private val listState = LazyListState()
    private var groups by mutableStateOf(listOf(DailyTransactions(day, (1L..30L).map(::item))))

    private fun item(id: Long) = TransactionWithCategory(
        transaction = Transaction(
            id = id,
            amount = 1_000 * id,
            type = TransactionType.EXPENSE,
            categoryId = food.id,
            memo = "메모 $id",
            date = day,
            paymentMethod = PaymentMethod.CASH,
            createdAt = Instant.EPOCH
        ),
        category = food
    )

    private fun setScreen() {
        composeRule.setContent {
            CashNoteTheme {
                HomeScreen(
                    state = HomeUiState(
                        month = YearMonth.from(day),
                        isLoading = false,
                        dailyGroups = groups
                    ),
                    onIntent = {},
                    listState = listState
                )
            }
        }
    }

    private fun buttonWidth(): Dp {
        composeRule.waitForIdle()
        return composeRule.onNodeWithContentDescription("내역 추가").getBoundsInRoot().width
    }

    private fun scrollTo(index: Int) {
        composeRule.runOnIdle { runBlocking { listState.scrollToItem(index) } }
    }

    @Test
    fun scrollDown_collapsesButton_andScrollUp_expandsAgain() {
        setScreen()
        val expanded = buttonWidth()

        scrollTo(10)
        val collapsed = buttonWidth()
        assertTrue("접히면 폭이 줄어야 한다: $expanded → $collapsed", collapsed < expanded)

        scrollTo(0)
        assertEquals(expanded, buttonWidth())
    }

    @Test
    fun emptyMonth_expandsButton_evenIfListWasScrolled() {
        setScreen()
        val expanded = buttonWidth()
        scrollTo(10)

        composeRule.runOnIdle { groups = emptyList() }

        assertEquals(expanded, buttonWidth())
    }

    @Test
    fun button_isReadOnce_whenExpandedAndCollapsed() {
        setScreen()
        assertReadOnce()

        scrollTo(10)
        assertReadOnce()
    }

    // 아이콘 설명으로 한 번만 읽히고, 펼쳤을 때 보이는 글자는 따로 읽히지 않는다
    private fun assertReadOnce() {
        composeRule.waitForIdle()
        assertEquals(
            1,
            composeRule.onAllNodesWithContentDescription("내역 추가").fetchSemanticsNodes().size
        )
        assertEquals(0, composeRule.onAllNodesWithText("내역 추가").fetchSemanticsNodes().size)
    }
}
