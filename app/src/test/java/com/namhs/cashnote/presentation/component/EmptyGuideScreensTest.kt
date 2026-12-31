package com.namhs.cashnote.presentation.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.namhs.cashnote.domain.model.StatisticsPeriod
import com.namhs.cashnote.presentation.cardpayment.CardPaymentListScreen
import com.namhs.cashnote.presentation.cardpayment.CardPaymentListUiState
import com.namhs.cashnote.presentation.pending.PendingPaymentListScreen
import com.namhs.cashnote.presentation.pending.PendingPaymentListUiState
import com.namhs.cashnote.presentation.recurring.RecurringListScreen
import com.namhs.cashnote.presentation.recurring.RecurringListUiState
import com.namhs.cashnote.presentation.statistics.StatisticsScreen
import com.namhs.cashnote.presentation.statistics.StatisticsUiState
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 홈이 아닌 빈 화면에도 그림 안내가 보이고, 좁으면 그림만 빠지는지 (#348) */
@RunWith(RobolectricTestRunner::class)
// 글자 높이를 실제 글꼴로 재야 그림이 들어갈 자리를 제대로 계산한다
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ko-rKR-w360dp-h740dp")
class EmptyGuideScreensTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun setScreen(content: @Composable () -> Unit) {
        composeRule.setContent { CashNoteTheme(content = content) }
    }

    private fun setRecurring() = setScreen {
        RecurringListScreen(state = RecurringListUiState(isLoading = false), onIntent = {})
    }

    private fun assertGuide(title: String) {
        composeRule.onNodeWithTag(EMPTY_ILLUSTRATION_TAG).assertIsDisplayed()
        composeRule.onNodeWithText(title).assertIsDisplayed()
    }

    @Test
    fun statistics_showsIllustration() {
        setScreen {
            StatisticsScreen(
                state = StatisticsUiState(
                    period = StatisticsPeriod.Month(YearMonth.of(2026, 12)),
                    today = LocalDate.of(2026, 12, 11),
                    isLoading = false
                ),
                onIntent = {}
            )
        }

        assertGuide("이 기간의 지출이 없습니다")
    }

    @Test
    fun pendingPayments_showsIllustration() {
        setScreen {
            PendingPaymentListScreen(
                state = PendingPaymentListUiState(isLoading = false),
                onIntent = {}
            )
        }

        assertGuide("금액을 입력할 결제가 없습니다")
    }

    @Test
    fun cardPayments_showsIllustration() {
        setScreen {
            CardPaymentListScreen(state = CardPaymentListUiState(isLoading = false), onIntent = {})
        }

        assertGuide("기록할 카드 결제가 없습니다")
    }

    @Test
    fun recurring_showsIllustrationAboveAddButton() {
        setRecurring()

        assertGuide("등록한 반복 거래가 없습니다")
        val guideBottom = composeRule.onNodeWithText(RECURRING_DESCRIPTION, substring = true)
            .getBoundsInRoot().bottom
        val buttonTop = composeRule.onNodeWithContentDescription("반복 거래 추가")
            .getBoundsInRoot().top
        assertTrue("안내 $guideBottom, 버튼 $buttonTop", guideBottom <= buttonTop)
    }

    @Test
    @Config(qualifiers = "ko-rKR-w640dp-h320dp-land")
    fun recurring_shortScreen_hidesIllustrationAndTextIsReachable() {
        setRecurring()

        composeRule.onNodeWithTag(EMPTY_ILLUSTRATION_TAG).assertDoesNotExist()
        composeRule.onNodeWithText(RECURRING_DESCRIPTION, substring = true)
            .performScrollTo()
            .assertIsDisplayed()
    }

    private companion object {
        const val RECURRING_DESCRIPTION = "월세·통신비·구독료처럼"
    }
}
