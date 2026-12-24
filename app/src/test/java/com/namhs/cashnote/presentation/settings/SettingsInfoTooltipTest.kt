package com.namhs.cashnote.presentation.settings

import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 앱 잠금 ⓘ를 누르면 말풍선이 열리고, 행의 동작(스위치 전환)은 일어나지 않는지 (#227).
 *
 * ⓘ 칸은 24dp라, 아이콘 바깥(48dp 터치 영역 안)을 눌러도 ⓘ로 판정되는지도 본다.
 * 말풍선이 떠 있을 때 뒤로 가기는 말풍선만 닫는지도 본다 (#287).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h2000dp")
class SettingsInfoTooltipTest {
    // 뒤로 가기를 보내려고 액티비티의 onBackPressedDispatcher가 필요하다
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val backDispatcher
        get() = composeRule.activity.onBackPressedDispatcher

    private val settingsIntents = mutableListOf<SettingsIntent>()

    private fun setSettings() {
        composeRule.setContent {
            CashNoteTheme {
                SettingsScreen(state = SettingsUiState(), onIntent = { settingsIntents += it })
            }
        }
    }

    // 24dp 칸의 오른쪽 끝에서 10dp 더 간 곳. 48dp 터치 영역(양쪽 12dp) 안이지만 행 위다
    private fun SemanticsNodeInteraction.tapBeside() = performTouchInput {
        click(Offset(width + 10.dp.toPx(), centerY))
    }

    private val appLockToggles
        get() = settingsIntents.filterIsInstance<SettingsIntent.AppLockToggled>()

    @Test
    fun appLockInfo_opensTooltip_withoutTogglingLock() {
        setSettings()

        composeRule.onNodeWithContentDescription("앱 잠금 설명").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("PIN을 잊으면", substring = true)
            .assertExists()
        assertEquals(emptyList<SettingsIntent>(), appLockToggles)
    }

    @Test
    fun appLockInfo_tapBesideIcon_opensTooltip_withoutTogglingLock() {
        setSettings()

        composeRule.onNodeWithContentDescription("앱 잠금 설명").performScrollTo().tapBeside()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("PIN을 잊으면", substring = true)
            .assertExists()
        assertEquals(emptyList<SettingsIntent>(), appLockToggles)
    }

    @Test
    fun appLockInfo_backWhileTooltipShown_closesOnlyTooltip() {
        setSettings()
        composeRule.onNodeWithContentDescription("앱 잠금 설명").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("PIN을 잊으면", substring = true).assertExists()
        assertTrue(backDispatcher.hasEnabledCallbacks())

        composeRule.runOnUiThread { backDispatcher.onBackPressed() }
        composeRule.waitForIdle()

        composeRule.onNodeWithText("PIN을 잊으면", substring = true).assertDoesNotExist()
        // 닫힌 뒤에는 다시 가로채지 않아, 다음 뒤로 가기는 화면으로 간다
        assertFalse(backDispatcher.hasEnabledCallbacks())
    }

    @Test
    fun noTooltipShown_doesNotInterceptBack() {
        setSettings()
        composeRule.waitForIdle()

        assertFalse(backDispatcher.hasEnabledCallbacks())
    }

    // 위의 "스위치가 바뀌지 않는다" 검사가 의미 있도록, 제목을 누르면 행이 실제로 스위치를 바꾸는지 본다
    @Test
    fun appLockTitle_tap_togglesLock() {
        setSettings()

        composeRule.onNodeWithText("앱 잠금").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertTrue(appLockToggles.isNotEmpty())
    }
}
