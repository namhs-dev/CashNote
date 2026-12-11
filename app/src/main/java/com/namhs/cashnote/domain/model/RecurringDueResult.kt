package com.namhs.cashnote.domain.model

import java.time.LocalDate

/**
 * 결제일 처리 결과 (#104).
 *
 * 알림은 이 결과로 보낸다. 빠진 결제일이 여러 달이면 달마다 하나씩 들어 있다.
 */
data class RecurringDueResult(
    /** 금액 고정 반복 거래로 새로 기록한 거래(id 포함) */
    val recorded: List<Transaction> = emptyList(),
    /** 금액 변동 반복 거래라 기록하지 않고 금액 입력을 기다리는 결제 */
    val needsAmount: List<RecurringAmountRequest> = emptyList()
)

/** 금액을 입력하면 기록할 결제 하나: 어떤 반복 거래의 어느 결제일인지 */
data class RecurringAmountRequest(val recurringId: Long, val dueDate: LocalDate)
