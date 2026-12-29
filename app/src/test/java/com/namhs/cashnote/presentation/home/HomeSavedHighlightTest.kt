package com.namhs.cashnote.presentation.home

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.namhs.cashnote.domain.model.Category
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.domain.model.TransactionWithCategory
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 방금 저장한 줄이 화면 안으로 들어오고, 강조가 잠깐 뒤 끝나는지 (#332) */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ko-rKR-w360dp-h740dp")
class HomeSavedHighlightTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val food = Category(1, "식비", TransactionType.EXPENSE, "food", 0xFFE57373)
    private val today = LocalDate.of(2026, 12, 20)
    private val earlier = LocalDate.of(2026, 12, 10)

    // 하루 내역이 화면보다 길다
    private val groups = listOf(
        DailyTransactions(today, (101L..120L).map { item(it, today) }),
        DailyTransactions(earlier, (201L..220L).map { item(it, earlier) })
    )
    private val listState = LazyListState()
    private val highlight = SavedHighlight()
    private lateinit var scope: CoroutineScope

    private fun item(id: Long, date: LocalDate) = TransactionWithCategory(
        Transaction(
            id = id,
            amount = 1_000,
            type = TransactionType.EXPENSE,
            categoryId = food.id,
            memo = "메모$id",
            date = date,
            paymentMethod = PaymentMethod.CASH,
            createdAt = Instant.EPOCH
        ),
        food
    )

    @Before
    fun setScreen() {
        composeRule.setContent {
            scope = rememberCoroutineScope()
            CashNoteTheme {
                HomeScreen(
                    state = HomeUiState(
                        month = YearMonth.from(today),
                        isLoading = false,
                        dailyGroups = groups
                    ),
                    onIntent = {},
                    listState = listState,
                    highlight = highlight
                )
            }
        }
        composeRule.waitForIdle()
    }

    private fun reveal(id: Long, date: LocalDate) {
        composeRule.runOnIdle { scope.launch { listState.revealSaved({ groups }, id, date) } }
        composeRule.waitForIdle()
    }

    // 날짜 머리글과 추가 버튼 자리에 가리지 않고 줄 전체가 보이는지
    private fun assertFullyVisible(id: Long) {
        composeRule.onNodeWithText("메모$id", substring = true).assertIsDisplayed()
        val info = listState.layoutInfo
        val row = info.visibleItemsInfo.single { it.key == id }
        val headerBottom = info.visibleItemsInfo
            .filter { it.key is LocalDate && it.offset <= 0 }
            .maxOfOrNull { it.offset + it.size } ?: 0
        assertTrue("위: ${row.offset} < $headerBottom", row.offset >= headerBottom)
        assertTrue(row.offset + row.size <= info.viewportEndOffset - info.afterContentPadding)
    }

    @Test
    fun visibleRow_doesNotScroll() {
        reveal(101, today)

        assertEquals(0, listState.firstVisibleItemIndex)
        assertEquals(0, listState.firstVisibleItemScrollOffset)
    }

    @Test
    fun rowsAnywhere_becomeFullyVisible() {
        // 같은 날의 아래쪽, 다른 날의 처음·가운데·마지막, 다시 위쪽
        listOf(112L, 105L, 201L, 210L, 220L, 118L, 101L).forEach { id ->
            reveal(id, if (id < 200) today else earlier)
            assertFullyVisible(id)
        }
    }

    @Test
    fun rowPartlyBehindHeaderOrButton_becomesFullyVisible() {
        for (offset in listOf(20, 60, 100, 140)) {
            composeRule.runOnIdle { runBlocking { listState.scrollToItem(4, offset) } }
            composeRule.waitForIdle()
            val ids = listState.layoutInfo.visibleItemsInfo.mapNotNull { it.key as? Long }
            for (id in listOf(ids.first(), ids.last())) {
                composeRule.runOnIdle { runBlocking { listState.scrollToItem(4, offset) } }
                reveal(id, today)
                assertFullyVisible(id)
            }
        }
    }

    @Test
    fun highlight_endsAndLatestWins() {
        composeRule.mainClock.autoAdvance = false
        composeRule.runOnUiThread { scope.launch { highlight.show(101) } }
        composeRule.mainClock.advanceTimeBy(300)
        assertEquals(101L, highlight.transactionId)

        // 사라지기 전에 다른 내역을 또 저장했다
        composeRule.runOnUiThread { scope.launch { highlight.show(102) } }
        composeRule.mainClock.advanceTimeBy(300)
        assertEquals(102L, highlight.transactionId)

        composeRule.mainClock.advanceTimeBy(2_000)
        assertNull(highlight.transactionId)
    }
}
