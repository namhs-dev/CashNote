package com.namhs.cashnote.domain.model

/** 한 카테고리의 월 지출과 전체 지출 중 비율 */
data class CategoryExpense(
    val category: Category,
    /** 지출 합계. 원 단위 */
    val amount: Long,
    /** 전체 지출 중 비율. 0~1, 한 달 목록의 비율을 모두 더하면 1이다. 차트 각도처럼 정확한 값이 필요할 때 쓴다 */
    val ratio: Float,
    /**
     * 화면에 보여 줄 정수 퍼센트. 0~100, 한 달 목록을 모두 더하면 100이다 (#174).
     * 항목마다 반올림하지 않고 [PercentRounding.largestRemainder]로 나눈다
     */
    val percent: Int
)
