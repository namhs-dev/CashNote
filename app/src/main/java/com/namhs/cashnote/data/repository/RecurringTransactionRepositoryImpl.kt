package com.namhs.cashnote.data.repository

import com.namhs.cashnote.data.local.dao.RecurringTransactionDao
import com.namhs.cashnote.data.repository.mapper.toDomain
import com.namhs.cashnote.data.repository.mapper.toEntity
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
        // 비교 후 갱신 UPDATE 한 문장이라 따로 트랜잭션을 두지 않아도 된다
        return dao.advanceLastRecorded(recurring.id, recurring.lastRecordedDate, newLast) == 1
    }
}
