package com.namhs.cashnote.data.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat

/**
 * 앱을 열지 않는 알림 버튼을 처리한다. 지금은 리마인더의 [오늘은 없음]이 알림을 닫는 데만 쓴다.
 *
 * manifest에서 exported=false라 이 앱의 PendingIntent로만 불린다.
 * 화면을 여는 버튼은 여기를 거치지 않는다(Android 12+는 알림에서 Receiver를 거쳐 Activity를 여는 것을 막는다).
 */
class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_DISMISS) return
        if (!intent.hasExtra(EXTRA_NOTIFICATION_ID)) return
        NotificationManagerCompat.from(context).cancel(intent.getIntExtra(EXTRA_NOTIFICATION_ID, 0))
    }

    companion object {
        /** [EXTRA_NOTIFICATION_ID] 알림을 닫는다 */
        const val ACTION_DISMISS = "com.namhs.cashnote.action.DISMISS_NOTIFICATION"
        const val EXTRA_NOTIFICATION_ID = "com.namhs.cashnote.extra.NOTIFICATION_ID"
    }
}
