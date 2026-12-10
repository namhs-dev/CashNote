package com.namhs.cashnote.presentation.navigation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppLaunchTargetTest {
    @Test
    fun fromAction_newTransaction() {
        assertEquals(
            AppLaunchTarget.NEW_TRANSACTION,
            AppLaunchTarget.fromAction(
                "com.namhs.cashnote.action.NEW_TRANSACTION",
                launchedFromHistory = false
            )
        )
    }

    @Test
    fun fromAction_statistics() {
        assertEquals(
            AppLaunchTarget.STATISTICS,
            AppLaunchTarget.fromAction(
                "com.namhs.cashnote.action.VIEW_STATISTICS",
                launchedFromHistory = false
            )
        )
    }

    @Test
    fun fromAction_launcherOrUnknownAction_isNull() {
        // 런처 아이콘으로 연 경우(MAIN)와 action이 없는 경우는 첫 화면 그대로 둔다
        assertNull(AppLaunchTarget.fromAction("android.intent.action.MAIN", false))
        assertNull(AppLaunchTarget.fromAction(null, false))
        assertNull(AppLaunchTarget.fromAction("com.namhs.cashnote.action.UNKNOWN", false))
    }

    @Test
    fun fromAction_launchedFromHistory_isNull() {
        // 최근 앱 목록에서 다시 열면 예전 Intent가 다시 오지만 이미 처리했으므로 무시한다
        assertNull(
            AppLaunchTarget.fromAction(
                AppLaunchTarget.NEW_TRANSACTION.action,
                launchedFromHistory = true
            )
        )
    }
}
