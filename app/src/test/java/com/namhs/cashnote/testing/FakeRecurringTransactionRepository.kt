package com.namhs.cashnote.testing

import com.namhs.cashnote.domain.model.PendingRecurringPayment
import com.namhs.cashnote.domain.model.RecurringAmountRequest
import com.namhs.cashnote.domain.model.RecurringTransaction
import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.repository.RecurringTransactionRepository
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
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

    /** [record]·[recordPendingPayment]로 기록한 거래 */
    val recordedTransactions = mutableListOf<Transaction>()

    /** 입력 대기 결제. 실제 DB처럼 같은 (반복 거래, 결제일)은 하나뿐이고, 반복 거래를 지우면 함께 지워진다 */
    val pendingPayments = MutableStateFlow<Set<RecurringAmountRequest>>(emptySet())

    private var nextId = (initial.maxOfOrNull { it.id } ?: 0) + 1
    private var nextTransactionId = 1L

    // 입력 대기의 행 id. 실제 DB처럼 새로 넣을 때마다 커지고 지운 번호는 다시 쓰지 않는다
    private val pendingIds = mutableMapOf<RecurringAmountRequest, Long>()
    private var nextPendingId = 1L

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
        removePending { it.recurringId == recurring.id }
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
        addPending(dueDates.map { RecurringAmountRequest(recurring.id, it) })
        return true
    }

    override suspend fun recordPendingPayment(
        transaction: Transaction,
        recurringId: Long,
        dueDate: LocalDate
    ): Long {
        failure?.let { throw it }
        val saved = transaction.copy(id = nextTransactionId++)
        recordedTransactions += saved
        removePending { it == RecurringAmountRequest(recurringId, dueDate) }
        return saved.id
    }

    override fun observePendingPayments(): Flow<List<PendingRecurringPayment>> =
        combine(pendingPayments, items) { pending, recurringList ->
            val recurringById = recurringList.associateBy { it.id }
            val ordered = pending.sortedWith(
                compareBy<RecurringAmountRequest> { it.dueDate }.thenBy { it.recurringId }
            )
            ordered.mapNotNull { request ->
                recurringById[request.recurringId]?.let {
                    PendingRecurringPayment(it, request.dueDate)
                }
            }
        }

    override fun observePendingPaymentCount(): Flow<Int> = pendingPayments.map { it.size }

    override suspend fun skipPendingPayment(recurringId: Long, dueDate: LocalDate) {
        failure?.let { throw it }
        removePending { it == RecurringAmountRequest(recurringId, dueDate) }
    }

    override fun observeLatestPendingPaymentId(): Flow<Long?> = pendingPayments.map { set ->
        // 테스트가 pendingPayments에 직접 넣은 대기는 처음 볼 때 id를 받는다
        set.maxOfOrNull { pendingIds.getOrPut(it) { nextPendingId++ } }
    }

    override suspend fun countPendingPayments(recurringId: Long): Int =
        pendingPayments.value.count { it.recurringId == recurringId }

    override suspend fun restorePendingPayment(recurringId: Long, dueDate: LocalDate) {
        failure?.let { throw it }
        // 실제 DAO처럼 반복 거래가 지워졌으면 아무것도 하지 않는다
        if (get(recurringId) == null) return
        addPending(listOf(RecurringAmountRequest(recurringId, dueDate)))
    }

    /** 실제 DB처럼 없던 대기만 넣고, 넣을 때마다 이전보다 큰 id를 준다 */
    private fun addPending(requests: List<RecurringAmountRequest>) {
        val added = requests.filterNot { it in pendingPayments.value }
        added.forEach { pendingIds[it] = nextPendingId++ }
        pendingPayments.update { it + added }
    }

    /** 지운 대기의 id는 다시 쓰지 않는다(AUTOINCREMENT) */
    private fun removePending(predicate: (RecurringAmountRequest) -> Boolean) {
        val removed = pendingPayments.value.filter(predicate).toSet()
        removed.forEach { pendingIds.remove(it) }
        pendingPayments.update { it - removed }
    }

    private fun modify(id: Long, transform: (RecurringTransaction) -> RecurringTransaction) {
        items.update { list -> list.map { if (it.id == id) transform(it) else it } }
    }
}
