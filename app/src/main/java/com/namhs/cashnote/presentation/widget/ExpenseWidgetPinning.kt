package com.namhs.cashnote.presentation.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context

/**
 * 앱 안에서 홈 화면에 "이번 달 지출" 위젯을 바로 추가해 달라고 홈 앱에 요청한다 (#247).
 *
 * 홈 앱이 지원하면 홈 앱이 확인 창을 띄우고, 추가하거나 취소하는 것도 홈 앱이 처리한다.
 * 지원하지 않는 홈 앱이면 사용자가 직접 위젯 목록에서 추가해야 한다
 */
object ExpenseWidgetPinning {
    /** 지금 홈 앱이 위젯 바로 추가를 지원한다. 홈 앱을 바꾸면 달라질 수 있어 화면이 보일 때마다 확인한다 */
    fun isSupported(context: Context): Boolean =
        AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported

    /** 홈 앱에 위젯 추가를 요청한다. 홈 앱이 요청을 받지 않으면 false */
    fun request(context: Context): Boolean =
        AppWidgetManager.getInstance(context).requestPinAppWidget(
            ComponentName(context, ExpenseWidgetReceiver::class.java),
            null,
            null
        )
}
