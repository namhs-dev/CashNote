package com.namhs.cashnote.data.repository

import com.namhs.cashnote.data.local.dao.CardNotificationDao
import com.namhs.cashnote.data.repository.mapper.toDomain
import com.namhs.cashnote.data.repository.mapper.toEntity
import com.namhs.cashnote.domain.model.CardCancelNotice
import com.namhs.cashnote.domain.model.CardCompany
import com.namhs.cashnote.domain.model.CardNotificationSource
import com.namhs.cashnote.domain.model.PendingCardPayment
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

    override suspend fun addCancelNotice(notice: CardCancelNotice): Long =
        dao.insertCancelNotice(notice.toEntity())

    override fun observeCancelNotices(): Flow<List<CardCancelNotice>> =
        dao.observeCancelNotices().map { list -> list.map { it.toDomain() } }
}
