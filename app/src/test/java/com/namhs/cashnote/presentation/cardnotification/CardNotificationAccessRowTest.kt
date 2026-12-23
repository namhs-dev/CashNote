package com.namhs.cashnote.presentation.cardnotification

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 알림 접근이 허용됐을 때 상태 행이 보이고, 누르면 알림 접근 설정으로 가는지 (#227).
 * 값을 읽거나 확인하기 전(null)에는 스위치·빨간 안내·권한 행을 그리지 않는지 (#240)
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CardNotificationAccessRowTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val intents = mutableListOf<CardNotificationSettingsIntent>()

    private fun setScreen(hasNotificationAccess: Boolean?, enabled: Boolean? = false) {
        composeRule.setContent {
            CashNoteTheme {
                CardNotificationSettingsScreen(
                    state = CardNotificationSettingsUiState(
                        enabled = enabled,
                        hasNotificationAccess = hasNotificationAccess
                    ),
                    onIntent = { intents += it }
                )
            }
        }
    }

    @Test
    fun accessGranted_showsStatusAndThatAccessStays() {
        setScreen(hasNotificationAccess = true)

        composeRule.onNodeWithText("알림 접근 권한").assertExists()
        composeRule.onNodeWithText("허용됨").assertExists()
        composeRule.onNodeWithText("사용을 꺼도 권한은 남아 있습니다").assertExists()
    }

    @Test
    fun accessRowTap_opensNotificationAccessSettings() {
        setScreen(hasNotificationAccess = true)

        composeRule.onNodeWithText("알림 접근 권한").performClick()

        assertEquals(listOf(CardNotificationSettingsIntent.OpenNotificationAccessClicked), intents)
    }

    @Test
    fun accessNotGranted_hidesRow() {
        setScreen(hasNotificationAccess = false)

        composeRule.onNodeWithText("알림 접근 권한").assertDoesNotExist()
    }

    @Test
    fun beforeLoading_showsNoSwitchWarningOrAccessRow() {
        setScreen(hasNotificationAccess = null, enabled = null)

        // 사용 행은 보이지만 값을 읽기 전이라 누를 수 없다
        composeRule.onNode(isToggleable()).assertIsNotEnabled()
        composeRule.onNodeWithText(WARNING, substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("알림 접근 권한").assertDoesNotExist()
    }

    @Test
    fun beforeLoading_tap_sendsNothing() {
        setScreen(hasNotificationAccess = null, enabled = null)

        composeRule.onNode(isToggleable()).performClick()

        assertEquals(emptyList<CardNotificationSettingsIntent>(), intents)
    }

    @Test
    fun enabled_accessUnknown_showsNoWarning() {
        setScreen(hasNotificationAccess = null, enabled = true)

        composeRule.onNode(isToggleable()).assertIsEnabled().assertIsOn()
        composeRule.onNodeWithText(WARNING, substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("알림 접근 권한").assertDoesNotExist()
    }

    @Test
    fun enabled_accessDenied_showsWarning() {
        setScreen(hasNotificationAccess = false, enabled = true)

        composeRule.onNodeWithText(WARNING, substring = true).assertExists()
    }

    // 줄바꿈용 보이지 않는 문자를 넣어도 원래 문장으로 읽히고, 눌러서 알림 접근 설정으로 간다 (#260)
    @Test
    fun enabled_accessDenied_warningTap_opensNotificationAccessSettings() {
        setScreen(hasNotificationAccess = false, enabled = true)

        composeRule.onNodeWithText(WARNING, substring = true).performClick()

        assertEquals(listOf(CardNotificationSettingsIntent.OpenNotificationAccessClicked), intents)
    }

    private companion object {
        const val WARNING = "알림 접근 권한이 허용되지 않아"
    }
}
