package com.namhs.cashnote.data.repository.mapper

import com.namhs.cashnote.data.local.entity.RecurringPendingPaymentWithRecurring
import com.namhs.cashnote.data.local.entity.RecurringTransactionEntity
import com.namhs.cashnote.domain.model.PendingRecurringPayment
import com.namhs.cashnote.domain.model.RecurringTransaction

// 반복 거래 Entity ↔ Domain 변환 (#104)

fun RecurringPendingPaymentWithRecurring.toDomain(): PendingRecurringPayment =
    PendingRecurringPayment(recurring = recurring.toDomain(), dueDate = pending.dueDate)

fun RecurringTransactionEntity.toDomain(): RecurringTransaction = RecurringTransaction(
    id = id,
    name = name,
    amount = amount,
    type = type,
    categoryId = categoryId,
    paymentMethod = paymentMethod,
    dayOfMonth = dayOfMonth,
    startDate = startDate,
    enabled = enabled,
    lastRecordedDate = lastRecordedDate,
    amountVaries = amountVaries
)

fun RecurringTransaction.toEntity(): RecurringTransactionEntity = RecurringTransactionEntity(
    id = id,
    name = name,
    amount = amount,
    type = type,
    categoryId = categoryId,
    paymentMethod = paymentMethod,
    dayOfMonth = dayOfMonth,
    startDate = startDate,
    enabled = enabled,
    lastRecordedDate = lastRecordedDate,
    amountVaries = amountVaries
)
