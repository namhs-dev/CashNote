package com.namhs.cashnote.presentation.applock

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** PIN 입력 화면의 제목·안내·오류·대기 표시와 키 누르기 (#150) */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppLockPinScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val intents = mutableListOf<AppLockPinIntent>()

    private fun setScreen(state: AppLockPinUiState) {
        composeRule.setContent {
            CashNoteTheme { AppLockPinScreen(state = state, onIntent = { intents += it }) }
        }
    }

    @Test
    fun change_showsTitleAndCurrentPrompt() {
        setScreen(AppLockPinUiState(mode = AppLockPinMode.CHANGE, step = AppLockPinStep.CURRENT))

        composeRule.onNodeWithText("PIN 변경").assertExists()
        composeRule.onNodeWithText("현재 PIN을 입력해 주세요").assertExists()
        composeRule.onNodeWithContentDescription("4자리 중 0자리 입력함").assertExists()
    }

    @Test
    fun confirmStep_showsConfirmPrompt() {
        setScreen(AppLockPinUiState(step = AppLockPinStep.CONFIRM, enteredCount = 3))

        composeRule.onNodeWithText("앱 잠금 켜기").assertExists()
        composeRule.onNodeWithText("한 번 더 입력해 주세요").assertExists()
        composeRule.onNodeWithContentDescription("4자리 중 3자리 입력함").assertExists()
    }

    @Test
    fun wrongPin_showsRemainingAttempts() {
        setScreen(
            AppLockPinUiState(
                mode = AppLockPinMode.DISABLE,
                step = AppLockPinStep.CURRENT,
                message = AppLockPinMessage.Wrong(remainingAttempts = 2)
            )
        )

        composeRule.onNodeWithText("PIN이 틀렸습니다. 2번 더 틀리면 잠시 기다려야 합니다").assertExists()
    }

    @Test
    fun mismatch_showsMessage() {
        setScreen(AppLockPinUiState(message = AppLockPinMessage.Mismatch))

        composeRule.onNodeWithText("PIN이 일치하지 않습니다. 처음부터 다시 입력해 주세요").assertExists()
    }

    @Test
    fun lockedOut_showsWaitAndDisablesKeys() {
        setScreen(
            AppLockPinUiState(
                mode = AppLockPinMode.DISABLE,
                step = AppLockPinStep.CURRENT,
                lockRemainingSeconds = 270
            )
        )

        composeRule.onNodeWithText("여러 번 틀렸습니다. 4분 30초 뒤에 다시 입력해 주세요").assertExists()
        composeRule.onNodeWithText("7").assertIsNotEnabled()
    }

    @Test
    fun lockedOut_underOneMinute_showsSecondsOnly() {
        setScreen(AppLockPinUiState(step = AppLockPinStep.CURRENT, lockRemainingSeconds = 30))

        composeRule.onNodeWithText("여러 번 틀렸습니다. 30초 뒤에 다시 입력해 주세요").assertExists()
    }

    @Test
    fun keysAndBack_sendIntents() {
        setScreen(AppLockPinUiState())

        composeRule.onNodeWithText("7").performClick()
        // 테스트 화면은 작아서 마지막 줄 키가 스크롤 아래에 있다
        composeRule.onNodeWithContentDescription("지우기").performScrollTo().performClick()
        composeRule.onNodeWithContentDescription("뒤로 가기").performClick()

        assertEquals(
            listOf(
                AppLockPinIntent.DigitPressed('7'),
                AppLockPinIntent.DeletePressed,
                AppLockPinIntent.BackClicked
            ),
            intents
        )
    }
}
