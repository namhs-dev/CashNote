package com.namhs.cashnote.domain.usecase

import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.repository.InstallmentRepository
import javax.inject.Inject

/**
 * 저장된 할부 전체를 일반 거래 하나로 바꾸고 거래 id를 반환한다 (#307).
 * 이미 지워진 할부면 아무것도 하지 않고 null을 반환한다.
 */
class ConvertInstallmentToTransactionUseCase @Inject constructor(
    private val repository: InstallmentRepository
) {
    /** [transaction]의 id는 쓰지 않는다. 열었던 회차의 id가 남아 있어도 새 거래로 저장한다 */
    suspend operator fun invoke(installmentId: Long, transaction: Transaction): Long? =
        repository.replaceInstallmentWithTransaction(
            installmentId = installmentId,
            transaction = transaction.copy(id = 0, installment = null)
        )
}
