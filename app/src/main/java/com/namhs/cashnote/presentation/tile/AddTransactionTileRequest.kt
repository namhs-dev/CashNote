package com.namhs.cashnote.presentation.tile

import android.app.StatusBarManager
import android.content.ComponentName
import android.content.Context
import android.graphics.drawable.Icon
import android.os.Build
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.annotation.RequiresApi
import com.namhs.cashnote.R

/** 빠른 설정에 타일을 추가해 달라고 요청한 결과 */
enum class TileAddResult {
    /** 사용자가 추가했다. 시스템 창이 보여 주었으므로 따로 알리지 않는다 */
    ADDED,

    /** 이미 빠른 설정에 있다 */
    ALREADY_ADDED,

    /** 사용자가 "추가 안 함"을 골랐다. 직접 고른 것이라 따로 알리지 않는다 */
    NOT_ADDED,

    /** 시스템이 요청을 처리하지 못했다(요청이 겹침, 기기가 막아 둠 등) */
    FAILED
}

/**
 * 앱 안에서 빠른 설정에 "내역 추가" 타일을 바로 추가해 달라고 시스템에 요청한다 (#247).
 * Android 13부터 쓸 수 있다. 12 이하는 사용자가 빠른 설정 편집에서 직접 추가해야 한다
 */
object AddTransactionTileRequest {
    @ChecksSdkIntAtLeast(api = Build.VERSION_CODES.TIRAMISU)
    fun isSupported(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    /** 시스템이 확인 창을 띄우고, 창이 닫히면 메인 스레드에서 [onResult]를 부른다 */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun request(context: Context, onResult: (TileAddResult) -> Unit) {
        val statusBarManager = context.getSystemService(StatusBarManager::class.java)
        if (statusBarManager == null) {
            onResult(TileAddResult.FAILED)
            return
        }
        statusBarManager.requestAddTileService(
            ComponentName(context, AddTransactionTileService::class.java),
            context.getString(R.string.tile_new_transaction),
            Icon.createWithResource(context, R.drawable.ic_tile_app),
            context.mainExecutor
        ) { code -> onResult(code.toTileAddResult()) }
    }

    private fun Int.toTileAddResult(): TileAddResult = when (this) {
        StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ADDED -> TileAddResult.ADDED
        StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_ALREADY_ADDED -> TileAddResult.ALREADY_ADDED
        StatusBarManager.TILE_ADD_REQUEST_RESULT_TILE_NOT_ADDED -> TileAddResult.NOT_ADDED
        else -> TileAddResult.FAILED
    }
}
