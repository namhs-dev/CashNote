package com.namhs.cashnote.presentation.component

import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 앱 잠금 PIN 키패드와 점 표시 (#150) */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class PinPadTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val pressed = mutableListOf<String>()

    private fun setPad(enabled: Boolean = true) {
        composeRule.setContent {
            CashNoteTheme {
                PinPad(
                    onDigit = { pressed += it.toString() },
                    onDelete = { pressed += "delete" },
                    enabled = enabled
                )
            }
        }
    }

    @Test
    fun digitsAndDelete_reportPressedKey() {
        setPad()

        composeRule.onNodeWithText("1").performClick()
        composeRule.onNodeWithText("0").performClick()
        composeRule.onNodeWithText("9").performClick()
        composeRule.onNodeWithContentDescription("지우기").performClick()

        assertEquals(listOf("1", "0", "9", "delete"), pressed)
    }

    @Test
    fun allTenDigitsAreShown() {
        setPad()

        ('0'..'9').forEach { composeRule.onNodeWithText(it.toString()).assertExists() }
    }

    @Test
    fun disabled_ignoresPresses() {
        setPad(enabled = false)

        composeRule.onNodeWithText("5").assertIsNotEnabled().performClick()
        composeRule.onNodeWithContentDescription("지우기").assertIsNotEnabled().performClick()

        assertEquals(emptyList<String>(), pressed)
    }

    @Test
    fun dots_readEnteredCountOnly() {
        composeRule.setContent {
            CashNoteTheme { PinDots(length = 4, filled = 2) }
        }

        composeRule.onNodeWithContentDescription("4자리 중 2자리 입력함").assertExists()
    }
}
