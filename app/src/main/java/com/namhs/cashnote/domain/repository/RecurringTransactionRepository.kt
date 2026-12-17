package com.namhs.cashnote.domain.repository

import com.namhs.cashnote.domain.model.PendingRecurringPayment
import com.namhs.cashnote.domain.model.RecurringTransaction
import com.namhs.cashnote.domain.model.Transaction
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

/** 반복 거래 저장과 결제일 거래 기록 (#104) */
interface RecurringTransactionRepository {
    /** 결제일 순서로, 같으면 등록 순서로 구독한다 */
    fun observeAll(): Flow<List<RecurringTransaction>>

    /** id로 조회한다. 없으면 null */
    suspend fun get(id: Long): RecurringTransaction?

    /** 켜진 반복 거래 */
    suspend fun getEnabled(): List<RecurringTransaction>

    /** 새로 추가하고 생성된 id를 반환한다. [RecurringTransaction.id]는 무시한다 */
    suspend fun add(recurring: RecurringTransaction): Long

    /** 내용을 바꾼다. 켜짐 여부와 마지막 기록일은 바꾸지 않는다 */
    suspend fun update(recurring: RecurringTransaction)

    /** 지운다. 이미 기록된 거래는 그대로 둔다 */
    suspend fun delete(recurring: RecurringTransaction)

    suspend fun setEnabled(id: Long, enabled: Boolean)

    /** [date]까지 처리한 것으로 표시한다. 이미 그보다 뒤까지 처리했으면 그대로 둔다 */
    suspend fun skipThrough(id: Long, date: LocalDate)

    /** 카테고리를 쓰는 반복 거래 수 */
    suspend fun countByCategory(categoryId: Long): Int

    /**
     * [dueDates]마다 거래를 기록하고 마지막 기록일을 가장 늦은 날짜로 바꾼다. 기록한 거래(id 포함)를 반환한다.
     *
     * [recurring]을 읽은 뒤 다른 실행이 먼저 기록했거나 꺼졌으면 아무것도 기록하지 않고 빈 목록을 반환한다.
     * 기록과 마지막 기록일 갱신은 한 트랜잭션이다.
     */
    suspend fun record(
        recurring: RecurringTransaction,
        dueDates: List<LocalDate>,
        createdAt: Instant
    ): List<Transaction>

    /**
     * 거래는 기록하지 않고 [dueDates]까지 처리한 것으로 표시하며, 결제일마다 입력 대기를 남긴다(#187).
     * 금액 변동 반복 거래에 쓴다.
     *
     * [record]와 같이, [recurring]을 읽은 뒤 다른 실행이 먼저 처리했거나 꺼졌으면 바꾸지 않고 false를 반환한다.
     * 처리 표시와 대기 추가는 한 트랜잭션이고, 같은 결제일의 대기는 하나만 남는다.
     */
    suspend fun markProcessed(recurring: RecurringTransaction, dueDates: List<LocalDate>): Boolean

    /**
     * 반복 거래 [recurringId]의 [dueDate] 입력 대기 결제를 [transaction]으로 기록하고 대기에서 뺀다(#187).
     * 저장한 거래의 id를 반환한다. [Transaction.id]는 무시한다.
     *
     * 대기가 이미 없어도 거래는 저장한다. 저장과 대기 삭제는 한 트랜잭션이다.
     */
    suspend fun recordPendingPayment(
        transaction: Transaction,
        recurringId: Long,
        dueDate: LocalDate
    ): Long

    /** 입력 대기 결제를 결제일이 오래된 순서로, 같으면 반복 거래 등록 순서로 구독한다 (#187) */
    fun observePendingPayments(): Flow<List<PendingRecurringPayment>>

    /** 입력 대기 결제 수 (#187) */
    fun observePendingPaymentCount(): Flow<Int>

    /** 가장 최근에 생긴 입력 대기의 id. 없으면 null (#187). 새 대기는 항상 이전보다 큰 id를 받는다 */
    fun observeLatestPendingPaymentId(): Flow<Long?>

    /** 반복 거래 [recurringId]의 입력 대기 결제 수 (#187) */
    suspend fun countPendingPayments(recurringId: Long): Int

    /**
     * [skipPendingPayment]로 뺀 입력 대기를 되돌린다 (#187).
     * 이미 있으면 그대로 두고, 그사이 반복 거래가 지워졌으면 오류 없이 아무것도 하지 않는다
     */
    suspend fun restorePendingPayment(recurringId: Long, dueDate: LocalDate)

    /** 반복 거래 [recurringId]의 [dueDate] 입력 대기 결제를 기록하지 않고 뺀다(#187). 없으면 아무것도 하지 않는다 */
    suspend fun skipPendingPayment(recurringId: Long, dueDate: LocalDate)
}
