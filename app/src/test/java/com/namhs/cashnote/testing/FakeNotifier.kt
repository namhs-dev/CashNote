package com.namhs.cashnote.testing

import com.namhs.cashnote.domain.model.BudgetLevel
import com.namhs.cashnote.domain.model.RecurringTransaction
import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.repository.Notifier
import java.time.LocalDate

/** 보낸 알림을 기록하는 가짜 Notifier */
class FakeNotifier : Notifier {
    var reminderCount = 0
        private set

    /** 보낸 예산 알림 (단계, 예산, 지출) */
    val budgetAlerts = mutableListOf<Triple<BudgetLevel, Long, Long>>()

    /** 보낸 반복 거래 기록 알림. 알림마다 기록한 거래 목록 */
    val recurringRecorded = mutableListOf<List<Transaction>>()

    /** 보낸 금액 입력 알림 (반복 거래, 결제일) */
    val recurringAmountNeeded = mutableListOf<Pair<RecurringTransaction, LocalDate>>()

    override fun showReminder() {
        reminderCount++
    }

    /** 예산 알림마다 금액을 숨기라고 받았는지 (#206) */
    val budgetAlertHideAmount = mutableListOf<Boolean>()

    /** 반복 거래 기록 알림마다 금액을 숨기라고 받았는지 (#206) */
    val recurringRecordedHideAmount = mutableListOf<Boolean>()

    override fun showBudgetAlert(
        level: BudgetLevel,
        budget: Long,
        spent: Long,
        hideAmount: Boolean
    ) {
        budgetAlerts += Triple(level, budget, spent)
        budgetAlertHideAmount += hideAmount
    }

    override fun showRecurringRecorded(recorded: List<Transaction>, hideAmount: Boolean) {
        if (recorded.isEmpty()) return
        recurringRecorded += recorded
        recurringRecordedHideAmount += hideAmount
    }

    /** 닫은 금액 입력 알림 (반복 거래 id, 결제일) */
    val recurringAmountCanceled = mutableListOf<Pair<Long, LocalDate>>()

    override fun showRecurringAmountNeeded(recurring: RecurringTransaction, dueDate: LocalDate) {
        recurringAmountNeeded += recurring to dueDate
    }

    override fun cancelRecurringAmountNeeded(recurringId: Long, dueDate: LocalDate) {
        recurringAmountCanceled += recurringId to dueDate
    }
}
