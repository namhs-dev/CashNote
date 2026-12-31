package com.namhs.cashnote.presentation.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import com.namhs.cashnote.domain.model.MonthlySummary
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 요약 카드 금액이 굴러가며 바뀐 뒤에도 스크린리더가 최종 금액을 한 번에 읽는지 (#224) */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class HomeSummaryRollingTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var summary by mutableStateOf(MonthlySummary(income = 3_000, expense = 1_000))

    private fun setScreen() {
        composeRule.setContent {
            CashNoteTheme {
                HomeScreen(
                    state = HomeUiState(
                        month = YearMonth.of(2026, 12),
                        isLoading = false,
                        summary = summary
                    ),
                    onIntent = {}
                )
            }
        }
    }

    @Test
    fun amountsChange_readAsFinalAmountsInOneLine() {
        setScreen()

        composeRule.runOnIdle { summary = MonthlySummary(income = 12_000, expense = 900) }
        composeRule.waitForIdle()

        // 라벨과 금액이 한 줄로 묶여 "수입, 12,000원"처럼 읽힌다
        composeRule.onNode(hasText("수입")).assertTextEquals("수입", "12,000원")
        composeRule.onNode(hasText("지출")).assertTextEquals("지출", "900원")
        composeRule.onNode(hasText("합계")).assertTextEquals("합계", "11,100원")
        // 이전 금액은 남지 않는다
        composeRule.onNodeWithText("3,000원").assertDoesNotExist()
    }

    @Test
    fun digitPieces_areHiddenFromScreenReader() {
        setScreen()

        composeRule.runOnIdle { summary = MonthlySummary(income = 4_000, expense = 1_000) }
        composeRule.waitForIdle()

        // 스크린리더가 보는 merged 트리에 글자 조각("4", "원" 등)이 따로 나오지 않는다.
        // unmerged 트리에는 조각이 남지만 부모의 clearAndSetSemantics가 읽지 않게 막는다
        assertEquals(
            0,
            composeRule.onAllNodesWithText("4").fetchSemanticsNodes().size
        )
        assertEquals(
            0,
            composeRule.onAllNodesWithText("원").fetchSemanticsNodes().size
        )
    }

    // 지출을 크게 보여 주는 카드라 지출부터 읽는다 (#328)
    @Test
    fun rows_areReadFromExpenseToBalance() {
        setScreen()

        val tops = listOf("지출", "수입", "합계", "예산 설정").map {
            composeRule.onNode(hasText(it)).fetchSemanticsNode().positionInRoot.y
        }

        assertEquals(tops.sorted(), tops)
    }

    @Test
    fun negativeBalance_keepsMinusSign() {
        summary = MonthlySummary(income = 1_000, expense = 3_000)
        setScreen()

        composeRule.onNode(hasText("지출")).assertTextEquals("지출", "3,000원")
        composeRule.onNode(hasText("합계")).assertTextEquals("합계", "-2,000원")
    }
}
