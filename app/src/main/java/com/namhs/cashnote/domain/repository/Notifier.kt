package com.namhs.cashnote.domain.repository

import com.namhs.cashnote.domain.model.BudgetLevel
import com.namhs.cashnote.domain.model.RecurringTransaction
import com.namhs.cashnote.domain.model.Transaction
import java.time.LocalDate

/**
 * 사용자에게 알림을 보낸다.
 *
 * 보낼지 말지는 UseCase가 정하고, 여기서는 표시만 한다. 알림 권한이 없으면 아무것도 하지 않는다.
 */
interface Notifier {
    /** 오늘 기록을 남기라는 리마인더 */
    fun showReminder()

    /**
     * 이번 달 지출이 예산의 [level] 단계에 이르렀다. [BudgetLevel.NORMAL]이면 보내지 않는다.
     * [hideAmount]면 본문에서 금액을 뺀다(앱 잠금 #206)
     */
    fun showBudgetAlert(level: BudgetLevel, budget: Long, spent: Long, hideAmount: Boolean)

    /**
     * 금액 고정 반복 거래로 [recorded] 거래를 기록했다 (#104). 비어 있으면 보내지 않는다.
     * 한 건이면 그 거래를 고칠 수 있게 하고, 여러 건이면 한 알림으로 묶는다.
     * [hideAmount]면 본문에서 금액을 뺀다(앱 잠금 #206)
     */
    fun showRecurringRecorded(recorded: List<Transaction>, hideAmount: Boolean)

    /** 금액 변동 반복 거래 [recurring]의 [dueDate] 결제라 금액 입력이 필요하다 (#104). 결제마다 따로 보낸다 */
    fun showRecurringAmountNeeded(recurring: RecurringTransaction, dueDate: LocalDate)

    /** 반복 거래 [recurringId]의 [dueDate] 결제를 기록·건너뛰었으니 그 금액 입력 알림이 남아 있으면 닫는다 (#187) */
    fun cancelRecurringAmountNeeded(recurringId: Long, dueDate: LocalDate)
}
