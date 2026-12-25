package com.namhs.cashnote.domain.model

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/** 할부 한 회차에 내는 돈 (#307) */
data class InstallmentPayment(
    val principal: Long,
    /** 이자. 무이자면 0 */
    val interest: Long
) {
    /** 그 달 지출로 잡는 금액 */
    val amount: Long get() = principal + interest
}

/**
 * 할부 회차별 금액과 날짜 계산 (#307). Android에 의존하지 않는 순수 함수다.
 *
 * - 원금은 개월 수로 똑같이 나누고, 나누어떨어지지 않는 끝전은 1회차에 더한다.
 * - 이자는 회차마다 남은 원금 × 연 이자율 ÷ 12이고, 원 미만은 버린다.
 *   카드사마다 날짜 수로 계산하는 등 방식이 달라 명세서와 조금 다를 수 있는 예상 금액이다.
 */
object InstallmentCalculator {
    const val MIN_MONTHS = 2
    const val MAX_MONTHS = 60

    /** 입력받는 연 이자율(%) 상한. 카드 할부 수수료는 법정 최고금리를 넘지 않으므로 더 크면 오타로 본다 */
    val MAX_INTEREST_RATE: BigDecimal = BigDecimal(20)

    // 연 이자율(%)을 한 달 비율로 바꿀 때 나누는 값: 100(퍼센트) × 12(개월)
    private val MONTHLY_RATE_DIVISOR = BigDecimal(1_200)

    /** 개월 수가 범위 안이고 회차마다 원금이 1원 이상인지 */
    fun canSplit(totalAmount: Long, months: Int): Boolean =
        months in MIN_MONTHS..MAX_MONTHS && totalAmount >= months

    /** 유이자로 입력할 수 있는 이자율인지. 0보다 크고 [MAX_INTEREST_RATE] 이하 */
    fun isValidInterestRate(rate: BigDecimal): Boolean =
        rate.signum() > 0 && rate <= MAX_INTEREST_RATE

    /**
     * 1회차부터 순서대로 회차별 금액을 계산한다. 원금의 합은 항상 [totalAmount]와 같다.
     *
     * @param interestRate 연 이자율(%). 무이자면 null
     */
    fun payments(
        totalAmount: Long,
        months: Int,
        interestRate: BigDecimal? = null
    ): List<InstallmentPayment> {
        require(canSplit(totalAmount, months)) { "나눌 수 없는 할부다: $totalAmount / $months" }
        require(interestRate == null || interestRate.signum() >= 0) {
            "이자율은 0 이상이어야 한다: $interestRate"
        }

        val base = totalAmount / months
        val remainder = totalAmount % months
        var balance = totalAmount
        return List(months) { index ->
            val principal = if (index == 0) base + remainder else base
            val interest = interestRate?.let { monthlyInterest(balance, it) } ?: 0
            balance -= principal
            InstallmentPayment(principal = principal, interest = interest)
        }
    }

    /**
     * [round]회차 날짜. 산 날([firstDate])의 [round] - 1개월 뒤이고, 그 달에 없는 날이면 그 달 마지막 날이다.
     * 앞 회차가 아니라 산 날에서 바로 계산하므로 31일에 사면 2월은 28일, 3월은 다시 31일이다.
     */
    fun roundDate(firstDate: LocalDate, round: Int): LocalDate {
        require(round >= 1) { "회차는 1부터다: $round" }
        return firstDate.plusMonths(round - 1L)
    }

    private fun monthlyInterest(balance: Long, interestRate: BigDecimal): Long =
        BigDecimal(balance).multiply(interestRate)
            .divide(MONTHLY_RATE_DIVISOR, 0, RoundingMode.DOWN)
            .toLong()
}
