package com.namhs.cashnote.presentation.whatsnew

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.namhs.cashnote.presentation.shouldDisplayWhatsNew
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 업데이트 후 바뀐 점 안내 다이얼로그와 띄우는 조건 (#151) */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WhatsNewDialogTest {
    @get:Rule
    val composeRule = createComposeRule()

    private var dismissCount = 0

    // 버그 수정만 있는 버전은 whats_new가 비므로 리소스 대신 테스트용 문구를 쓴다 (#229)
    private val items = listOf("첫 번째 바뀐 점", "두 번째 바뀐 점")

    private fun setDialog() {
        composeRule.setContent {
            CashNoteTheme { WhatsNewDialog(onDismiss = { dismissCount++ }, items = items) }
        }
    }

    @Test
    fun dialog_showsTitleAndItems() {
        setDialog()

        composeRule.onNodeWithText("새로워진 점").assertExists()
        items.forEach { composeRule.onNodeWithText(it).assertExists() }
    }

    @Test
    fun confirm_dismisses() {
        setDialog()

        composeRule.onNodeWithText("확인").performClick()

        assertEquals(1, dismissCount)
    }

    // 띄우는 조건

    @Test
    fun display_onHome_whenReady() {
        assertTrue(display())
    }

    @Test
    fun display_notWhenNothingToShow() {
        assertFalse(display(showWhatsNew = false))
    }

    @Test
    fun display_notOnOtherScreens() {
        assertFalse(display(isHomeVisible = false))
    }

    @Test
    fun display_notDuringRequiredUpdate() {
        assertFalse(display(isUpdateRequired = true))
    }

    @Test
    fun display_notBeforeOpeningLaunchTarget() {
        // 알림·바로가기로 열 때 첫 화면이 잠깐 홈이어도 띄우지 않는다
        assertFalse(display(isOpeningLaunchTarget = true))
    }

    private fun display(
        showWhatsNew: Boolean = true,
        isHomeVisible: Boolean = true,
        isUpdateRequired: Boolean = false,
        isOpeningLaunchTarget: Boolean = false
    ) = shouldDisplayWhatsNew(showWhatsNew, isHomeVisible, isUpdateRequired, isOpeningLaunchTarget)
}
