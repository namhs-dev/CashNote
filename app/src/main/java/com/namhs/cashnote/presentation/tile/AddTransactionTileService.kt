package com.namhs.cashnote.presentation.tile

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.annotation.ChecksSdkIntAtLeast
import com.namhs.cashnote.R
import com.namhs.cashnote.presentation.navigation.AppLaunchIntents
import com.namhs.cashnote.presentation.navigation.AppLaunchTarget

/**
 * 빠른 설정 패널의 "내역 추가" 타일. 누르면 새 내역 입력 화면을 열고 패널을 닫는다.
 *
 * 앱이 켜져 있으면 #112 알림 버튼처럼 지금 화면 위에 열린다(AppLaunchIntents).
 * 잠금 화면에서 누르면 잠금을 해제한 뒤 연다.
 */
class AddTransactionTileService : TileService() {
    // 켜짐/꺼짐이 없는 버튼 타일이라 늘 비활성 모양으로 둔다.
    // Android 10+에서는 이름 아래에 앱 이름을 붙여 어느 앱 버튼인지 알 수 있게 한다
    override fun onStartListening() {
        super.onStartListening()
        qsTile?.apply {
            state = Tile.STATE_INACTIVE
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                subtitle = getString(R.string.tile_new_transaction_subtitle)
            }
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        if (isLocked) unlockAndRun { openNewTransaction() } else openNewTransaction()
    }

    private fun openNewTransaction() {
        val intent = AppLaunchIntents.create(this, AppLaunchTarget.NEW_TRANSACTION)
        if (opensWithPendingIntent()) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                REQUEST_OPEN,
                intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            startActivityAndCollapseBeforeAndroid14(intent)
        }
    }

    // Android 13 이하에는 PendingIntent 버전이 없어 Intent 버전만 쓸 수 있다. 34 이상에서는 부르지 않는다
    @SuppressLint("StartActivityAndCollapseDeprecated")
    @Suppress("DEPRECATION")
    private fun startActivityAndCollapseBeforeAndroid14(intent: Intent) {
        startActivityAndCollapse(intent)
    }

    internal companion object {
        private const val REQUEST_OPEN = 0

        /**
         * Android 14(API 34)부터 Intent를 받는 startActivityAndCollapse는 targetSdk 34 이상 앱에서
         * 예외를 던진다. 그래서 34 이상은 PendingIntent 버전을 쓴다(33 이하에는 그 버전이 없다)
         */
        @ChecksSdkIntAtLeast(api = Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
        fun opensWithPendingIntent(): Boolean =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE
    }
}
