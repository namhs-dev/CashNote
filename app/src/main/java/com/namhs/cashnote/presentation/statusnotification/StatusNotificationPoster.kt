package com.namhs.cashnote.presentation.statusnotification

import android.Manifest
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.namhs.cashnote.R
import com.namhs.cashnote.data.notification.NotificationChannels
import com.namhs.cashnote.presentation.navigation.AppLaunchIntents
import com.namhs.cashnote.presentation.navigation.AppLaunchTarget
import com.namhs.cashnote.presentation.widget.ExpenseWidgetState
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** 알림창 지출 요약을 띄우고 지운다 (#261). 테스트에서 바꿔 끼우려고 나눈다 */
interface StatusNotificationPoster {
    /** 알림창에 지금 떠 있는지. 사용자가 밀어서 지웠으면 false */
    fun isShowing(): Boolean

    /** [state]로 띄운다. 이미 떠 있으면 내용만 바뀐다. 알림을 보낼 수 없으면 아무 일도 없다 */
    fun post(state: ExpenseWidgetState)

    fun cancel()
}

/**
 * 일반 알림으로 띄운다. 포그라운드 서비스가 아니라 사용자가 밀어서 지울 수 있다(setOngoing을 쓰지 않는다).
 * 지운 것을 감지해 되살리지도 않는다(deleteIntent 없음)
 */
class AndroidStatusNotificationPoster @Inject constructor(
    @ApplicationContext private val context: Context
) : StatusNotificationPoster {
    private val manager = NotificationManagerCompat.from(context)

    override fun isShowing(): Boolean {
        val systemManager = context.getSystemService(NotificationManager::class.java)
            ?: return false
        return systemManager.activeNotifications.any { it.id == STATUS_ID && it.tag == null }
    }

    override fun post(state: ExpenseWidgetState) {
        if (!canPost()) return
        val content = statusNotificationContent(context, state)
        // 휴대폰 잠금화면에서는 금액이 없는 문구만 보인다(보안 잠금일 때). 예산 알림과 같은 방식
        val publicVersion = NotificationCompat.Builder(context, NotificationChannels.STATUS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.notification_status_public_title))
            .setContentText(context.getString(R.string.notification_budget_public_text))
            .build()
        val notification = NotificationCompat.Builder(context, NotificationChannels.STATUS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(content.title)
            .setContentText(content.text)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            // 내용을 고칠 때마다 다시 울리거나 시각이 바뀌어 보이지 않게 한다
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setContentIntent(openHomeIntent())
            // 요약 알림이라 본문을 눌러도 남겨 둔다. 사용자가 밀어서 지울 때만 사라진다
            .setAutoCancel(false)
            .addAction(
                0,
                context.getString(R.string.notification_action_record),
                recordIntent()
            )
            .build()
        manager.notify(STATUS_ID, notification)
    }

    override fun cancel() {
        manager.cancel(STATUS_ID)
    }

    /** Android 13+에서 권한이 없거나, 사용자가 앱 알림을 꺼 두었으면 보내지 않는다 (AndroidNotifier와 같은 확인) */
    private fun canPost(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return manager.areNotificationsEnabled()
    }

    private fun openHomeIntent(): PendingIntent = PendingIntent.getActivity(
        context,
        REQUEST_OPEN_HOME,
        AppLaunchIntents.createHome(context),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    // 알림 id를 넘기지 않는다. 넘기면 MainActivity가 화면을 연 뒤 이 알림을 닫는다
    private fun recordIntent(): PendingIntent = PendingIntent.getActivity(
        context,
        REQUEST_RECORD,
        AppLaunchIntents.create(context, AppLaunchTarget.NEW_TRANSACTION),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    private companion object {
        /** AndroidNotifier의 알림 id(1~4)와 겹치지 않게 둔다 */
        const val STATUS_ID = 5

        // PendingIntent requestCode. AndroidNotifier가 MainActivity에 쓰는 값(0~4)과 겹치지 않게 둔다
        const val REQUEST_OPEN_HOME = 10
        const val REQUEST_RECORD = 11
    }
}
