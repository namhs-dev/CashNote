package com.namhs.cashnote.presentation.widget

import com.namhs.cashnote.domain.usecase.GetBudgetStatusUseCase
import com.namhs.cashnote.domain.usecase.GetMonthlySummaryUseCase
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock

/**
 * 위젯이 쓰는 UseCase (#113). 위젯은 Hilt가 주입해 주는 Android 클래스가 아니라서 여기서 꺼내 쓴다
 */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface ExpenseWidgetEntryPoint {
    fun getMonthlySummary(): GetMonthlySummaryUseCase

    fun getBudgetStatus(): GetBudgetStatusUseCase

    fun clock(): Clock
}
