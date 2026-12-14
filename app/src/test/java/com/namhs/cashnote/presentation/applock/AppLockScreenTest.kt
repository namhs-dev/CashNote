package com.namhs.cashnote.presentation.applock

import androidx.compose.ui.test.assertIsEnabled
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

    @Test
    fun biometricButton_shownOnlyWhenEnabledAndAvailable() {
        setScreen(
            AppLockUiState(isLocked = true, isBiometricEnabled = true, isBiometricAvailable = false)
        )

        composeRule.onNodeWithContentDescription("지문으로 잠금 해제").assertDoesNotExist()
    }

    @Test
    fun biometricAndForgotPin_sendIntents() {
        setScreen(
            AppLockUiState(isLocked = true, isBiometricEnabled = true, isBiometricAvailable = true)
        )

        composeRule.onNodeWithContentDescription("지문으로 잠금 해제").performScrollTo().performClick()
        composeRule.onNodeWithText("PIN을 잊으셨나요?").performScrollTo().performClick()

        assertEquals(
            listOf(AppLockIntent.BiometricClicked, AppLockIntent.ForgotPinClicked),
            intents
        )
    }

    @Test
    fun newPin_showsPromptWithoutForgotPin() {
        setScreen(
            AppLockUiState(
                isLocked = true,
                step = AppLockStep.NEW_PIN,
                isBiometricEnabled = true,
                isBiometricAvailable = true,
                // 본인 확인을 마쳤으면 틀린 횟수 대기를 보여 주지 않는다
                lockRemainingSeconds = 30
            )
        )

        composeRule.onNodeWithText("새 PIN 4자리를 입력해 주세요").assertExists()
        composeRule.onNodeWithText("PIN을 잊으셨나요?").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("지문으로 잠금 해제").assertDoesNotExist()
        composeRule.onNodeWithText("1").performScrollTo().assertIsEnabled()
    }

    @Test
    fun deviceLockRequiredDialog_opensSettings() {
        setScreen(AppLockUiState(isLocked = true, isDeviceLockRequiredDialogVisible = true))

        composeRule.onNodeWithText("휴대폰 화면 잠금이 필요합니다").assertExists()
        composeRule.onNodeWithText("보안 설정 열기").performClick()

        assertEquals(listOf<AppLockIntent>(AppLockIntent.OpenSecuritySettingsClicked), intents)
    }
}
