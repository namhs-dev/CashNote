package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.RecurringTransaction
import com.namhs.cashnote.domain.repository.RecurringTransactionRepository
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow

/** 반복 거래 목록을 결제일 순서로 구독한다 (#104) */
class GetRecurringTransactionsUseCase @Inject constructor(
    private val repository: RecurringTransactionRepository
) {
    operator fun invoke(): Flow<List<RecurringTransaction>> = repository.observeAll()
}
