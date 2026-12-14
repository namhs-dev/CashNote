package com.namhs.cashnote.domain.model

import java.time.LocalDate

/**
 * 금액 입력을 기다리는 금액 변동 반복 거래의 결제 하나 (#187).
 * (반복 거래, 결제일)로 구분하며, 금액을 입력해 기록하거나 건너뛸 때까지 남는다
 */
data class PendingRecurringPayment(val recurring: RecurringTransaction, val dueDate: LocalDate)

/** 목록 표시용: 입력 대기 결제와 그 반복 거래의 카테고리 (#187) */
data class PendingRecurringPaymentWithCategory(
    val payment: PendingRecurringPayment,
    val category: Category
)
