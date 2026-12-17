package com.namhs.cashnote.presentation.widget

import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/**
 * 위젯이 쓰는 값 (#113). 위젯은 Hilt가 주입해 주는 Android 클래스가 아니라서 여기서 꺼내 쓴다
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface ExpenseWidgetEntryPoint {
    fun expenseWidgetStateSource(): ExpenseWidgetStateSource

    fun expenseWidgetMonthScheduler(): ExpenseWidgetMonthScheduler
}
