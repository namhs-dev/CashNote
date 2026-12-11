package com.namhs.cashnote.domain.repository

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
     * 거래는 기록하지 않고 [dueDates]까지 처리한 것으로만 표시한다. 금액 변동 반복 거래에 쓴다.
     *
     * [record]와 같이, [recurring]을 읽은 뒤 다른 실행이 먼저 처리했거나 꺼졌으면 바꾸지 않고 false를 반환한다.
     */
    suspend fun markProcessed(recurring: RecurringTransaction, dueDates: List<LocalDate>): Boolean
}
