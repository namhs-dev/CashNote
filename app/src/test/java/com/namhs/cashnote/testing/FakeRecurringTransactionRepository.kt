package com.namhs.cashnote.testing

import com.namhs.cashnote.domain.model.RecurringTransaction
import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.repository.RecurringTransactionRepository
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * 메모리에 반복 거래를 담는 가짜 Repository.
 *
 * [record]는 실제 DAO처럼, 마지막 기록일이 넘어온 값과 같고 켜져 있을 때만 기록한다.
 */
class FakeRecurringTransactionRepository(initial: List<RecurringTransaction> = emptyList()) :
    RecurringTransactionRepository {
    val items = MutableStateFlow(initial)

    /** [record]로 기록한 거래 */
    val recordedTransactions = mutableListOf<Transaction>()

    private var nextId = (initial.maxOfOrNull { it.id } ?: 0) + 1
    private var nextTransactionId = 1L

    /** null이 아니면 추가·수정·삭제·켜고 끄기가 이 예외를 던진다 */
    var failure: Exception? = null

    /** 있으면 [add]가 이 값이 완료될 때까지 멈춘다. 저장 중 상태를 확인할 때 쓴다 */
    var addGate: CompletableDeferred<Unit>? = null

    /** [add] 호출 횟수 */
    var addCount = 0
        private set

    override fun observeAll(): Flow<List<RecurringTransaction>> = items.map { list ->
        list.sortedWith(compareBy<RecurringTransaction> { it.dayOfMonth }.thenBy { it.id })
    }

    override suspend fun get(id: Long): RecurringTransaction? =
        items.value.firstOrNull { it.id == id }

    override suspend fun getEnabled(): List<RecurringTransaction> =
        items.value.filter { it.enabled }.sortedBy { it.id }

    override suspend fun add(recurring: RecurringTransaction): Long {
        addCount++
        addGate?.await()
        failure?.let { throw it }
        val id = nextId++
        items.update { it + recurring.copy(id = id) }
        return id
    }

    override suspend fun update(recurring: RecurringTransaction) {
        failure?.let { throw it }
        modify(recurring.id) {
            recurring.copy(enabled = it.enabled, lastRecordedDate = it.lastRecordedDate)
        }
    }

    override suspend fun delete(recurring: RecurringTransaction) {
        failure?.let { throw it }
        items.update { list -> list.filterNot { it.id == recurring.id } }
    }

    override suspend fun setEnabled(id: Long, enabled: Boolean) {
        failure?.let { throw it }
        modify(id) { it.copy(enabled = enabled) }
    }

    override suspend fun skipThrough(id: Long, date: LocalDate) {
        modify(id) {
            val last = it.lastRecordedDate
            if (last == null || last < date) it.copy(lastRecordedDate = date) else it
        }
    }

    override suspend fun countByCategory(categoryId: Long): Int =
        items.value.count { it.categoryId == categoryId }

    override suspend fun record(
        recurring: RecurringTransaction,
        dueDates: List<LocalDate>,
        createdAt: Instant
    ): List<Transaction> {
        val current = get(recurring.id) ?: return emptyList()
        if (dueDates.isEmpty() || !current.enabled) return emptyList()
        if (current.lastRecordedDate != recurring.lastRecordedDate) return emptyList()

        val transactions = dueDates.sorted().map {
            recurring.toTransaction(it, createdAt).copy(id = nextTransactionId++)
        }
        modify(recurring.id) { it.copy(lastRecordedDate = transactions.last().date) }
        recordedTransactions += transactions
        return transactions
    }

    override suspend fun markProcessed(
        recurring: RecurringTransaction,
        dueDates: List<LocalDate>
    ): Boolean {
        val current = get(recurring.id) ?: return false
        val newLast = dueDates.maxOrNull() ?: return false
        if (!current.enabled || current.lastRecordedDate != recurring.lastRecordedDate) return false
        modify(recurring.id) { it.copy(lastRecordedDate = newLast) }
        return true
    }

    private fun modify(id: Long, transform: (RecurringTransaction) -> RecurringTransaction) {
        items.update { list -> list.map { if (it.id == id) transform(it) else it } }
    }
}
