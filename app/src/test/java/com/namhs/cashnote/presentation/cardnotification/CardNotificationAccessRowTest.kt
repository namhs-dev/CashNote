package com.namhs.cashnote.presentation.cardnotification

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

/** 알림 접근이 허용됐을 때 상태 행이 보이고, 누르면 알림 접근 설정으로 가는지 (#227) */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CardNotificationAccessRowTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val intents = mutableListOf<CardNotificationSettingsIntent>()

    private fun setScreen(hasNotificationAccess: Boolean) {
        composeRule.setContent {
            CashNoteTheme {
                CardNotificationSettingsScreen(
                    state = CardNotificationSettingsUiState(
                        enabled = false,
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
}
