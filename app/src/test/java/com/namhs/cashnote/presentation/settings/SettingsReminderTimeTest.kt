package com.namhs.cashnote.presentation.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.Dp
import com.namhs.cashnote.domain.model.NotificationSettings
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * 알림 시간 행은 기록 리마인더를 켰을 때만 보이고, 직접 켜면 펼쳐지며 나타난다 (#241).
 * 저장된 값을 읽기 전에는 그리지 않고, 읽는 순간 켜져 있으면 움직이지 않고 바로 보인다.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h2000dp")
class SettingsReminderTimeTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var state by mutableStateOf(SettingsUiState())

    private fun setScreen(isLoaded: Boolean, reminderEnabled: Boolean) {
        state = stateOf(isLoaded, reminderEnabled)
        composeRule.setContent {
            CashNoteTheme { SettingsScreen(state = state, onIntent = {}) }
        }
    }

    private fun stateOf(isLoaded: Boolean, reminderEnabled: Boolean) = SettingsUiState(
        notification = NotificationSettings(reminderEnabled = reminderEnabled),
        isNotificationLoaded = isLoaded
    )

    // 상태를 바꾼 뒤 다시 그려 알림 시간 행이 처음 생기는 프레임까지 시계를 한 프레임씩 넘긴다
    private fun advanceUntilTimeRowAppears() {
        repeat(MAX_FRAMES) {
            if (composeRule.onAllNodesWithText(TIME_ROW).fetchSemanticsNodes().isNotEmpty()) return
            composeRule.mainClock.advanceTimeByFrame()
        }
        error("알림 시간 행이 나타나지 않았다")
    }

    // 알림 시간 행이 펼쳐지는 만큼 바로 아래 "예산 알림"이 내려간다
    private fun nextRowTop(): Dp = composeRule.onNodeWithText(NEXT_ROW).getBoundsInRoot().top

    @Test
    fun reminderOff_hidesTimeRow() {
        setScreen(isLoaded = true, reminderEnabled = false)

        composeRule.onNodeWithText(TIME_ROW).assertDoesNotExist()
    }

    @Test
    fun reminderOn_showsTimeRow() {
        setScreen(isLoaded = true, reminderEnabled = true)

        composeRule.onNodeWithText(TIME_ROW).assertExists()
    }

    @Test
    fun beforeLoading_hidesTimeRow() {
        setScreen(isLoaded = false, reminderEnabled = true)

        composeRule.onNodeWithText(TIME_ROW).assertDoesNotExist()
    }

    @Test
    fun loadedAsOn_showsTimeRowWithoutExpanding() {
        setScreen(isLoaded = false, reminderEnabled = false)

        composeRule.mainClock.autoAdvance = false
        state = stateOf(isLoaded = true, reminderEnabled = true)
        advanceUntilTimeRowAppears()
        val firstFrameTop = nextRowTop()
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()

        // 행이 처음 생긴 프레임에 이미 다 펼쳐져 있어 아래 행이 더 움직이지 않는다
        assertEquals(nextRowTop(), firstFrameTop)
    }

    @Test
    fun turningOn_expandsTimeRow() {
        setScreen(isLoaded = true, reminderEnabled = false)

        composeRule.mainClock.autoAdvance = false
        state = stateOf(isLoaded = true, reminderEnabled = true)
        advanceUntilTimeRowAppears()
        composeRule.mainClock.advanceTimeByFrame()
        val partialTop = nextRowTop()
        composeRule.mainClock.autoAdvance = true
        composeRule.waitForIdle()

        // 펼쳐지는 도중에는 아래 행이 아직 다 내려가지 않았다
        assertTrue(partialTop < nextRowTop())
    }

    private companion object {
        const val TIME_ROW = "알림 시간"
        const val NEXT_ROW = "예산 알림"
        const val MAX_FRAMES = 10
    }
}
