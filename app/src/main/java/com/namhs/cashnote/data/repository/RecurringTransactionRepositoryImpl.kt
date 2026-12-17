package com.namhs.cashnote.data.repository

import com.namhs.cashnote.data.local.dao.RecurringTransactionDao
import com.namhs.cashnote.data.local.entity.RecurringPendingPaymentEntity
import com.namhs.cashnote.data.repository.mapper.toDomain
import com.namhs.cashnote.data.repository.mapper.toEntity
import com.namhs.cashnote.domain.model.PendingRecurringPayment
import com.namhs.cashnote.domain.model.RecurringTransaction
import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.repository.RecurringTransactionRepository
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class RecurringTransactionRepositoryImpl @Inject constructor(
    private val dao: RecurringTransactionDao
) : RecurringTransactionRepository {
    override fun observeAll(): Flow<List<RecurringTransaction>> =
        dao.observeAll().map { entities -> entities.map { it.toDomain() } }

    override suspend fun get(id: Long): RecurringTransaction? = dao.getById(id)?.toDomain()

    override suspend fun getEnabled(): List<RecurringTransaction> =
        dao.getEnabled().map { it.toDomain() }

    override suspend fun add(recurring: RecurringTransaction): Long =
        dao.insert(recurring.copy(id = 0).toEntity())

    override suspend fun update(recurring: RecurringTransaction) {
        dao.updateDetails(
            id = recurring.id,
            name = recurring.name,
            amount = recurring.amount,
            type = recurring.type,
            categoryId = recurring.categoryId,
            paymentMethod = recurring.paymentMethod,
            dayOfMonth = recurring.dayOfMonth,
            startDate = recurring.startDate,
            amountVaries = recurring.amountVaries
        )
    }

    override suspend fun delete(recurring: RecurringTransaction) {
        dao.delete(recurring.toEntity())
    }

    override suspend fun setEnabled(id: Long, enabled: Boolean) {
        dao.setEnabled(id, enabled)
    }

    override suspend fun skipThrough(id: Long, date: LocalDate) {
        dao.skipThrough(id, date)
    }

    override suspend fun countByCategory(categoryId: Long): Int = dao.countByCategory(categoryId)

    override suspend fun record(
        recurring: RecurringTransaction,
        dueDates: List<LocalDate>,
        createdAt: Instant
    ): List<Transaction> {
        if (dueDates.isEmpty()) return emptyList()
        val transactions = dueDates.sorted().map { recurring.toTransaction(it, createdAt) }
        val ids = dao.record(
            id = recurring.id,
            expectedLast = recurring.lastRecordedDate,
            newLast = transactions.last().date,
            transactions = transactions.map { it.toEntity() }
        )
        return transactions.zip(ids) { transaction, id -> transaction.copy(id = id) }
    }

    override suspend fun markProcessed(
        recurring: RecurringTransaction,
        dueDates: List<LocalDate>
    ): Boolean {
        val newLast = dueDates.maxOrNull() ?: return false
        return dao.markProcessedWithPending(
            id = recurring.id,
            expectedLast = recurring.lastRecordedDate,
            newLast = newLast,
            pending = dueDates.sorted().map {
                RecurringPendingPaymentEntity(recurringId = recurring.id, dueDate = it)
            }
        )
    }

    override suspend fun recordPendingPayment(
        transaction: Transaction,
        recurringId: Long,
        dueDate: LocalDate
    ): Long = dao.recordPending(transaction.copy(id = 0).toEntity(), recurringId, dueDate)

    override fun observePendingPayments(): Flow<List<PendingRecurringPayment>> =
        dao.observePending().map { rows -> rows.map { it.toDomain() } }

    override fun observePendingPaymentCount(): Flow<Int> = dao.observePendingCount()

    override fun observeLatestPendingPaymentId(): Flow<Long?> = dao.observeLatestPendingId()

    override suspend fun countPendingPayments(recurringId: Long): Int =
        dao.countPending(recurringId)

    override suspend fun restorePendingPayment(recurringId: Long, dueDate: LocalDate) {
        dao.restorePending(recurringId, dueDate)
    }

    override suspend fun skipPendingPayment(recurringId: Long, dueDate: LocalDate) {
        dao.deletePending(recurringId, dueDate)
    }
}
