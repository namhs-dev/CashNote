package com.namhs.cashnote.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.namhs.cashnote.data.local.entity.TransactionEntity
import com.namhs.cashnote.domain.model.TransactionType
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

@Dao
interface TransactionDao {
    /**
     * [start] 이상 [endExclusive] 미만 날짜의 거래를 최신순으로 구독한다.
     * 월 → 날짜 범위 변환은 Repository에서 한다. 할부 회차에는 할부 개월 수를 붙인다 (#307).
     */
    @Query(
        """
        SELECT t.*, i.months AS installment_months FROM transactions t
        LEFT JOIN installments i ON i.id = t.installment_id
        WHERE t.date >= :start AND t.date < :endExclusive
        ORDER BY t.date DESC, t.created_at DESC, t.id DESC
        """
    )
    fun observeByDateRange(
        start: LocalDate,
        endExclusive: LocalDate
    ): Flow<List<TransactionWithInstallmentMonths>>

    /**
     * [start] 이상 [endExclusive] 미만 날짜의 거래를 유형별로 합산해 구독한다.
     * 거래가 없는 유형은 결과에 나오지 않는다.
     */
    @Query(
        """
        SELECT type, SUM(amount) AS total FROM transactions
        WHERE date >= :start AND date < :endExclusive
        GROUP BY type
        """
    )
    fun observeTotalsByType(start: LocalDate, endExclusive: LocalDate): Flow<List<TypeTotal>>

    /**
     * [start] 이상 [endExclusive] 미만 날짜의 [type] 거래를 카테고리별로 합산해 구독한다.
     * 금액이 큰 순서로, 같으면 카테고리 id 순서로 정렬한다.
     */
    @Query(
        """
        SELECT category_id AS categoryId, SUM(amount) AS total FROM transactions
        WHERE type = :type AND date >= :start AND date < :endExclusive
        GROUP BY category_id
        ORDER BY total DESC, category_id ASC
        """
    )
    fun observeTotalsByCategory(
        type: TransactionType,
        start: LocalDate,
        endExclusive: LocalDate
    ): Flow<List<CategoryTotal>>

    /** id로 거래 하나를 조회한다. 없으면 null */
    @Query(
        """
        SELECT t.*, i.months AS installment_months FROM transactions t
        LEFT JOIN installments i ON i.id = t.installment_id
        WHERE t.id = :id
        """
    )
    suspend fun getById(id: Long): TransactionWithInstallmentMonths?

    /** 거래를 추가하고 생성된 id를 반환한다. */
    @Insert
    suspend fun insert(transaction: TransactionEntity): Long

    @Update
    suspend fun update(transaction: TransactionEntity)

    /** 실행 취소 시 다시 넣을 수 있도록 Entity 전체를 받는다. */
    @Delete
    suspend fun delete(transaction: TransactionEntity)

    /** 카테고리를 쓰는 거래 수. 카테고리 삭제 전에 확인한다. */
    @Query("SELECT COUNT(*) FROM transactions WHERE category_id = :categoryId")
    suspend fun countByCategory(categoryId: Long): Int

    /** 거래가 1건이라도 있는지. 기존 사용자 판단에 쓴다 */
    @Query("SELECT EXISTS(SELECT 1 FROM transactions)")
    suspend fun hasAny(): Boolean
}
