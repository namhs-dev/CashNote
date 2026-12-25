package com.namhs.cashnote.data.local.dao

import androidx.room.ColumnInfo
import androidx.room.Embedded
import com.namhs.cashnote.data.local.entity.TransactionEntity

/**
 * 거래와 그 거래가 속한 할부의 개월 수 (#307). 테이블이 아니라 [TransactionDao] 조회 결과 모양이다.
 * "할부 2/3회"의 3은 installments에만 있어서 함께 읽는다
 */
data class TransactionWithInstallmentMonths(
    @Embedded
    val transaction: TransactionEntity,
    /** 할부 개월 수. 할부가 아닌 거래면 null */
    @ColumnInfo(name = "installment_months")
    val installmentMonths: Int?
)
