package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.RecurringTransaction
import com.namhs.cashnote.domain.repository.RecurringTransactionRepository
import javax.inject.Inject

/** 반복 거래를 지운다 (#104). 이미 기록된 거래는 그대로 남는다 */
class DeleteRecurringTransactionUseCase @Inject constructor(
    private val repository: RecurringTransactionRepository
) {
    suspend operator fun invoke(recurring: RecurringTransaction) {
        repository.delete(recurring)
    }
}
