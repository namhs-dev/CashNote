package com.namhs.cashnote.presentation.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import dagger.hilt.android.EntryPointAccessors

/**
 * 시스템이 보내는 위젯 추가·갱신 요청을 받아 [ExpenseWidget]을 그린다 (#113).
 *
 * 위젯이 있는 동안 달 바뀜 작업을 예약해 두고, 마지막 위젯을 지우면 취소한다.
 * 기기 시계가 바뀌면(TIME_SET) 바로 다시 그리고 예약 시각도 다시 계산한다.
 * 앱 시간대는 Asia/Seoul로 고정이라 기기 시간대 변경은 받지 않는다
 */
class ExpenseWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ExpenseWidget()

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        monthScheduler(context).schedule()
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        monthScheduler(context).cancel()
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == Intent.ACTION_TIME_CHANGED) {
            monthScheduler(context).refreshNow()
        }
    }

    private fun monthScheduler(context: Context): ExpenseWidgetMonthScheduler =
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            ExpenseWidgetEntryPoint::class.java
        ).expenseWidgetMonthScheduler()
}
