package com.namhs.cashnote.domain.model

/**
 * 금액 목록을 정수 퍼센트로 나눈다 (#174). Android에 의존하지 않는 순수 함수다.
 *
 * 항목마다 따로 반올림하면 합이 99%나 101%가 되므로 "최대 나머지 방식"을 쓴다.
 * 모두 내림한 뒤, 100에서 모자란 만큼을 소수점 아래 나머지가 큰 항목부터 1씩 더한다.
 * 부동소수점 오차가 없도록 금액(Long) 정수 연산으로 몫과 나머지를 구한다.
 */
object PercentRounding {
    /**
     * [amounts]의 각 항목이 합계에서 차지하는 정수 퍼센트. 순서는 [amounts]와 같고 합은 100이다.
     *
     * - 나머지가 같으면 앞 항목이 먼저 1을 받는다. 금액이 큰 순서의 목록을 넘기면 결과가 항상 같다.
     * - 0인 항목은 0이다.
     * - 합이 0이면(빈 목록 포함) 모두 0이다.
     *
     * @param amounts 0 이상인 금액. 원 단위 최대 금액(999,999,999,999)에 100을 곱해도 Long 범위 안이다
     */
    fun largestRemainder(amounts: List<Long>): List<Int> {
        require(amounts.all { it >= 0 }) { "금액은 0 이상이어야 한다: $amounts" }
        val sum = amounts.sum()
        if (sum == 0L) return amounts.map { 0 }

        val floors = amounts.map { (it * 100 / sum).toInt() }
        val remainders = amounts.map { it * 100 % sum }
        val shortage = 100 - floors.sum()
        // 나머지가 큰 순서, 같으면 앞 항목 순서
        val bonusIndices = amounts.indices
            .sortedWith(compareByDescending<Int> { remainders[it] }.thenBy { it })
            .take(shortage)
            .toSet()
        return floors.mapIndexed { index, floor -> if (index in bonusIndices) floor + 1 else floor }
    }
}
