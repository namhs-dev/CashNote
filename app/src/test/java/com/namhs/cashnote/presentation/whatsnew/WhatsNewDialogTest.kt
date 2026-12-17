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

    private fun setDialog() {
        composeRule.setContent {
            CashNoteTheme { WhatsNewDialog(onDismiss = { dismissCount++ }) }
        }
    }

    @Test
    fun dialog_showsTitleAndItemsFromResources() {
        setDialog()

        composeRule.onNodeWithText("새로워진 점").assertExists()
        composeRule.onNodeWithText("PIN과 지문으로 앱을 잠글 수 있어요", substring = true)
            .assertExists()
        composeRule.onNodeWithText("금액이 매번 다른 반복 거래는 입력할 때까지 홈에서 알려 드려요", substring = true)
            .assertExists()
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
