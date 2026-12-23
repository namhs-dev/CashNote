package com.namhs.cashnote.presentation.quickrecord

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 빠른 기록 방법 화면이 알림창 지출 요약의 [기록하기]와 켜는 곳을 안내하는지 (#267).
 * 줄바꿈용 보이지 않는 문자가 들어가도 원래 문장으로 찾을 수 있어야 한다
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class QuickRecordScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun showsStatusBarItemWithRecordButtonAndWhereToTurnOn() {
        composeRule.setContent {
            CashNoteTheme {
                QuickRecordScreen(
                    state = QuickRecordUiState(
                        isWidgetPinSupported = true,
                        isTileRequestSupported = true
                    ),
                    onIntent = {}
                )
            }
        }

        composeRule.onNodeWithText("알림창 지출 요약").assertExists()
        composeRule.onNodeWithText(
            "알림창에서 이번 달 지출을 보고 \"기록하기\"로 입력 화면을 바로 엽니다"
        ).assertExists()
        composeRule.onNodeWithText("설정 > 알림 > 알림창에 표시에서 켜세요").assertExists()
    }
}
