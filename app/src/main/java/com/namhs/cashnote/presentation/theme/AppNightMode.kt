package com.namhs.cashnote.presentation.theme

import android.app.UiModeManager
import android.content.Context
import android.os.Build
import com.namhs.cashnote.domain.model.ThemeMode

/** 선택한 테마가 다크인지. SYSTEM이면 기기 설정([systemInDarkTheme])을 따른다 */
internal fun ThemeMode.isDark(systemInDarkTheme: Boolean): Boolean = when (this) {
    ThemeMode.SYSTEM -> systemInDarkTheme
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

/** [UiModeManager.setApplicationNightMode]에 넘길 값. SYSTEM은 AUTO(기기 설정을 따름)다 */
internal fun ThemeMode.toUiModeManagerNightMode(): Int = when (this) {
    ThemeMode.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
    ThemeMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
    ThemeMode.DARK -> UiModeManager.MODE_NIGHT_YES
}

/**
 * Android 12(API 31) 이상에서 이 앱의 다크 모드를 시스템에 알린다.
 *
 * 시스템이 값을 기억하므로 다음 실행부터는 스플래시·창 배경·Configuration이 처음부터 선택한 테마로 나온다.
 * 값이 바뀌면 Configuration이 바뀌어 Activity가 다시 만들어진다. 같은 값이면 아무 일도 일어나지 않는다.
 * API 30 이하는 이 기능이 없어 Compose 테마([CashNoteTheme])만 바뀐다.
 */
internal fun Context.applyAppNightMode(mode: ThemeMode) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    getSystemService(UiModeManager::class.java)
        ?.setApplicationNightMode(mode.toUiModeManagerNightMode())
}
