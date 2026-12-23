package com.namhs.cashnote.presentation.settings

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.namhs.cashnote.domain.model.AppLockSettings
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 설정의 보안 묶음: 앱 잠금 스위치, 휴대폰 화면 잠금 안내, PIN 변경, 지문 항목 (#150) */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SettingsSecuritySectionTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val intents = mutableListOf<SettingsIntent>()

    private fun setScreen(state: SettingsUiState) {
        composeRule.setContent {
            CashNoteTheme { SettingsScreen(state = state, onIntent = { intents += it }) }
        }
    }

    @Test
    fun lockOff_showsSwitchOnly() {
        setScreen(SettingsUiState(isBiometricAvailable = true))

        composeRule.onNodeWithText("보안").assertExists()
        composeRule.onNodeWithText("앱 잠금").performScrollTo().assertIsOff().performClick()
        composeRule.onNodeWithText("PIN 변경").assertDoesNotExist()
        composeRule.onNodeWithText("지문으로 잠금 해제").assertDoesNotExist()
        composeRule.onNodeWithText("화면 잠금 설정").assertDoesNotExist()

        assertEquals(listOf<SettingsIntent>(SettingsIntent.AppLockToggled(true)), intents)
    }

    @Test
    fun noDeviceLock_disablesSwitchAndOffersSecuritySettings() {
        setScreen(SettingsUiState(isDeviceSecure = false))

        composeRule.onNodeWithText("앱 잠금").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithText("화면 잠금 설정").performScrollTo().performClick()

        assertEquals(listOf<SettingsIntent>(SettingsIntent.OpenSecuritySettingsClicked), intents)
    }

    @Test
    fun lockOn_showsChangePinAndBiometric() {
        setScreen(
            SettingsUiState(
                appLock = AppLockSettings(enabled = true, biometricEnabled = false),
                isBiometricAvailable = true
            )
        )

        composeRule.onNodeWithText("앱 잠금").performScrollTo().assertIsOn()
        composeRule.onNodeWithText("PIN 변경").performScrollTo().performClick()
        composeRule.onNodeWithText("지문으로 잠금 해제").performScrollTo().assertIsOff().performClick()

        assertEquals(
            listOf(SettingsIntent.ChangePinClicked, SettingsIntent.BiometricToggled(true)),
            intents
        )
    }

    @Test
    fun lockOn_withoutBiometric_hidesBiometric() {
        setScreen(SettingsUiState(appLock = AppLockSettings(enabled = true)))

        composeRule.onNodeWithText("PIN 변경").assertExists()
        composeRule.onNodeWithText("지문으로 잠금 해제").assertDoesNotExist()
    }

    @Test
    fun lockOn_withoutDeviceLock_canStillTurnOff() {
        setScreen(
            SettingsUiState(appLock = AppLockSettings(enabled = true), isDeviceSecure = false)
        )

        composeRule.onNodeWithText("화면 잠금 설정").assertDoesNotExist()
        composeRule.onNodeWithText("앱 잠금").performScrollTo().performClick()

        assertEquals(listOf<SettingsIntent>(SettingsIntent.AppLockToggled(false)), intents)
    }
}
