package com.namhs.cashnote.domain.model

/**
 * 할부의 회차 거래를 만든다 (#307). 모두 카드 지출이고, 날짜는 [InstallmentCalculator.roundDate]로 정한다.
 *
 * @param amounts 1회차부터의 금액. 계산한 예상 금액이나 사용자가 고친 금액이고, 이자를 포함한다
 */
fun Installment.withRounds(
    amounts: List<Long>,
    categoryId: Long,
    memo: String = ""
): InstallmentWithRounds {
    require(InstallmentCalculator.canSplit(totalAmount, months)) {
        "나눌 수 없는 할부다: $totalAmount / $months"
    }
    require(amounts.size == months) { "회차 금액은 ${months}개여야 한다: ${amounts.size}" }
    require(amounts.all { it > 0 }) { "회차 금액은 0보다 커야 한다: $amounts" }

    val rounds = amounts.mapIndexed { index, amount ->
        val round = index + 1
        Transaction(
            amount = amount,
            type = TransactionType.EXPENSE,
            categoryId = categoryId,
            memo = memo,
            date = InstallmentCalculator.roundDate(firstDate, round),
            createdAt = createdAt,
            paymentMethod = PaymentMethod.CARD,
            installment = InstallmentRound(installmentId = id, round = round, months = months)
        )
    }
    return InstallmentWithRounds(installment = this, rounds = rounds)
}
