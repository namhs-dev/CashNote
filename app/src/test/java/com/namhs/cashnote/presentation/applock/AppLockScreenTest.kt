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

/** 앱 잠금 화면의 표시와 키 누르기 (#150) */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppLockScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val intents = mutableListOf<AppLockIntent>()

    private fun setScreen(state: AppLockUiState) {
        composeRule.setContent {
            CashNoteTheme { AppLockScreen(state = state, onIntent = { intents += it }) }
        }
    }

    @Test
    fun showsAppNameAndPrompt() {
        setScreen(AppLockUiState(isLoaded = true, isLocked = true, enteredCount = 1))

        composeRule.onNodeWithText("포켓장부").assertExists()
        composeRule.onNodeWithText("PIN을 입력해 주세요").assertExists()
        composeRule.onNodeWithContentDescription("4자리 중 1자리 입력함").assertExists()
    }

    @Test
    fun wrongPin_showsRemainingAttempts() {
        setScreen(
            AppLockUiState(
                isLocked = true,
                message = AppLockPinMessage.Wrong(remainingAttempts = 3)
            )
        )

        composeRule.onNodeWithText("PIN이 틀렸습니다. 3번 더 틀리면 잠시 기다려야 합니다").assertExists()
    }

    @Test
    fun lockedOut_showsWaitAndDisablesKeys() {
        setScreen(AppLockUiState(isLocked = true, lockRemainingSeconds = 75))

        composeRule.onNodeWithText("여러 번 틀렸습니다. 1분 15초 뒤에 다시 입력해 주세요").assertExists()
        composeRule.onNodeWithText("1").performScrollTo().assertIsNotEnabled()
    }

    @Test
    fun keys_sendIntents() {
        setScreen(AppLockUiState(isLocked = true))

        composeRule.onNodeWithText("5").performScrollTo().performClick()
        composeRule.onNodeWithContentDescription("지우기").performScrollTo().performClick()

        assertEquals(
            listOf(AppLockIntent.DigitPressed('5'), AppLockIntent.DeletePressed),
            intents
        )
    }
}
