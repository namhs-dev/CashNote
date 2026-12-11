package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.RecurringTransaction
import com.namhs.cashnote.domain.repository.RecurringTransactionRepository
import javax.inject.Inject

/** id로 반복 거래 하나를 조회한다 (#104). 없으면 null */
class GetRecurringTransactionUseCase @Inject constructor(
    private val repository: RecurringTransactionRepository
) {
    suspend operator fun invoke(id: Long): RecurringTransaction? = repository.get(id)
}
