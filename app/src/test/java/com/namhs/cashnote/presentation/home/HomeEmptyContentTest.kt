package com.namhs.cashnote.presentation.home

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.namhs.cashnote.presentation.component.EMPTY_ILLUSTRATION_TAG
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import java.time.YearMonth
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 내역이 없는 달의 안내가 좁은 화면에서도 보이고 내역 추가 버튼과 겹치지 않는지 (#330) */
@RunWith(RobolectricTestRunner::class)
// 글자 높이를 실제 글꼴로 재야 그림이 들어갈 자리를 제대로 계산한다
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "ko-rKR-w360dp-h620dp")
class HomeEmptyContentTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun setScreen() {
        composeRule.setContent {
            CashNoteTheme {
                HomeScreen(
                    state = HomeUiState(month = YearMonth.of(2026, 11), isLoading = false),
                    onIntent = {}
                )
            }
        }
    }

    private val description = "아래 내역 추가를 누르고\n금액과 카테고리만 넣으면 끝나요"

    @Test
    fun titleShowsSelectedMonth_andGuideStaysAboveAddButton() {
        setScreen()

        composeRule.onNodeWithTag(EMPTY_ILLUSTRATION_TAG).assertIsDisplayed()
        composeRule.onNodeWithText("11월 첫 기록을 남겨 보세요").assertIsDisplayed()
        val guideBottom = composeRule.onNodeWithText(description).getBoundsInRoot().bottom
        val buttonTop =
            composeRule.onNodeWithContentDescription("내역 추가").getBoundsInRoot().top
        assertTrue("안내 $guideBottom, 버튼 $buttonTop", guideBottom <= buttonTop)
    }

    @Test
    @Config(qualifiers = "ko-rKR-w360dp-h440dp")
    fun shortScreen_hidesIllustrationAndTextIsReachable() {
        setScreen()

        composeRule.onNodeWithTag(EMPTY_ILLUSTRATION_TAG).assertDoesNotExist()
        composeRule.onNodeWithText(description).performScrollTo().assertIsDisplayed()
    }
}
