package com.namhs.cashnote.presentation.statusnotification

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.namhs.cashnote.presentation.widget.ExpenseWidgetState
import com.namhs.cashnote.presentation.widget.WidgetBudget
import com.namhs.cashnote.presentation.widget.hiddenExpenseWidgetState
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** 알림창 지출 요약의 문구. 위젯과 같은 값을 같은 말로 보인다 (#261) */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "ko-rKR")
class StatusNotificationContentTest {
    private val context = ApplicationProvider.getApplicationContext<Application>()
    private val december = YearMonth.of(2026, 12)

    private fun content(state: ExpenseWidgetState) = statusNotificationContent(context, state)

    @Test
    fun remaining_showsExpenseAndRemainingBudget() {
        assertEquals(
            StatusNotificationContent("12월 지출 352,000원", "남은 예산 148,000원"),
            content(ExpenseWidgetState(december, 352_000, WidgetBudget.Remaining(148_000)))
        )
    }

    @Test
    fun exceeded_showsExceededAmount() {
        assertEquals(
            StatusNotificationContent("12월 지출 552,000원", "예산 52,000원 초과"),
            content(ExpenseWidgetState(december, 552_000, WidgetBudget.Exceeded(52_000)))
        )
    }

    @Test
    fun noBudget_hasNoSecondLine() {
        assertEquals(
            StatusNotificationContent("12월 지출 352,000원", null),
            content(ExpenseWidgetState(december, 352_000, WidgetBudget.None))
        )
    }

    @Test
    fun hidden_showsLockedWithoutAmount() {
        assertEquals(
            StatusNotificationContent("12월 지출", "잠금 중"),
            content(hiddenExpenseWidgetState(december))
        )
    }
}
