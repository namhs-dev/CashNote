package com.namhs.cashnote.presentation.navigation

import android.content.Context
import android.content.Intent
import com.namhs.cashnote.MainActivity

/** [AppLaunchTarget] 화면을 여는 MainActivity Intent를 만든다. 알림 버튼과 앱 바로가기(#111)가 함께 쓴다 */
object AppLaunchIntents {
    /** 화면을 연 뒤 닫을 알림 id. 알림 버튼은 눌러도 알림이 저절로 닫히지 않아서 MainActivity가 닫는다 */
    const val EXTRA_NOTIFICATION_ID = "com.namhs.cashnote.extra.NOTIFICATION_ID"

    /** [AppLaunchRequest.transactionId] */
    const val EXTRA_TRANSACTION_ID = "com.namhs.cashnote.extra.TRANSACTION_ID"

    /** [AppLaunchRequest.recurringId] */
    const val EXTRA_RECURRING_ID = "com.namhs.cashnote.extra.RECURRING_ID"

    /** [AppLaunchRequest.dueDate]. 1970-01-01부터의 일 수(epochDay) */
    const val EXTRA_DUE_DATE = "com.namhs.cashnote.extra.DUE_DATE"

    /**
     * 앱이 켜져 있으면 MainActivity를 다시 만들지 않고 onNewIntent로 받게 한다(SINGLE_TOP + CLEAR_TOP).
     * 꺼져 있으면 새 태스크로 연다.
     */
    fun create(context: Context, target: AppLaunchTarget, notificationId: Int? = null): Intent =
        create(context, AppLaunchRequest(target), notificationId)

    /**
     * 앱을 여는 Intent. 열 화면을 정하는 action이 없다(위젯 #113).
     * 꺼져 있으면 첫 화면(홈)으로 열고, 켜져 있으면 MainActivity를 다시 만들지 않고 보던 화면을 앞으로 가져온다
     */
    fun createHome(context: Context): Intent = Intent(context, MainActivity::class.java).apply {
        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
            Intent.FLAG_ACTIVITY_CLEAR_TOP or
            Intent.FLAG_ACTIVITY_SINGLE_TOP
    }

    /** [request]의 값을 extra로 함께 넣는다. 0이나 null인 값은 넣지 않는다 */
    fun create(context: Context, request: AppLaunchRequest, notificationId: Int? = null): Intent =
        Intent(context, MainActivity::class.java).apply {
            action = request.target.action
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            notificationId?.let { putExtra(EXTRA_NOTIFICATION_ID, it) }
            if (request.transactionId > 0) putExtra(EXTRA_TRANSACTION_ID, request.transactionId)
            if (request.recurringId > 0) putExtra(EXTRA_RECURRING_ID, request.recurringId)
            request.dueDate?.let { putExtra(EXTRA_DUE_DATE, it.toEpochDay()) }
        }

    /** MainActivity가 받은 [intent]에서 열 화면을 읽는다. 열 화면이 없으면 null */
    fun parse(intent: Intent): AppLaunchRequest? = AppLaunchRequest.from(
        action = intent.action,
        launchedFromHistory = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0,
        transactionId = intent.getLongExtra(EXTRA_TRANSACTION_ID, 0),
        recurringId = intent.getLongExtra(EXTRA_RECURRING_ID, 0),
        dueDateEpochDay = if (intent.hasExtra(EXTRA_DUE_DATE)) {
            intent.getLongExtra(EXTRA_DUE_DATE, 0)
        } else {
            null
        }
    )
}
