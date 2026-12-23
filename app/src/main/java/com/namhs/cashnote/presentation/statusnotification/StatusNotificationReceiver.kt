package com.namhs.cashnote.presentation.statusnotification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent

/**
 * 재부팅·기기 시계 변경·앱 업데이트 뒤 알림창 지출 요약을 다시 띄운다 (#261).
 *
 * 재부팅과 앱 업데이트 때는 시스템이 알림을 지우고, 시계가 바뀌면 다음 날 0시 예약이 어긋난다.
 * 여기서는 오래 일하지 않고 바로 도는 작업만 예약한다. 스위치 확인·다시 띄우기·다음 날 예약은 그 작업이 한다.
 * 앱 시간대는 Asia/Seoul로 고정이라 기기 시간대 변경은 받지 않는다
 */
class StatusNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in HANDLED_ACTIONS) return
        EntryPointAccessors.fromApplication(
            context.applicationContext,
            StatusNotificationEntryPoint::class.java
        ).statusNotificationDailyScheduler().refreshNow()
    }

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface StatusNotificationEntryPoint {
        fun statusNotificationDailyScheduler(): StatusNotificationDailyScheduler
    }

    private companion object {
        val HANDLED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED
        )
    }
}
