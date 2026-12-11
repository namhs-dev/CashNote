package com.namhs.cashnote.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import com.namhs.cashnote.data.local.entity.RecurringTransactionEntity
import com.namhs.cashnote.data.local.entity.TransactionEntity
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.domain.model.TransactionType
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

/** 반복 거래 저장과 결제일 거래 기록 (#104) */
@Dao
interface RecurringTransactionDao {
    /** 결제일 순서로, 같으면 id 순서로 구독한다 */
    @Query("SELECT * FROM recurring_transactions ORDER BY day_of_month, id")
    fun observeAll(): Flow<List<RecurringTransactionEntity>>

    @Query("SELECT * FROM recurring_transactions WHERE id = :id")
    suspend fun getById(id: Long): RecurringTransactionEntity?

    @Query("SELECT * FROM recurring_transactions WHERE enabled = 1 ORDER BY id")
    suspend fun getEnabled(): List<RecurringTransactionEntity>

    /** 추가하고 생성된 id를 반환한다 */
    @Insert
    suspend fun insert(recurring: RecurringTransactionEntity): Long

    @Delete
    suspend fun delete(recurring: RecurringTransactionEntity)

    /** 내용만 바꾼다. 켜짐 여부와 마지막 기록일은 따로 바꾸므로 건드리지 않는다 */
    @Query(
        """
        UPDATE recurring_transactions SET
            name = :name, amount = :amount, type = :type, category_id = :categoryId,
            payment_method = :paymentMethod, day_of_month = :dayOfMonth, start_date = :startDate,
            amount_varies = :amountVaries
        WHERE id = :id
        """
    )
    suspend fun updateDetails(
        id: Long,
        name: String,
        amount: Long,
        type: TransactionType,
        categoryId: Long,
        paymentMethod: PaymentMethod,
        dayOfMonth: Int,
        startDate: LocalDate,
        amountVaries: Boolean
    )

    @Query("UPDATE recurring_transactions SET enabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    /** [date]까지 처리한 것으로 표시한다. 이미 그보다 뒤까지 처리했으면 그대로 둔다 */
    @Query(
        """
        UPDATE recurring_transactions SET last_recorded_date = :date
        WHERE id = :id AND (last_recorded_date IS NULL OR last_recorded_date < :date)
        """
    )
    suspend fun skipThrough(id: Long, date: LocalDate)

    /** 카테고리를 쓰는 반복 거래 수. 카테고리 삭제 전에 확인한다 */
    @Query("SELECT COUNT(*) FROM recurring_transactions WHERE category_id = :categoryId")
    suspend fun countByCategory(categoryId: Long): Int

    @Insert
    suspend fun insertTransactions(transactions: List<TransactionEntity>): List<Long>

    /**
     * 마지막 기록일이 [expectedLast]이고 켜져 있을 때만 [newLast]로 바꾼다. 바꾼 행 수를 반환한다.
     * `IS`는 null끼리도 같다고 본다
     */
    @Query(
        """
        UPDATE recurring_transactions SET last_recorded_date = :newLast
        WHERE id = :id AND enabled = 1 AND last_recorded_date IS :expectedLast
        """
    )
    suspend fun advanceLastRecorded(id: Long, expectedLast: LocalDate?, newLast: LocalDate): Int

    /**
     * 결제일 거래를 넣고 마지막 기록일을 [newLast]로 바꾼다. 넣은 거래의 id를 반환한다.
     *
     * 마지막 기록일이 계산할 때 본 값([expectedLast])과 다르면 다른 실행이 먼저 기록한 것이므로
     * 아무것도 넣지 않고 빈 목록을 반환한다. 꺼졌거나 지워졌을 때도 같다.
     * 갱신과 추가가 한 트랜잭션이라 같은 결제일이 두 번 기록되지 않는다.
     */
    @Transaction
    suspend fun record(
        id: Long,
        expectedLast: LocalDate?,
        newLast: LocalDate,
        transactions: List<TransactionEntity>
    ): List<Long> {
        if (advanceLastRecorded(id, expectedLast, newLast) == 0) return emptyList()
        return insertTransactions(transactions)
    }
}
