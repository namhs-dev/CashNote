package com.namhs.cashnote.presentation.home

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import com.namhs.cashnote.store.StoreSampleData
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 가로 화면에서 요약 카드와 내역이 나란히 보이고, 세로 화면에서는 위아래로 놓이는지 (#344) */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ko-rKR-w740dp-h280dp-land")
class HomeLandscapeTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun setScreen(state: HomeUiState) {
        composeRule.setContent {
            CashNoteTheme {
                HomeScreen(state = state, onIntent = {})
            }
        }
    }

    private fun boundsOf(text: String) = composeRule.onNodeWithText(text).getBoundsInRoot()

    @Test
    fun landscape_showsListBesideSummaryCard() {
        setScreen(StoreSampleData.home)

        composeRule.onNodeWithText("합계").assertIsDisplayed()
        composeRule.onNodeWithText(FIRST_DATE).assertIsDisplayed()
        assertTrue(boundsOf(FIRST_DATE).left >= boundsOf("합계").right)
    }

    @Test
    fun landscape_showsEmptyGuide() {
        setScreen(StoreSampleData.home.copy(dailyGroups = emptyList()))

        composeRule.onNodeWithText("11월 첫 기록을 남겨 보세요").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "ko-rKR-w360dp-h620dp-port")
    fun portrait_showsListBelowSummaryCard() {
        setScreen(StoreSampleData.home)

        composeRule.onNodeWithText(FIRST_DATE).assertIsDisplayed()
        assertTrue(boundsOf(FIRST_DATE).top >= boundsOf("합계").bottom)
    }

    private companion object {
        const val FIRST_DATE = "11월 17일 (화)"
    }
}
