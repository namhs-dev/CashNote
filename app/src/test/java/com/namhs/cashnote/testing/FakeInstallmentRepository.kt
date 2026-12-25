package com.namhs.cashnote.testing

import com.namhs.cashnote.domain.model.InstallmentWithRounds
import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.repository.InstallmentRepository

/**
 * 메모리에 할부를 담는 가짜 Repository. 실패를 흉내 낼 수 있다.
 * 일반 거래와 바꾸는 함수는 [transactions]의 거래를 지우고 넣는다
 */
class FakeInstallmentRepository(
    initial: List<InstallmentWithRounds> = emptyList(),
    val transactions: FakeTransactionRepository = FakeTransactionRepository()
) : InstallmentRepository {
    val installments = initial.associateBy { it.installment.id }.toMutableMap()

    /** null이 아니면 쓰기 함수가 이 예외를 던진다 */
    var failure: Exception? = null

    private var nextId = (installments.keys.maxOrNull() ?: 0) + 1

    override suspend fun getInstallment(id: Long): InstallmentWithRounds? = installments[id]

    override suspend fun add(installment: InstallmentWithRounds): Long {
        failure?.let { throw it }
        // 실제 Repository처럼 id가 0이면 새 id를, 아니면 그 id를 쓴다
        val id = installment.installment.id.takeIf { it != 0L } ?: nextId++
        installments[id] = installment.withId(id)
        return id
    }

    override suspend fun replace(installment: InstallmentWithRounds): Boolean {
        failure?.let { throw it }
        val id = installment.installment.id
        if (id !in installments) return false
        installments[id] = installment.withId(id)
        return true
    }

    override suspend fun delete(installmentId: Long) {
        failure?.let { throw it }
        installments -= installmentId
    }

    override suspend fun replaceTransactionWithInstallment(
        transactionId: Long,
        installment: InstallmentWithRounds
    ): Long? {
        failure?.let { throw it }
        val transaction = transactions.getTransaction(transactionId) ?: return null
        transactions.delete(transaction)
        return add(installment)
    }

    override suspend fun replaceInstallmentWithTransaction(
        installmentId: Long,
        transaction: Transaction
    ): Long? {
        failure?.let { throw it }
        installments.remove(installmentId) ?: return null
        return transactions.add(transaction)
    }

    private fun InstallmentWithRounds.withId(id: Long) = InstallmentWithRounds(
        installment = installment.copy(id = id),
        rounds = rounds.map { it.copy(installment = it.installment?.copy(installmentId = id)) }
    )
}
