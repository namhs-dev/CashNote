package com.namhs.cashnote.domain.model

import java.time.Instant
import java.time.LocalDate

/**
 * 매달 같은 날 기록하는 반복 거래 (#104). 원화만 다룬다.
 *
 * 결제일이 되면 [name]을 메모로 한 거래가 결제일 날짜로 기록된다.
 */
data class RecurringTransaction(
    /** 0이면 아직 저장되지 않은 반복 거래 */
    val id: Long = 0,
    /** 이름. 기록한 거래의 메모로 들어간다 */
    val name: String,
    /** 금액. 원 단위 정수. 금액 변동([amountVaries])이면 예상 금액이고, 0이면 없다 */
    val amount: Long,
    val type: TransactionType,
    val categoryId: Long,
    val paymentMethod: PaymentMethod,
    /** 결제일(1~31). 그 달에 없는 날이면 그 달 마지막 날에 기록한다 */
    val dayOfMonth: Int,
    /** 시작일. 이 날보다 앞선 결제일은 기록하지 않는다 */
    val startDate: LocalDate,
    /** 켜짐 여부. 꺼져 있으면 기록하지 않는다 */
    val enabled: Boolean = true,
    /**
     * 처리한 마지막 결제일. 기록했거나, 소급하지 않으려고 건너뛴 날이다. 아직 없으면 null.
     * 이 날짜가 있는 달까지는 다시 기록하지 않는다
     */
    val lastRecordedDate: LocalDate? = null,
    /** 금액이 매달 바뀌는지. true면 결제일에 거래를 기록하지 않고 금액 입력을 요청한다 */
    val amountVaries: Boolean = false
) {
    init {
        require(dayOfMonth in 1..31) { "결제일은 1~31이어야 한다: $dayOfMonth" }
    }

    /** [date]에 기록할 거래. 외화는 없고, 메모는 이름이다 */
    fun toTransaction(date: LocalDate, createdAt: Instant): Transaction = Transaction(
        amount = amount,
        type = type,
        categoryId = categoryId,
        memo = name,
        date = date,
        createdAt = createdAt,
        paymentMethod = paymentMethod
    )
}
