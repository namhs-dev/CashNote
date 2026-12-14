package com.namhs.cashnote.presentation.pending

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.namhs.cashnote.domain.model.Category
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.domain.model.PendingRecurringPayment
import com.namhs.cashnote.domain.model.PendingRecurringPaymentWithCategory
import com.namhs.cashnote.domain.model.RecurringTransaction
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 금액 입력 대기 목록의 표시와 줄·건너뛰기 누르기 (#187) */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PendingPaymentListScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val home = Category(4, "주거·통신", TransactionType.EXPENSE, "home", 0xFF9575CD)

    private val intents = mutableListOf<PendingPaymentListIntent>()

    private val nov20 = LocalDate.of(2026, 11, 20)
    private val dec10 = LocalDate.of(2026, 12, 10)

    private fun pending(id: Long, name: String, expected: Long, dueDate: LocalDate) =
        PendingRecurringPaymentWithCategory(
            payment = PendingRecurringPayment(
                recurring = RecurringTransaction(
                    id = id,
                    name = name,
                    amount = expected,
                    type = TransactionType.EXPENSE,
                    categoryId = home.id,
                    paymentMethod = PaymentMethod.BANK_TRANSFER,
                    dayOfMonth = dueDate.dayOfMonth,
                    startDate = LocalDate.of(2026, 10, 1),
                    amountVaries = true
                ),
                dueDate = dueDate
            ),
            category = home
        )

    private val twoItems = PendingPaymentListUiState(
        isLoading = false,
        items = listOf(
            pending(1, "가스비", 52_000, nov20),
            pending(2, "전기세", 0, dec10)
        )
    )

    private fun setScreen(state: PendingPaymentListUiState) {
        composeRule.setContent {
            CashNoteTheme {
                PendingPaymentListScreen(state = state, onIntent = { intents += it })
            }
        }
    }

    @Test
    fun rows_showDueDateAndExpectedAmountOnlyWhenSet() {
        setScreen(twoItems)

        composeRule.onNodeWithText("11월 20일 결제 · 예상 52,000원").assertExists()
        // 예상 금액이 0이면 결제일만 보인다
        composeRule.onNodeWithText("12월 10일 결제").assertExists()
    }

    @Test
    fun rowClick_sendsItemClicked() {
        setScreen(twoItems)

        composeRule.onNodeWithText("가스비").performClick()

        assertEquals(listOf(PendingPaymentListIntent.ItemClicked(1, nov20)), intents)
    }

    @Test
    fun skipClick_isNamedAndSendsSkipClicked() {
        setScreen(twoItems)

        composeRule.onNodeWithContentDescription("전기세 12월 10일 결제 건너뛰기").performClick()

        assertEquals(listOf(PendingPaymentListIntent.SkipClicked(2, dec10)), intents)
    }

    @Test
    fun empty_showsGuide() {
        setScreen(PendingPaymentListUiState(isLoading = false))

        composeRule.onNodeWithText("금액을 입력할 결제가 없습니다").assertExists()
    }
}
