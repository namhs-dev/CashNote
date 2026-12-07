package com.namhs.cashnote.presentation.navigation

import android.content.Context
import android.content.Intent
import com.namhs.cashnote.MainActivity

/** [AppLaunchTarget] 화면을 여는 MainActivity Intent를 만든다. 알림 버튼과 앱 바로가기(#111)가 함께 쓴다 */
object AppLaunchIntents {
    /** 화면을 연 뒤 닫을 알림 id. 알림 버튼은 눌러도 알림이 저절로 닫히지 않아서 MainActivity가 닫는다 */
    const val EXTRA_NOTIFICATION_ID = "com.namhs.cashnote.extra.NOTIFICATION_ID"

    /**
     * 앱이 켜져 있으면 MainActivity를 다시 만들지 않고 onNewIntent로 받게 한다(SINGLE_TOP + CLEAR_TOP).
     * 꺼져 있으면 새 태스크로 연다.
     */
    fun create(context: Context, target: AppLaunchTarget, notificationId: Int? = null): Intent =
        Intent(context, MainActivity::class.java).apply {
            action = target.action
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            notificationId?.let { putExtra(EXTRA_NOTIFICATION_ID, it) }
        }
}
