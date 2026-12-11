package com.namhs.cashnote.presentation.recurring

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import java.time.LocalDate
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 반복 거래 편집 화면의 입력창 설명 (#191) */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RecurringEditScreenTest {
    @get:Rule
    val composeRule = createComposeRule()

    // 시작일 입력창은 의미를 지우고 클릭 영역으로만 읽히므로, 화면에 보이는 설명 글자는 unmerged tree에서 찾는다

    private fun setScreen(amountVaries: Boolean, isAmountError: Boolean = false) {
        composeRule.setContent {
            CashNoteTheme {
                RecurringEditScreen(
                    state = RecurringEditUiState(
                        amountVaries = amountVaries,
                        isAmountError = isAmountError,
                        dayOfMonth = 12,
                        startDate = LocalDate.of(2026, 12, 12)
                    ),
                    onIntent = {}
                )
            }
        }
    }

    @Test
    fun fixedAmount_showsAutoRecordAndStartDateHints() {
        setScreen(amountVaries = false)

        composeRule.onNodeWithText("결제일이 되면 내역에 자동으로 기록됩니다").assertExists()
        composeRule.onNodeWithText("등록하기 전 결제일은 기록하지 않습니다", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("결제일에 알림만 보내고", substring = true).assertDoesNotExist()
        // 맨 아래 따로 있던 안내문은 없다
        composeRule.onNodeWithText("결제일이 되면 내역에 자동으로 기록됩니다. ", substring = true)
            .assertDoesNotExist()
    }

    @Test
    fun variableAmount_showsNotificationAndStartDateHints() {
        setScreen(amountVaries = true)

        composeRule.onNodeWithText("결제일에 알림만 보내고, 눌러서 금액을 입력하면 기록됩니다").assertExists()
        composeRule.onNodeWithText("등록하기 전 결제일은 알리지 않습니다", useUnmergedTree = true).assertExists()
        composeRule.onNodeWithText("결제일이 되면 내역에 자동으로 기록됩니다").assertDoesNotExist()
        composeRule.onNodeWithText(
            "등록하기 전 결제일은 기록하지 않습니다",
            useUnmergedTree = true
        ).assertDoesNotExist()
    }

    @Test
    fun amountError_replacesAmountHint() {
        setScreen(amountVaries = false, isAmountError = true)

        composeRule.onNodeWithText("결제일이 되면 내역에 자동으로 기록됩니다").assertDoesNotExist()
    }

    @Test
    fun startDate_screenReaderReadsHint() {
        setScreen(amountVaries = false)

        // 시작일 입력창은 클릭 영역 하나로 읽히므로 설명도 그 안에 들어 있어야 한다
        composeRule.onNodeWithContentDescription(
            "시작일, ",
            substring = true
        ).assertExists()
        composeRule.onNodeWithContentDescription(
            ", 등록하기 전 결제일은 기록하지 않습니다",
            substring = true
        ).assertExists()
    }
}
