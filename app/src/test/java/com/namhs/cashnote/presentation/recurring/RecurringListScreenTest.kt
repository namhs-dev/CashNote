package com.namhs.cashnote.presentation.recurring

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.namhs.cashnote.domain.model.Category
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.domain.model.RecurringTransaction
import com.namhs.cashnote.domain.model.RecurringTransactionWithCategory
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.presentation.component.NO_BREAK_SPACE
import com.namhs.cashnote.presentation.component.withNoLineBreaks
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 반복 거래 목록의 표시와 스위치·줄 누르기를 확인한다 (#104) */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RecurringListScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val home = Category(4, "주거·통신", TransactionType.EXPENSE, "home", 0xFF9575CD)

    private val intents = mutableListOf<RecurringListIntent>()

    private fun item(id: Long, name: String, dayOfMonth: Int, enabled: Boolean) =
        RecurringTransactionWithCategory(
            recurring = RecurringTransaction(
                id = id,
                name = name,
                amount = 55_000,
                type = TransactionType.EXPENSE,
                categoryId = home.id,
                paymentMethod = PaymentMethod.BANK_TRANSFER,
                dayOfMonth = dayOfMonth,
                startDate = LocalDate.of(2026, 12, 1),
                enabled = enabled
            ),
            category = home
        )

    private fun setScreen(state: RecurringListUiState) {
        composeRule.setContent {
            CashNoteTheme {
                RecurringListScreen(state = state, onIntent = { intents += it })
            }
        }
    }

    private val twoItems = RecurringListUiState(
        isLoading = false,
        items = listOf(
            item(id = 1, name = "통신비", dayOfMonth = 5, enabled = true),
            item(id = 2, name = "인터넷", dayOfMonth = 31, enabled = false)
        )
    )

    private fun varying(id: Long, name: String, expectedAmount: Long) =
        item(id = id, name = name, dayOfMonth = 20, enabled = true).let {
            it.copy(recurring = it.recurring.copy(amountVaries = true, amount = expectedAmount))
        }

    @Test
    fun amountVaries_showsLabelInsteadOfAmount() {
        setScreen(
            RecurringListUiState(isLoading = false, items = listOf(varying(3, "가스비", 0)))
        )

        // 줄 전체가 한 노드로 합쳐지므로 스크린리더도 이름과 함께 "금액 변동"을 읽는다
        composeRule.onNodeWithText("금액 변동").assertExists()
        composeRule.onNodeWithText("가스비").assertExists()
        composeRule.onNodeWithText("-0원").assertDoesNotExist()
        composeRule.onNodeWithText("예상", substring = true).assertDoesNotExist()
    }

    @Test
    fun amountVaries_withExpectedAmount_showsIt() {
        setScreen(
            RecurringListUiState(isLoading = false, items = listOf(varying(3, "전기세", 52_000)))
        )

        composeRule.onNodeWithText("금액 변동").assertExists()
        composeRule.onNodeWithText("예상 52,000원").assertExists()
        composeRule.onNodeWithText("-52,000원").assertDoesNotExist()
    }

    @Test
    fun empty_showsGuide() {
        setScreen(RecurringListUiState(isLoading = false))

        composeRule.onNodeWithText("등록한 반복 거래가 없습니다").assertExists()
    }

    @Test
    fun loading_doesNotShowEmptyGuide() {
        setScreen(RecurringListUiState(isLoading = true))

        composeRule.onNodeWithText("등록한 반복 거래가 없습니다").assertDoesNotExist()
    }

    @Test
    fun row_showsNameDetailAndAmount() {
        setScreen(twoItems)

        composeRule.onNodeWithText("통신비").assertExists()
        composeRule.onNodeWithText(detail("매월 5일 · 주거·통신 · 계좌이체")).assertExists()
        composeRule.onNodeWithText(detail("매월 31일 · 주거·통신 · 계좌이체")).assertExists()
    }

    @Test
    fun rowDetail_breaksOnlyAfterSeparator() {
        setScreen(twoItems)

        // 줄 전체가 한 노드로 합쳐지므로 설명 Text 하나만 찾으려고 합치기 전 트리를 본다
        val text = composeRule
            .onNodeWithText(detail("매월 5일 · 주거·통신 · 계좌이체"), useUnmergedTree = true)
            .fetchSemanticsNode().config[SemanticsProperties.Text].single().text
        // 줄을 바꿀 수 있는 공백은 "·" 바로 뒤에만 있다
        assertEquals(
            listOf(text.indexOf("· ") + 1, text.lastIndexOf("· ") + 1),
            text.indices.filter { text[it] == ' ' }
        )
        // 한글은 음절 사이에서도 줄이 바뀌므로 결제수단 "계좌이체" 글자 사이도 막는다
        assertEquals("계좌이체".withNoLineBreaks(), text.substringAfterLast("· "))
    }

    /** 화면 문구: 조각(결제일·카테고리·결제수단) 안은 줄이 바뀌지 않고, "·" 뒤에서만 바뀐다 */
    private fun detail(plain: String): String =
        plain.split(" · ").joinToString("$NO_BREAK_SPACE· ") { it.withNoLineBreaks() }

    @Test
    fun switch_isNamedAndReflectsEnabled() {
        setScreen(twoItems)

        composeRule.onNodeWithContentDescription("통신비 자동 기록").assertIsOn()
        composeRule.onNodeWithContentDescription("인터넷 자동 기록").assertIsOff()
    }

    @Test
    fun switchClick_sendsEnabledChanged() {
        setScreen(twoItems)

        composeRule.onNodeWithContentDescription("인터넷 자동 기록").performClick()

        assertEquals(listOf(RecurringListIntent.EnabledChanged(2, true)), intents)
    }

    @Test
    fun rowClick_sendsItemClicked() {
        setScreen(twoItems)

        composeRule.onNodeWithText("통신비").performClick()

        assertEquals(listOf(RecurringListIntent.ItemClicked(1)), intents)
    }

    @Test
    fun fabClick_sendsAddClicked() {
        setScreen(twoItems)

        composeRule.onNodeWithContentDescription("반복 거래 추가").performClick()

        assertEquals(listOf(RecurringListIntent.AddClicked), intents)
    }

    // 입력 대기 진입 줄 (#187)

    @Test
    fun noPending_hidesEntry() {
        setScreen(twoItems)

        composeRule.onNodeWithText("입력 대기 중인 결제", substring = true).assertDoesNotExist()
    }

    @Test
    fun pendingEntry_showsCountAndSendsClick() {
        setScreen(twoItems.copy(pendingCount = 2))

        composeRule.onNodeWithText("입력 대기 중인 결제 2건").performClick()

        assertEquals(listOf(RecurringListIntent.PendingEntryClicked), intents)
    }
}
