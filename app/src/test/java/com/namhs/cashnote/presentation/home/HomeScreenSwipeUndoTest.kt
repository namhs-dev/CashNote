package com.namhs.cashnote.presentation.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import com.namhs.cashnote.domain.model.Category
import com.namhs.cashnote.domain.model.InstallmentRound
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.domain.model.TransactionWithCategory
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 밀어서 삭제한 거래를 실행 취소했을 때 다시 삭제되지 않는지 (#229) */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w400dp-h1200dp")
class HomeScreenSwipeUndoTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val food = Category(1, "식비", TransactionType.EXPENSE, "food", 0xFFE57373)
    private val day = LocalDate.of(2026, 12, 5)
    private val allItems = listOf(item(1, "아침"), item(2, "점심"), item(3, "저녁"))

    private var items by mutableStateOf(allItems)
    private val deletedIds = mutableListOf<Long>()

    private fun item(id: Long, memo: String) = TransactionWithCategory(
        transaction = Transaction(
            id = id,
            amount = 1_000 * id,
            type = TransactionType.EXPENSE,
            categoryId = food.id,
            memo = memo,
            date = day,
            paymentMethod = PaymentMethod.CASH,
            createdAt = Instant.EPOCH
        ),
        category = food
    )

    // ViewModel 대신 삭제 요청이 오면 목록에서 바로 뺀다
    private fun onIntent(intent: HomeIntent) {
        if (intent is HomeIntent.DeleteRequested) {
            deletedIds += intent.transactionId
            items = items.filter { it.transaction.id != intent.transactionId }
        }
    }

    @Test
    fun undoAfterSwipeDelete_restoresRowWithoutDeletingAgain() {
        composeRule.setContent {
            CashNoteTheme {
                HomeScreen(
                    state = HomeUiState(
                        month = YearMonth.from(day),
                        isLoading = false,
                        dailyGroups = listOf(DailyTransactions(day, items))
                    ),
                    onIntent = ::onIntent
                )
            }
        }
        val row = composeRule.onNodeWithText("점심", substring = true)
        val before = row.getBoundsInRoot()

        row.performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        row.assertDoesNotExist()
        assertEquals(listOf(2L), deletedIds)

        // 실행 취소: 같은 id의 거래가 다시 들어온다
        composeRule.runOnIdle { items = allItems }
        composeRule.waitForIdle()

        assertEquals(listOf(2L), deletedIds)
        assertEquals(before, row.getBoundsInRoot())
    }

    // 할부 회차 (#307)

    private val round = item(9, "노트북").let {
        it.copy(
            transaction = it.transaction.copy(
                paymentMethod = PaymentMethod.CARD,
                installment = InstallmentRound(installmentId = 1, round = 2, months = 3)
            )
        )
    }

    @Test
    fun swipeInstallment_asksOnceAndRowReturns() {
        val intents = mutableListOf<HomeIntent>()
        var target by mutableStateOf<InstallmentToDelete?>(null)
        composeRule.setContent {
            CashNoteTheme {
                HomeScreen(
                    state = HomeUiState(
                        month = YearMonth.from(day),
                        isLoading = false,
                        dailyGroups = listOf(DailyTransactions(day, listOf(round))),
                        installmentToDelete = target
                    ),
                    onIntent = {
                        intents += it
                        target = if (it is HomeIntent.DeleteRequested) {
                            InstallmentToDelete(round.transaction, hasPastRounds = true)
                        } else {
                            null
                        }
                    }
                )
            }
        }
        // 화면에는 "할부 2/3회"이고, 스크린리더는 분수로 읽지 않는 문구를 쓴다
        val row = composeRule.onNodeWithContentDescription("카드 · 할부 3회 중 2회차 · 노트북")
        val before = row.getBoundsInRoot()

        row.performTouchInput { swipeLeft() }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("3회차까지 모든 회차가 함께 삭제됩니다. 지난달 내역도 포함됩니다")
            .assertExists()
        composeRule.onNodeWithText("취소").performClick()
        composeRule.waitForIdle()

        assertEquals(
            listOf(HomeIntent.DeleteRequested(9), HomeIntent.InstallmentDeleteDismissed),
            intents
        )
        assertEquals(before, row.getBoundsInRoot())
    }
}
