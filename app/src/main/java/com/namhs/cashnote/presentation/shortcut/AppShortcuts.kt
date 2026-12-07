package com.namhs.cashnote.presentation.shortcut

import android.content.Context
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.namhs.cashnote.R
import com.namhs.cashnote.presentation.navigation.AppLaunchIntents
import com.namhs.cashnote.presentation.navigation.AppLaunchTarget

/**
 * 홈 화면 앱 아이콘을 길게 눌렀을 때 나오는 바로가기.
 *
 * 정적 바로가기(shortcuts.xml)는 Android가 항상 NEW_TASK|CLEAR_TASK로 열어 앱의 기존 화면을 모두 닫는다.
 * 동적 바로가기는 AppLaunchIntents의 플래그대로 열리므로, 앱이 켜져 있으면 지금 화면 위에 입력 화면이 열려
 * 수정하던 내용이 사라지지 않는다(#112 알림 버튼과 같은 동작).
 */
object AppShortcuts {
    const val NEW_TRANSACTION_ID = "new_transaction"

    fun newTransactionShortcut(context: Context): ShortcutInfoCompat =
        ShortcutInfoCompat.Builder(context, NEW_TRANSACTION_ID)
            .setShortLabel(context.getString(R.string.shortcut_new_transaction_short))
            .setLongLabel(context.getString(R.string.shortcut_new_transaction_long))
            .setIcon(IconCompat.createWithResource(context, R.drawable.ic_shortcut_add))
            .setIntent(AppLaunchIntents.create(context, AppLaunchTarget.NEW_TRANSACTION))
            .build()

    /**
     * 바로가기를 등록한다. 앱을 열 때마다 불러도 된다.
     * 같은 id는 덮어써서 바로가기는 하나뿐이고, pushDynamicShortcut은 호출 횟수 제한이 없다
     */
    fun register(context: Context) {
        ShortcutManagerCompat.pushDynamicShortcut(context, newTransactionShortcut(context))
    }
}
