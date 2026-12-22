package com.namhs.cashnote.presentation.settings

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import org.junit.Assert.assertEquals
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
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h2000dp")
class SettingsInfoTooltipTest {
    @get:Rule
    val composeRule = createComposeRule()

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

    // 위 두 검사가 의미 있도록, 제목을 누르면 행이 실제로 스위치를 바꾸는지 본다
    @Test
    fun appLockTitle_tap_togglesLock() {
        setSettings()

        composeRule.onNodeWithText("앱 잠금").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertTrue(appLockToggles.isNotEmpty())
    }
}
