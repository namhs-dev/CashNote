package com.namhs.cashnote.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

/**
 * 금액 입력을 기다리는 금액 변동 반복 거래의 결제 하나 (#187). v9에서 추가했다.
 *
 * 결제일을 처리할 때 생기고, 금액을 입력해 기록하거나 건너뛰면 지운다.
 * 같은 결제가 두 번 생기지 않게 (반복 거래, 결제일)이 유일하다.
 * 반복 거래를 지우면 함께 지워지고(CASCADE), 끄거나 금액 고정으로 바꿔도 남는다.
 */
@Entity(
    tableName = "recurring_pending_payments",
    foreignKeys = [
        ForeignKey(
            entity = RecurringTransactionEntity::class,
            parentColumns = ["id"],
            childColumns = ["recurring_id"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    // recurring_id가 앞이라 외래 키 조회에도 이 인덱스를 쓴다
    indices = [Index(value = ["recurring_id", "due_date"], unique = true)]
)
data class RecurringPendingPaymentEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    /** 반복 거래 id. recurring_transactions.id를 참조하는 외래 키 */
    @ColumnInfo(name = "recurring_id")
    val recurringId: Long,
    /** 결제일 */
    @ColumnInfo(name = "due_date")
    val dueDate: LocalDate
)
