package com.namhs.cashnote.presentation.transaction

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.namhs.cashnote.domain.model.InstallmentCalculator
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import java.math.BigDecimal
import java.time.LocalDate
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 할부 입력의 표시와 스크린리더 문구 (#307) */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ko-rKR-w360dp-h2000dp")
class InstallmentFieldsTest {
    @get:Rule
    val composeRule = createComposeRule()

    // 날짜에 연도를 붙이는 기준이 올해라서 실행하는 해를 쓴다
    private val year = LocalDate.now().year

    private fun setFields(
        months: Int,
        hasInterest: Boolean = true,
        errors: Set<Int> = emptySet(),
        amounts: List<String> = InstallmentCalculator
            .payments(1_000_000, months, BigDecimal("15"))
            .map { it.amount.toString() }
    ) {
        composeRule.setContent {
            CashNoteTheme {
                InstallmentFields(
                    state = TransactionEditUiState(
                        amountInput = "1000000",
                        date = LocalDate.of(year, 12, 25),
                        installment = InstallmentInput(
                            isSelected = true,
                            monthsInput = months.toString(),
                            hasInterest = hasInterest,
                            interestRateInput = "15",
                            roundAmountInputs = amounts,
                            roundAmountErrors = errors
                        )
                    ),
                    onIntent = {}
                )
            }
        }
    }

    @Test
    fun withInterest_describesRounds() {
        setFields(months = 3)

        composeRule.onNodeWithContentDescription("1회차, 12월 25일, 345,834원").assertExists()
        // 올해가 아니면 연도를 붙인다
        composeRule.onNodeWithContentDescription("2회차, ${year + 1}년 1월 25일, 341,666원")
            .assertExists()
        composeRule.onNodeWithText("모두 보기").assertDoesNotExist()
    }

    @Test
    fun withInterest_showsTotalAboveRounds() {
        setFields(months = 7)

        // 스크린리더가 이름과 금액을 함께 읽는다
        val total = composeRule.onNode(hasText("총 납부 금액") and hasText("원", substring = true))
        val title = composeRule.onNodeWithText("회차별 예상 금액")
        assertTrue(
            total.getUnclippedBoundsInRoot().bottom < title.getUnclippedBoundsInRoot().top
        )
    }

    @Test
    fun withInterest_showsTotalAndInterest() {
        setFields(months = 3)

        assertTotalBox(total = "1,024,999원", interest = "24,999원")
    }

    @Test
    fun totalBelowPrincipal_hidesInterestAmount() {
        setFields(months = 3, amounts = listOf("300000", "300000", "300000"))

        assertTotalBox(total = "900,000원", interest = "계산할 수 없음")
    }

    @Test
    fun emptyRound_keepsBoxWithoutAmounts() {
        setFields(months = 3, amounts = listOf("", "341666", "337499"))

        assertTotalBox(total = "계산할 수 없음", interest = "계산할 수 없음")
    }

    @Test
    fun choices_exposeSelection() {
        setFields(months = 3)

        composeRule.onNodeWithText("할부").assertIsSelected()
        composeRule.onNodeWithText("일시불").assertIsNotSelected()
        composeRule.onNodeWithText("유이자").assertIsSelected()
        composeRule.onNodeWithText("무이자").assertIsNotSelected()
    }

    @Test
    fun interestFree_showsOneLineSummary() {
        setFields(months = 3, hasInterest = false)

        composeRule.onNodeWithText("1회 333,334원, 2회부터 333,333원씩").assertExists()
        rounds().assertCountEquals(0)
    }

    @Test
    fun manyRounds_collapseUntilShowAll() {
        setFields(months = 7)
        rounds().assertCountEquals(3)

        composeRule.onNodeWithText("모두 보기").performClick()

        rounds().assertCountEquals(7)
        composeRule.onNodeWithText("모두 보기").assertDoesNotExist()
    }

    @Test
    fun errorInCollapsedRound_showsAllRounds() {
        setFields(months = 12, errors = setOf(10))

        rounds().assertCountEquals(12)
        composeRule.onNodeWithText("0보다 큰 금액을 입력해 주세요").assertExists()
    }

    private fun assertTotalBox(total: String, interest: String) {
        composeRule.onNode(hasText("총 납부 금액") and hasText(total)).assertExists()
        composeRule.onNode(hasText("이자") and hasText(interest)).assertExists()
    }

    private fun rounds() = composeRule.onAllNodesWithContentDescription("회차, ", substring = true)
}
