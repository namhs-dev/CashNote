package com.namhs.cashnote.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate

/**
 * 카드 할부 한 건을 저장하는 Room Entity (#307). v11에서 추가했다.
 *
 * 회차마다 [TransactionEntity] 한 줄이 이 행을 참조한다. 합계는 회차 거래로만 내므로 이 테이블은 더하지 않는다.
 */
@Entity(tableName = "installments")
data class InstallmentEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    /** 산 금액. 원 단위 정수이고 이자는 포함하지 않는다 */
    @ColumnInfo(name = "total_amount")
    val totalAmount: Long,
    /** 할부 개월 수 */
    val months: Int,
    /** 연 이자율(%). 무이자면 null */
    @ColumnInfo(name = "interest_rate")
    val interestRate: BigDecimal? = null,
    /** 산 날. 1회차 날짜와 같다 */
    @ColumnInfo(name = "first_date")
    val firstDate: LocalDate,
    /** 생성 시각 */
    @ColumnInfo(name = "created_at")
    val createdAt: Instant
)
