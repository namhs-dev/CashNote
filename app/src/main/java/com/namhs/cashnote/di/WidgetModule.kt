package com.namhs.cashnote.di

import com.namhs.cashnote.presentation.widget.ExpenseWidgetUpdater
import com.namhs.cashnote.presentation.widget.GlanceExpenseWidgetUpdater
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** 홈 화면 위젯을 다시 그리는 구현을 연결한다 (#113) */
@Module
@InstallIn(SingletonComponent::class)
abstract class WidgetModule {
    @Binds
    abstract fun bindExpenseWidgetUpdater(impl: GlanceExpenseWidgetUpdater): ExpenseWidgetUpdater
}
