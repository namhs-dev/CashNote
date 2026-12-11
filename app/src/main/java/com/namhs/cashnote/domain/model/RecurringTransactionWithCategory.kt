package com.namhs.cashnote.domain.model

/** 목록 표시용: 반복 거래와 그 카테고리 (#104) */
data class RecurringTransactionWithCategory(
    val recurring: RecurringTransaction,
    val category: Category
)
