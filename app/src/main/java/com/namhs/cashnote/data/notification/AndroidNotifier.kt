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
import com.namhs.cashnote.domain.model.RecurringTransaction
import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.domain.repository.Notifier
import com.namhs.cashnote.presentation.navigation.AppLaunchIntents
import com.namhs.cashnote.presentation.navigation.AppLaunchRequest
import com.namhs.cashnote.presentation.navigation.AppLaunchTarget
import dagger.hilt.android.qualifiers.ApplicationContext
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.inject.Inject

/**
 * 시스템 알림으로 표시한다. 본문을 누르면 앱 첫 화면, 버튼은 필요한 화면을 바로 연다.
 * 반복 거래 알림은 본문을 누르면 기록한 거래 수정 화면이나 채워진 입력 화면을 연다 (#104)
 */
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

    override fun showBudgetAlert(
        level: BudgetLevel,
        budget: Long,
        spent: Long,
        hideAmount: Boolean
    ) {
        val titleRes = when (level) {
            BudgetLevel.NORMAL -> return
            BudgetLevel.WARNING -> R.string.notification_budget_warning_title
            BudgetLevel.EXCEEDED -> R.string.notification_budget_exceeded_title
        }
        // 앱 잠금 중이면 휴대폰을 푼 뒤의 알림창에서도 금액을 보이지 않는다 (#206)
        val text = if (hideAmount) {
            context.getString(R.string.notification_budget_text_hidden)
        } else {
            val format = NumberFormat.getNumberInstance(Locale.KOREA)
            context.getString(
                R.string.notification_budget_text,
                format.format(spent),
                format.format(budget)
            )
        }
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

    override fun showRecurringRecorded(recorded: List<Transaction>, hideAmount: Boolean) {
        val first = recorded.firstOrNull() ?: return
        val (title, text, contentIntent) = if (recorded.size == 1) {
            val date = first.date.format(dateFormatter())
            // 한 건이면 그 거래 수정 화면을 열어 금액을 바로 고칠 수 있게 한다
            Triple(
                context.getString(R.string.notification_recurring_recorded_title),
                // 앱 잠금 중이면 금액은 빼고 이름·날짜만 보인다 (#206)
                if (hideAmount) {
                    context.getString(
                        R.string.notification_recurring_recorded_text_hidden,
                        first.memo,
                        date
                    )
                } else {
                    context.getString(
                        R.string.notification_recurring_recorded_text,
                        first.memo,
                        signedAmount(first),
                        date
                    )
                },
                launchIntent(
                    AppLaunchRequest(AppLaunchTarget.EDIT_TRANSACTION, transactionId = first.id),
                    REQUEST_RECURRING_RECORDED
                )
            )
        } else {
            Triple(
                context.getString(
                    R.string.notification_recurring_recorded_many_title,
                    recorded.size
                ),
                context.getString(
                    R.string.notification_recurring_recorded_many_text,
                    first.memo,
                    recorded.size - 1
                ),
                openAppIntent()
            )
        }
        val notification = recurringBuilder(title, text, contentIntent).build()
        // 같은 id라 아직 남아 있는 이전 기록 알림은 새 알림으로 바뀐다
        notifyIfAllowed(RECURRING_RECORDED_ID, notification)
    }

    override fun showRecurringAmountNeeded(recurring: RecurringTransaction, dueDate: LocalDate) {
        // 결제마다 따로 두려고 반복 거래와 결제일로 tag를 만든다. 같은 결제는 같은 알림을 바꾼다
        val tag = recurringAmountTag(recurring.id, dueDate)
        val request = AppLaunchRequest(
            AppLaunchTarget.RECORD_RECURRING,
            recurringId = recurring.id,
            dueDate = dueDate
        )
        val notification = recurringBuilder(
            title = context.getString(R.string.notification_recurring_amount_title, recurring.name),
            text = context.getString(
                R.string.notification_recurring_amount_text,
                dueDate.format(dateFormatter())
            ),
            // 결제마다 다른 PendingIntent가 되도록 requestCode도 tag로 정한다
            contentIntent = launchIntent(request, tag.hashCode())
        ).build()
        notifyIfAllowed(RECURRING_AMOUNT_ID, notification, tag)
    }

    override fun cancelRecurringAmountNeeded(recurringId: Long, dueDate: LocalDate) {
        // 보낼 때와 같은 tag·id라 그 결제의 알림만 닫힌다. 없으면 아무 일도 없다
        manager.cancel(recurringAmountTag(recurringId, dueDate), RECURRING_AMOUNT_ID)
    }

    private fun recurringAmountTag(recurringId: Long, dueDate: LocalDate): String =
        "$RECURRING_AMOUNT_TAG:$recurringId:${dueDate.toEpochDay()}"

    /** 반복 거래 알림 공통. 이름·금액이 보이므로 잠금화면에서는 내용 없는 문구만 보인다(보안 잠금일 때) */
    private fun recurringBuilder(
        title: String,
        text: String,
        contentIntent: PendingIntent
    ): NotificationCompat.Builder {
        val publicVersion = NotificationCompat.Builder(context, NotificationChannels.RECURRING)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(context.getString(R.string.notification_recurring_public_title))
            .setContentText(context.getString(R.string.notification_budget_public_text))
            .build()
        return NotificationCompat.Builder(context, NotificationChannels.RECURRING)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(publicVersion)
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
    }

    /** "-500,000원"·"+3,000,000원". 홈 목록과 같은 표기 */
    private fun signedAmount(transaction: Transaction): String {
        val formatted = NumberFormat.getNumberInstance(Locale.KOREA).format(transaction.amount)
        return context.getString(
            when (transaction.type) {
                TransactionType.INCOME -> R.string.home_amount_income
                TransactionType.EXPENSE -> R.string.home_amount_expense
            },
            formatted
        )
    }

    private fun dateFormatter(): DateTimeFormatter = DateTimeFormatter.ofPattern(
        context.getString(R.string.notification_recurring_date_pattern),
        Locale.KOREA
    )

    /** 알림 본문을 누르면 [request] 화면을 연다. 본문은 setAutoCancel로 알림이 닫힌다 */
    private fun launchIntent(request: AppLaunchRequest, requestCode: Int): PendingIntent =
        PendingIntent.getActivity(
            context,
            requestCode,
            AppLaunchIntents.create(context, request),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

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
    private fun notifyIfAllowed(id: Int, notification: Notification, tag: String? = null) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        if (!manager.areNotificationsEnabled()) return
        manager.notify(tag, id, notification)
    }

    private companion object {
        const val REMINDER_ID = 1
        const val BUDGET_ID = 2
        const val RECURRING_RECORDED_ID = 3

        /** 금액 입력 알림은 tag로 결제마다 구분하고 id는 같게 둔다 */
        const val RECURRING_AMOUNT_ID = 4
        const val RECURRING_AMOUNT_TAG = "recurring_amount"

        // PendingIntent requestCode. 같은 대상(Activity 또는 Receiver)에 같은 값을 쓰면
        // FLAG_UPDATE_CURRENT로 서로 덮어쓰므로 버튼마다 다르게 둔다
        const val REQUEST_OPEN_APP = 0
        const val REQUEST_RECORD = 1
        const val REQUEST_SKIP_TODAY = 2
        const val REQUEST_VIEW_STATISTICS = 3
        const val REQUEST_RECURRING_RECORDED = 4
    }
}
