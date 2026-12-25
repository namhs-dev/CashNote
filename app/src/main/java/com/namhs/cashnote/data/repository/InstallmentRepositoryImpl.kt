package com.namhs.cashnote.data.repository

import com.namhs.cashnote.data.local.dao.InstallmentDao
import com.namhs.cashnote.data.repository.mapper.toDomain
import com.namhs.cashnote.data.repository.mapper.toEntity
import com.namhs.cashnote.data.repository.mapper.toRoundEntities
import com.namhs.cashnote.domain.model.InstallmentWithRounds
import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.repository.InstallmentRepository
import javax.inject.Inject

class InstallmentRepositoryImpl @Inject constructor(private val installmentDao: InstallmentDao) :
    InstallmentRepository {
    override suspend fun getInstallment(id: Long): InstallmentWithRounds? =
        installmentDao.getWithRounds(id)?.let { (installment, rounds) ->
            InstallmentWithRounds(
                installment = installment.toDomain(),
                rounds = rounds.map { it.toDomain(installmentMonths = installment.months) }
            )
        }

    override suspend fun add(installment: InstallmentWithRounds): Long =
        installmentDao.add(installment.installment.toEntity(), installment.toRoundEntities())

    override suspend fun replace(installment: InstallmentWithRounds): Boolean =
        installmentDao.replace(installment.installment.toEntity(), installment.toRoundEntities())

    override suspend fun delete(installmentId: Long) {
        installmentDao.deleteById(installmentId)
    }

    override suspend fun replaceTransactionWithInstallment(
        transactionId: Long,
        installment: InstallmentWithRounds
    ): Long? = installmentDao.replaceTransactionWithInstallment(
        transactionId = transactionId,
        installment = installment.installment.toEntity(),
        rounds = installment.toRoundEntities()
    )

    override suspend fun replaceInstallmentWithTransaction(
        installmentId: Long,
        transaction: Transaction
    ): Long? = installmentDao.replaceInstallmentWithTransaction(
        installmentId = installmentId,
        // 지운 할부를 가리킨 채로 넣으면 외래 키 오류가 나므로 할부 정보를 뗀다
        transaction = transaction.copy(installment = null).toEntity()
    )
}
