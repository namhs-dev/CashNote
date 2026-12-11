package com.namhs.cashnote.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.namhs.cashnote.domain.model.PaymentMethod
import com.namhs.cashnote.domain.model.TransactionType
import java.time.LocalDate

/**
 * 매달 같은 날 기록할 반복 거래 하나를 저장하는 Room Entity (#104). v7에서 추가했다.
 *
 * 원화만 다룬다. 반복 거래가 쓰는 카테고리는 삭제할 수 없다(RESTRICT).
 * 기록된 거래는 이 행을 참조하지 않으므로 반복 거래를 지워도 그대로 남는다.
 */
@Entity(
    tableName = "recurring_transactions",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["category_id"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index("category_id")]
)
data class RecurringTransactionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    /** 이름. 기록한 거래의 메모로 들어간다 */
    val name: String,
    /** 금액. 원 단위 정수. 금액 변동([amountVaries])이면 예상 금액이고, 0이면 비워 둔 것이다 */
    val amount: Long,
    /** 수입/지출 구분 */
    val type: TransactionType,
    /** 카테고리 id. categories.id를 참조하는 외래 키 */
    @ColumnInfo(name = "category_id")
    val categoryId: Long,
    @ColumnInfo(name = "payment_method")
    val paymentMethod: PaymentMethod,
    /** 결제일(1~31). 그 달에 없는 날이면 그 달 마지막 날에 기록한다 */
    @ColumnInfo(name = "day_of_month")
    val dayOfMonth: Int,
    /** 시작일. 이 날보다 앞선 결제일은 기록하지 않는다 */
    @ColumnInfo(name = "start_date")
    val startDate: LocalDate,
    /** 켜짐 여부. 꺼져 있으면 기록하지 않는다 */
    val enabled: Boolean,
    /**
     * 처리한 마지막 결제일. 기록했거나, 소급하지 않으려고 건너뛴 날이다. 아직 없으면 null.
     * 이 날짜가 있는 달까지는 다시 기록하지 않는다
     */
    @ColumnInfo(name = "last_recorded_date")
    val lastRecordedDate: LocalDate? = null,
    /**
     * 금액이 매달 바뀌는지. true면 결제일에 거래를 기록하지 않고 금액 입력을 요청한다.
     * v8에서 추가했고, 그 전에 등록한 반복 거래는 false(금액 고정)로 채운다
     */
    @ColumnInfo(name = "amount_varies", defaultValue = "0")
    val amountVaries: Boolean = false
)
