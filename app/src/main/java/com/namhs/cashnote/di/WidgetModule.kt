package com.namhs.cashnote.di

import com.namhs.cashnote.presentation.statusnotification.AndroidStatusNotificationPoster
import com.namhs.cashnote.presentation.statusnotification.StatusNotificationDailyScheduler
import com.namhs.cashnote.presentation.statusnotification.StatusNotificationPoster
import com.namhs.cashnote.presentation.statusnotification.WorkStatusNotificationDailyScheduler
import com.namhs.cashnote.presentation.widget.ExpenseWidgetUpdater
import com.namhs.cashnote.presentation.widget.GlanceExpenseWidgetUpdater
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** 홈 화면 위젯을 다시 그리는 구현(#113)과, 같은 값을 쓰는 알림창 지출 요약(#261)을 연결한다 */
@Module
@InstallIn(SingletonComponent::class)
abstract class WidgetModule {
    @Binds
    abstract fun bindExpenseWidgetUpdater(impl: GlanceExpenseWidgetUpdater): ExpenseWidgetUpdater

    @Binds
    abstract fun bindStatusNotificationPoster(
        impl: AndroidStatusNotificationPoster
    ): StatusNotificationPoster

    @Binds
    abstract fun bindStatusNotificationDailyScheduler(
        impl: WorkStatusNotificationDailyScheduler
    ): StatusNotificationDailyScheduler
}
