package com.namhs.cashnote.data.notification

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.namhs.cashnote.MainActivity
import com.namhs.cashnote.R
import com.namhs.cashnote.domain.model.BudgetLevel
import com.namhs.cashnote.domain.repository.Notifier
import com.namhs.cashnote.presentation.navigation.AppLaunchIntents
import com.namhs.cashnote.presentation.navigation.AppLaunchTarget
import dagger.hilt.android.qualifiers.ApplicationContext
import java.text.NumberFormat
import java.util.Locale
import javax.inject.Inject

/** 시스템 알림으로 표시한다. 본문을 누르면 앱 첫 화면, 버튼은 필요한 화면을 바로 연다 */
class AndroidNotifier @Inject constructor(@ApplicationContext private val context: Context) :
    Notifier {
    private val manager = NotificationManagerCompat.from(context)

    override fun showReminder() {
        val notification = NotificationCompat.Builder(context, NotificationChannels.REMINDER)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.notification_reminder_title))
            .setContentText(context.getString(R.string.notification_reminder_text))
            .setContentIntent(openAppIntent())
            .setAutoCancel(true)
            .addAction(
                0,
                context.getString(R.string.notification_action_record),
                openScreenIntent(AppLaunchTarget.NEW_TRANSACTION, REMINDER_ID, REQUEST_RECORD)
            )
            .addAction(
                0,
                context.getString(R.string.notification_action_skip_today),
                dismissIntent(REMINDER_ID, REQUEST_SKIP_TODAY)
            )
            .build()
        notifyIfAllowed(REMINDER_ID, notification)
    }

    override fun showBudgetAlert(level: BudgetLevel, budget: Long, spent: Long) {
        val titleRes = when (level) {
            BudgetLevel.NORMAL -> return
            BudgetLevel.WARNING -> R.string.notification_budget_warning_title
            BudgetLevel.EXCEEDED -> R.string.notification_budget_exceeded_title
        }
        val format = NumberFormat.getNumberInstance(Locale.KOREA)
        val text = context.getString(
            R.string.notification_budget_text,
            format.format(spent),
            format.format(budget)
        )
        // 잠금화면에서는 금액과 예산 단계가 없는 문구만 보인다(보안 잠금일 때)
        val publicVersion = NotificationCompat.Builder(context, NotificationChannels.BUDGET)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.notification_budget_public_title))
            .setContentText(context.getString(R.string.notification_budget_public_text))
            .build()
        val notification = NotificationCompat.Builder(context, NotificationChannels.BUDGET)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(titleRes))
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .setContentIntent(openAppIntent())
            .setAutoCancel(true)
            .addAction(
                0,
                context.getString(R.string.notification_action_view_statistics),
                openScreenIntent(AppLaunchTarget.STATISTICS, BUDGET_ID, REQUEST_VIEW_STATISTICS)
            )
            .build()
        // 같은 id라 80% 알림이 남아 있으면 100% 알림이 그 자리를 바꾼다
        notifyIfAllowed(BUDGET_ID, notification)
    }

    private fun openAppIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            REQUEST_OPEN_APP,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    /**
     * [target] 화면을 여는 버튼. Activity를 직접 연다(Android 12+는 Receiver를 거쳐 여는 것을 막는다).
     * 버튼은 눌러도 알림이 저절로 닫히지 않아서, [notificationId]를 넘겨 MainActivity가 닫게 한다
     */
    private fun openScreenIntent(
        target: AppLaunchTarget,
        notificationId: Int,
        requestCode: Int
    ): PendingIntent = PendingIntent.getActivity(
        context,
        requestCode,
        AppLaunchIntents.create(context, target, notificationId),
        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
    )

    /** 앱을 열지 않고 [notificationId] 알림만 닫는 버튼 */
    private fun dismissIntent(notificationId: Int, requestCode: Int): PendingIntent {
        val intent = Intent(context, NotificationActionReceiver::class.java).apply {
            action = NotificationActionReceiver.ACTION_DISMISS
            putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notificationId)
        }
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    /** Android 13+에서 권한이 없거나, 사용자가 앱 알림을 꺼 두었으면 보내지 않는다 */
    private fun notifyIfAllowed(id: Int, notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        if (!manager.areNotificationsEnabled()) return
        manager.notify(id, notification)
    }

    private companion object {
        const val REMINDER_ID = 1
        const val BUDGET_ID = 2

        // PendingIntent requestCode. 같은 대상(Activity 또는 Receiver)에 같은 값을 쓰면
        // FLAG_UPDATE_CURRENT로 서로 덮어쓰므로 버튼마다 다르게 둔다
        const val REQUEST_OPEN_APP = 0
        const val REQUEST_RECORD = 1
        const val REQUEST_SKIP_TODAY = 2
        const val REQUEST_VIEW_STATISTICS = 3
    }
}
