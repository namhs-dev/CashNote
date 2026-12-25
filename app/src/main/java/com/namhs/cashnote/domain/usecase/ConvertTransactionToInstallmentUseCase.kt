package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.InstallmentWithRounds
import com.namhs.cashnote.domain.repository.InstallmentRepository
import javax.inject.Inject

/**
 * 저장된 일반 거래를 할부로 바꾸고 할부 id를 반환한다 (#307).
 * 이미 지워진 거래면 아무것도 하지 않고 null을 반환한다.
 */
class ConvertTransactionToInstallmentUseCase @Inject constructor(
    private val repository: InstallmentRepository
) {
    suspend operator fun invoke(transactionId: Long, installment: InstallmentWithRounds): Long? =
        repository.replaceTransactionWithInstallment(transactionId, installment)
}
