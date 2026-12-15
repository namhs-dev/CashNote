package com.namhs.cashnote.data.repository

import com.namhs.cashnote.data.local.dao.CardNotificationDao
import com.namhs.cashnote.data.repository.mapper.toDomain
import com.namhs.cashnote.data.repository.mapper.toEntity
import com.namhs.cashnote.domain.model.CardCancelNotice
import com.namhs.cashnote.domain.model.CardCompany
import com.namhs.cashnote.domain.model.CardNotificationSource
import com.namhs.cashnote.domain.model.PendingCardPayment
import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.repository.CardPaymentRepository
import java.time.Instant
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class CardPaymentRepositoryImpl @Inject constructor(private val dao: CardNotificationDao) :
    CardPaymentRepository {
    override suspend fun addPending(payment: PendingCardPayment): Long =
        dao.insertPending(payment.toEntity())

    override fun observePending(): Flow<List<PendingCardPayment>> =
        dao.observePending().map { list -> list.map { it.toDomain() } }

    override suspend fun hasPendingFromOtherSource(
        company: CardCompany,
        amount: Long,
        source: CardNotificationSource,
        from: Instant,
        to: Instant
    ): Boolean = dao.existsFromOtherSource(company.name, amount, source.name, from, to)

    override fun observePendingCount(): Flow<Int> = dao.observePendingCount()

    override fun observeLatestPendingId(): Flow<Long?> = dao.observeLatestPendingId()

    override suspend fun skipPending(id: Long) {
        dao.deletePending(id)
    }

    override suspend fun restorePending(payment: PendingCardPayment) {
        dao.restorePending(payment.toEntity())
    }

    // 카드사·출처를 모르는 행(앞으로 항목을 지운 경우)은 채울 수 없으므로 없는 것으로 본다
    override suspend fun getPending(id: Long): PendingCardPayment? =
        dao.getPending(id)?.toDomain()?.takeIf { it.company != null }

    override suspend fun recordPending(transaction: Transaction, pendingId: Long): Long =
        dao.recordPending(transaction.copy(id = 0).toEntity(), pendingId)

    override suspend fun addCancelNotice(notice: CardCancelNotice): Long =
        dao.insertCancelNotice(notice.toEntity())

    override fun observeCancelNotices(): Flow<List<CardCancelNotice>> =
        dao.observeCancelNotices().map { list -> list.map { it.toDomain() } }

    override suspend fun deleteCancelNotice(id: Long) {
        dao.deleteCancelNotice(id)
    }
}
