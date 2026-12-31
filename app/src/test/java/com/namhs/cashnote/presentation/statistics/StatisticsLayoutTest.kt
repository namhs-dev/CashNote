package com.namhs.cashnote.presentation.statistics

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.namhs.cashnote.domain.model.Category
import com.namhs.cashnote.domain.model.CategoryExpense
import com.namhs.cashnote.domain.model.StatisticsPeriod
import com.namhs.cashnote.domain.model.TransactionType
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

/** 통계가 가로 화면과 큰 글씨에서 잘리거나 겹치지 않는지 (#365) */
@RunWith(RobolectricTestRunner::class)
// 글자 폭을 실제 글꼴로 재야 고리 안에 들어가는지 볼 수 있다
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ko-rKR-w740dp-h280dp-land")
class StatisticsLayoutTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val food = Category(1, "식비", TransactionType.EXPENSE, "food", 0xFFFF8A65)

    private fun setScreen(amount: Long? = 12_345_678, fontScale: Float = 1f) {
        val expenses = listOfNotNull(
            amount?.let { CategoryExpense(food, amount = it, ratio = 1f, percent = 100) }
        )
        composeRule.setContent {
            val density = Density(LocalDensity.current.density, fontScale)
            CompositionLocalProvider(LocalDensity provides density) {
                CashNoteTheme {
                    StatisticsScreen(
                        state = StatisticsUiState(
                            period = StatisticsPeriod.Month(YearMonth.of(2026, 12)),
                            today = LocalDate.of(2026, 12, 31),
                            isLoading = false,
                            expenses = expenses
                        ),
                        onIntent = {}
                    )
                }
            }
        }
    }

    // 가운데 내용이 쓸 수 있는 폭을 다 채우면 금액 끝이 잘린 것이다
    private fun assertTotalFits(strokeWidth: Dp) {
        val available = donut().getUnclippedBoundsInRoot().width - (strokeWidth + 12.dp) * 2
        val total = composeRule.onNode(hasText("총 지출")).getUnclippedBoundsInRoot()
        assertTrue("금액 ${total.width}, 쓸 수 있는 폭 $available", total.width < available - 1.dp)
        assertTrue("높이 ${total.height}, 쓸 수 있는 폭 $available", total.height < available)
    }

    private fun donut() = composeRule.onNodeWithContentDescription("카테고리별 지출 차트")

    @Test
    fun landscape_showsWholeDonutBesideList() {
        setScreen()

        val donut = donut().getUnclippedBoundsInRoot()
        val list = composeRule.onNodeWithText("식비").assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        assertTrue("도넛 $donut", donut.top >= 0.dp && donut.bottom <= 280.dp)
        assertTrue("도넛 $donut, 목록 $list", donut.right <= list.left)
    }

    @Test
    fun landscape_showsEmptyGuideAndUnits() {
        setScreen(amount = null)

        composeRule.onNodeWithText("이 기간의 지출이 없습니다").assertIsDisplayed()
        composeRule.onNodeWithText("기간").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ko-rKR-w360dp-h740dp-port")
    fun portrait_showsListBelowDonut() {
        setScreen()

        val donut = donut().getUnclippedBoundsInRoot()
        val list = composeRule.onNodeWithText("식비").getUnclippedBoundsInRoot()
        assertTrue("도넛 $donut, 목록 $list", donut.bottom <= list.top)
    }

    @Test
    @Config(qualifiers = "ko-rKR-w360dp-h740dp-port")
    fun largeFont_totalFitsInsideRing() {
        setScreen(fontScale = 2f)
        assertTotalFits(strokeWidth = 32.dp)
    }

    @Test
    @Config(qualifiers = "ko-rKR-w320dp-h617dp-port")
    fun largeFont_smallScreen_totalFitsInsideRing() {
        setScreen(fontScale = 2f)
        assertTotalFits(strokeWidth = 32.dp)
    }

    @Test
    fun largeFont_landscape_totalFitsInsideRing() {
        setScreen(fontScale = 2f)
        assertTotalFits(strokeWidth = 24.dp)
    }
}
