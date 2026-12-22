package com.namhs.cashnote.presentation.home

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 실행 취소로 되살린 거래가 화면 위에 가려지지 않는지 (#245).
 *
 * 목록은 맨 위에 보이는 항목의 key로 위치를 지켜, 그날의 마지막 거래를 지웠다 되살리면
 * 되살린 묶음이 화면 위로 밀린다. [revealRestored]가 그때만 그 날짜 머리글까지 스크롤하는지 본다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w400dp-h1200dp")
class HomeRestoreRevealTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val food = Category(1, "식비", TransactionType.EXPENSE, "food", 0xFFE57373)
    private val earlier = LocalDate.of(2026, 12, 4)
    private val today = LocalDate.of(2026, 12, 5)

    // 화면보다 길어 스크롤되는 이른 날짜 묶음
    private val earlierGroup = DailyTransactions(earlier, (10L..50L).map { item(it, earlier) })

    private var groups by mutableStateOf(emptyList<DailyTransactions>())
    private val listState = LazyListState()

    // 스크롤 애니메이션은 화면의 프레임 시계가 필요해 화면의 코루틴 범위에서 돌린다
    private lateinit var scope: CoroutineScope

    private fun reveal(date: LocalDate) {
        composeRule.runOnIdle {
            scope.launch { listState.revealRestored({ groups }, RESTORED_ID, date) }
        }
        composeRule.waitForIdle()
    }

    private fun item(id: Long, date: LocalDate) = TransactionWithCategory(
        transaction = Transaction(
            id = id,
            amount = 1_000 * id,
            type = TransactionType.EXPENSE,
            categoryId = food.id,
            memo = "메모$id",
            date = date,
            paymentMethod = PaymentMethod.CASH,
            createdAt = Instant.EPOCH
        ),
        category = food
    )

    private fun setScreen(initial: List<DailyTransactions>) {
        groups = initial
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
                    listState = listState
                )
            }
        }
        composeRule.waitForIdle()
    }

    private fun scrollTo(index: Int, offset: Int) {
        composeRule.runOnIdle { runBlocking { listState.scrollToItem(index, offset) } }
        composeRule.waitForIdle()
    }

    // 지웠다가 되살리고, 실행 취소 뒤 Route가 하는 것처럼 되살린 거래를 보이게 한다
    private fun deleteAndRestore(
        deleted: List<DailyTransactions>,
        restored: List<DailyTransactions>
    ) {
        groups = deleted
        composeRule.waitForIdle()
        groups = restored
        composeRule.waitForIdle()
        reveal(today)
    }

    @Test
    fun onlyRowOfTopDate_restored_scrollsBackToTop() {
        val full = listOf(DailyTransactions(today, listOf(item(RESTORED_ID, today))), earlierGroup)
        setScreen(full)

        deleteAndRestore(deleted = listOf(earlierGroup), restored = full)

        // 되살린 오늘 묶음의 머리글이 맨 위에 보인다
        assertEquals(0, listState.firstVisibleItemIndex)
    }

    @Test
    fun rowUnderStickyHeader_restored_scrollsToItsHeader() {
        val full = listOf(
            DailyTransactions(today, listOf(item(RESTORED_ID, today), item(2, today))),
            earlierGroup
        )
        setScreen(full)
        // 맨 위 거래(1번 줄)가 머리글 밑에 걸쳐 있게 조금 스크롤한다
        scrollTo(index = 1, offset = 20)

        deleteAndRestore(
            deleted = listOf(DailyTransactions(today, listOf(item(2, today))), earlierGroup),
            restored = full
        )

        assertEquals(0, listState.firstVisibleItemIndex)
    }

    @Test
    fun revealStartedBeforeListUpdates_stillScrollsBackToTop() {
        val full = listOf(DailyTransactions(today, listOf(item(RESTORED_ID, today))), earlierGroup)
        setScreen(full)
        groups = listOf(earlierGroup)
        composeRule.waitForIdle()

        // 실제 기기에서는 되살리기 신호가 목록 갱신보다 먼저 온다.
        // Route는 ViewModel의 StateFlow 값을 읽으므로, 이 값이 바뀌는 것만으로는 다시 확인하지 않는다
        var latest = groups
        composeRule.runOnIdle {
            scope.launch { listState.revealRestored({ latest }, RESTORED_ID, today) }
        }
        composeRule.waitForIdle()
        latest = full
        groups = full
        composeRule.waitForIdle()

        assertEquals(0, listState.firstVisibleItemIndex)
    }

    @Test
    fun rowUnderPinnedHeader_restored_scrollsToItsHeader() {
        val full = listOf(
            DailyTransactions(today, listOf(item(RESTORED_ID, today), item(2, today))),
            earlierGroup
        )
        setScreen(full)
        // 머리글(0번 줄)만큼 조금 넘겨, 위에 붙은 머리글이 맨 위 거래의 윗부분을 가리게 한다.
        // 에뮬레이터에서 재현된 상태다. 맨 위 항목은 여전히 머리글(0번)이다
        val headerHeight = listState.layoutInfo.visibleItemsInfo.first().size
        scrollTo(index = 0, offset = headerHeight / 2)
        assertEquals(0, listState.firstVisibleItemIndex)

        deleteAndRestore(
            deleted = listOf(DailyTransactions(today, listOf(item(2, today))), earlierGroup),
            restored = full
        )

        // 머리글이 다 보이는 맨 위로 돌아와 되살린 줄이 가려지지 않는다
        assertEquals(0, listState.firstVisibleItemIndex)
        assertEquals(0, listState.firstVisibleItemScrollOffset)
    }

    @Test
    fun visibleRestoredRow_doesNotScroll() {
        val full = listOf(
            DailyTransactions(today, listOf(item(RESTORED_ID, today), item(2, today))),
            earlierGroup
        )
        setScreen(full)
        // 맨 위에서, 오늘 거래 둘 중 첫 거래를 지웠다 되살린다. 머리글이 남아 있어 원래도 보인다
        deleteAndRestore(
            deleted = listOf(DailyTransactions(today, listOf(item(2, today))), earlierGroup),
            restored = full
        )

        // 처음부터 보이던 자리라 위치가 그대로다
        assertEquals(0, listState.firstVisibleItemIndex)
        assertEquals(0, listState.firstVisibleItemScrollOffset)
    }

    @Test
    fun restoredRowBelowTop_staysWhereUserScrolled() {
        val restoredInEarlier = DailyTransactions(
            earlier,
            (10L..20L).map { item(it, earlier) } + item(RESTORED_ID, earlier) +
                (21L..50L).map { item(it, earlier) }
        )
        val full = listOf(DailyTransactions(today, listOf(item(2, today))), restoredInEarlier)
        setScreen(full)
        // 되살릴 거래(이른 묶음 12번째, 줄 위치 15)가 화면 가운데쯤 오게 스크롤한다
        scrollTo(index = 8, offset = 0)

        val withoutRestored = restoredInEarlier.items - item(RESTORED_ID, earlier)
        groups = listOf(full[0], DailyTransactions(earlier, withoutRestored))
        composeRule.waitForIdle()
        groups = full
        composeRule.waitForIdle()
        reveal(earlier)

        // 화면 안에서 되살아났으므로 사용자가 보던 위치를 그대로 둔다
        assertEquals(8, listState.firstVisibleItemIndex)
    }

    private companion object {
        const val RESTORED_ID = 1L
    }
}
