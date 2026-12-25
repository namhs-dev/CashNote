package com.namhs.cashnote.domain.model

import java.time.Instant
import java.time.LocalDate

/**
 * 거래 한 건.
 *
 * 카테고리는 id만 가진다. 화면에 필요한 카테고리 정보는 UseCase에서 붙인다.
 */
data class Transaction(
    /** 0이면 아직 저장되지 않은 거래 */
    val id: Long = 0,
    /** 금액. 원 단위 정수. 외화 거래도 원화로 환산한 금액을 담아 합계·통계에 그대로 쓴다 */
    val amount: Long,
    val type: TransactionType,
    val categoryId: Long,
    /** 메모. 입력하지 않으면 빈 문자열 */
    val memo: String = "",
    /** 거래일 */
    val date: LocalDate,
    /** 생성 시각 */
    val createdAt: Instant,
    /** 외화 거래의 원금액과 적용 환율. 원화 거래면 null */
    val foreign: ForeignAmount? = null,
    /**
     * 결제수단. 기본값은 결제수단을 기록하기 전에 저장한 거래와 같은 [PaymentMethod.OTHER]다.
     * 새 거래 입력 화면은 카드로 시작한다
     */
    val paymentMethod: PaymentMethod = PaymentMethod.OTHER,
    /** 할부의 몇 번째 회차인지. 할부가 아니면 null (#307) */
    val installment: InstallmentRound? = null
)
