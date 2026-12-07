package com.namhs.cashnote

import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.ViewTreeObserver
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.namhs.cashnote.presentation.CashNoteApp
import com.namhs.cashnote.presentation.MainViewModel
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import com.namhs.cashnote.presentation.theme.applyAppNightMode
import com.namhs.cashnote.presentation.theme.isDark
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        keepSplashUntilThemeLoaded()
        setContent {
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            // 읽기 전(null)에는 아무것도 그리지 않는다. 첫 그리기는 keepSplashUntilThemeLoaded()가 막는다
            val mode = themeMode ?: return@setContent
            val darkTheme = mode.isDark(systemInDarkTheme = isSystemInDarkTheme())

            // enableEdgeToEdge()는 기본으로 시스템 다크 모드를 따른다.
            // 앱 테마만 강제했을 때도 상태 바·내비게이션 바 아이콘이 배경에 묻히지 않게 앱 테마에 맞춘다
            DisposableEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        Color.TRANSPARENT,
                        Color.TRANSPARENT
                    ) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { darkTheme }
                )
                onDispose {}
            }
            // API 31+에서 시스템에도 알려 다음 실행의 스플래시·창 배경까지 맞춘다
            LaunchedEffect(mode) { applyAppNightMode(mode) }

            CashNoteTheme(darkTheme = darkTheme) {
                CashNoteApp()
            }
        }
    }

    /**
     * 저장된 테마를 읽을 때까지 첫 화면을 그리지 않는다.
     * 그동안은 스플래시(API 31+)나 시작 창이 그대로 보여, 시스템 테마 화면이 잠깐 보였다가 바뀌지 않는다.
     * DataStore 첫 읽기는 몇 ms라 체감 지연은 거의 없다
     */
    private fun keepSplashUntilThemeLoaded() {
        val content = findViewById<View>(android.R.id.content)
        content.viewTreeObserver.addOnPreDrawListener(
            object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    if (viewModel.themeMode.value == null) return false
                    content.viewTreeObserver.removeOnPreDrawListener(this)
                    return true
                }
            }
        )
    }

    private companion object {
        // enableEdgeToEdge()의 기본 scrim과 같은 값. API 28 이하의 내비게이션 바 배경에 쓰인다
        val LIGHT_SCRIM = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
        val DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)
    }
}
