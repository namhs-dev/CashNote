package com.namhs.cashnote.presentation.statusnotification

import android.content.Context
import com.namhs.cashnote.R
import com.namhs.cashnote.presentation.component.formatAmount
import com.namhs.cashnote.presentation.widget.ExpenseWidgetState
import com.namhs.cashnote.presentation.widget.WidgetBudget

/**
 * 알림창 지출 요약의 제목과 본문 (#261). 위젯과 같은 값([ExpenseWidgetState])을 같은 문구로 보인다.
 *
 * @property text 둘째 줄. 이 달 예산이 없으면 null
 */
data class StatusNotificationContent(val title: String, val text: String?)

/** 앱 잠금 중이면 금액 대신 "잠금 중"을 보인다. 예산이 없으면 둘째 줄을 비운다 */
fun statusNotificationContent(
    context: Context,
    state: ExpenseWidgetState
): StatusNotificationContent {
    val month = state.month.monthValue
    if (state.isAmountHidden) {
        return StatusNotificationContent(
            title = context.getString(R.string.widget_expense_month, month),
            text = context.getString(R.string.widget_locked)
        )
    }
    val text = when (val budget = state.budget) {
        WidgetBudget.None -> null

        is WidgetBudget.Remaining ->
            context.getString(R.string.widget_budget_remaining, formatAmount(budget.amount))

        is WidgetBudget.Exceeded ->
            context.getString(R.string.widget_budget_exceeded, formatAmount(budget.amount))
    }
    return StatusNotificationContent(
        title = context.getString(
            R.string.notification_status_title,
            month,
            formatAmount(state.expense)
        ),
        text = text
    )
}
