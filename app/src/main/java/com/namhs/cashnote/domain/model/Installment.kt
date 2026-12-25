package com.namhs.cashnote.domain.model

import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate

/** 카드 할부 한 건 (#307). 매달의 지출은 회차 거래([InstallmentWithRounds.rounds])에 있다 */
data class Installment(
    /** 0이면 아직 저장되지 않은 할부 */
    val id: Long = 0,
    /** 산 금액. 원 단위 정수이고 이자는 포함하지 않는다 */
    val totalAmount: Long,
    /** 할부 개월 수 */
    val months: Int,
    /** 연 이자율(%). 무이자면 null */
    val interestRate: BigDecimal? = null,
    /** 산 날. 1회차 날짜와 같다 */
    val firstDate: LocalDate,
    /** 생성 시각 */
    val createdAt: Instant
)

/** 할부와 회차 거래 전체 */
data class InstallmentWithRounds(
    val installment: Installment,
    /** 1회차부터 순서대로. 금액에는 이자가 포함된다 */
    val rounds: List<Transaction>
)

/** 거래가 할부의 몇 번째 회차인지. "할부 2/3회"면 [round]가 2, [months]가 3이다 */
data class InstallmentRound(
    val installmentId: Long,
    /** 회차. 1부터 */
    val round: Int,
    /** 할부 개월 수 */
    val months: Int
)
