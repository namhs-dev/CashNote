package com.namhs.cashnote.presentation.widget

import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver

/** 시스템이 보내는 위젯 추가·갱신 요청을 받아 [ExpenseWidget]을 그린다 (#113) */
class ExpenseWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ExpenseWidget()
}
