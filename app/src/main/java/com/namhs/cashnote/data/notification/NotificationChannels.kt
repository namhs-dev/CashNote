package com.namhs.cashnote.data.notification

import android.content.Context
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationManagerCompat
import com.namhs.cashnote.R

/**
 * 앱의 알림 채널. 사용자는 시스템 설정에서 채널별로 알림을 끄거나 소리를 바꿀 수 있다.
 *
 * 채널 id는 한 번 만들면 바꾸지 않는다. 바꾸면 사용자가 정한 채널 설정이 사라진다.
 */
object NotificationChannels {
    const val REMINDER = "reminder"
    const val BUDGET = "budget"
    const val RECURRING = "recurring"
    const val STATUS = "status"

    /** 앱 시작 시 호출한다. 이미 있으면 이름·설명만 갱신된다 */
    fun create(context: Context) {
        val reminder = NotificationChannelCompat.Builder(
            REMINDER,
            NotificationManagerCompat.IMPORTANCE_DEFAULT
        )
            .setName(context.getString(R.string.notification_channel_reminder))
            .setDescription(context.getString(R.string.notification_channel_reminder_description))
            .build()
        // 예산 초과는 바로 알아야 하므로 헤드업으로 띄운다
        val budget = NotificationChannelCompat.Builder(
            BUDGET,
            NotificationManagerCompat.IMPORTANCE_HIGH
        )
            .setName(context.getString(R.string.notification_channel_budget))
            .setDescription(context.getString(R.string.notification_channel_budget_description))
            .build()
        // 반복 거래 기록·금액 입력 요청 (#104). 리마인더처럼 급하지 않아 기본 중요도로 둔다
        val recurring = NotificationChannelCompat.Builder(
            RECURRING,
            NotificationManagerCompat.IMPORTANCE_DEFAULT
        )
            .setName(context.getString(R.string.notification_channel_recurring))
            .setDescription(context.getString(R.string.notification_channel_recurring_description))
            .build()
        // 알림창 지출 요약 (#261). 내용이 자주 바뀌는 상태 표시라 소리·진동 없이 조용히 둔다
        val status = NotificationChannelCompat.Builder(
            STATUS,
            NotificationManagerCompat.IMPORTANCE_LOW
        )
            .setName(context.getString(R.string.notification_channel_status))
            .setDescription(context.getString(R.string.notification_channel_status_description))
            .build()
        NotificationManagerCompat.from(context).createNotificationChannelsCompat(
            listOf(reminder, budget, recurring, status)
        )
    }
}
