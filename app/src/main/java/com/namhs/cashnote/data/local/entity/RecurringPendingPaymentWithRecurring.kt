package com.namhs.cashnote.data.local.entity

import androidx.room.Embedded
import androidx.room.Relation

/** 입력 대기 결제와 그 반복 거래 (#187). 외래 키라 반복 거래는 항상 있다 */
data class RecurringPendingPaymentWithRecurring(
    @Embedded
    val pending: RecurringPendingPaymentEntity,
    @Relation(parentColumn = "recurring_id", entityColumn = "id")
    val recurring: RecurringTransactionEntity
)
