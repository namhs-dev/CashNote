package com.namhs.cashnote

import android.content.Intent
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
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.namhs.cashnote.data.worker.RecurringDueScheduler
import com.namhs.cashnote.presentation.CashNoteApp
import com.namhs.cashnote.presentation.MainIntent
import com.namhs.cashnote.presentation.MainSideEffect
import com.namhs.cashnote.presentation.MainViewModel
import com.namhs.cashnote.presentation.navigation.AppLaunchIntents
import com.namhs.cashnote.presentation.onboarding.OnboardingRoute
import com.namhs.cashnote.presentation.shortcut.AppShortcuts
import com.namhs.cashnote.presentation.theme.CashNoteTheme
import com.namhs.cashnote.presentation.theme.applyAppNightMode
import com.namhs.cashnote.presentation.theme.isDark
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.flow.map

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModels()

    @Inject
    lateinit var recurringDueScheduler: RecurringDueScheduler

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        keepSplashUntilLoaded()
        // 화면 회전·프로세스 재생성으로 다시 만들어질 때는 이미 처리한 Intent라 다시 열지 않는다
        if (savedInstanceState == null) {
            // 폰이 꺼져 있던 동안 빠진 반복 거래 결제일을 앱을 열자마자 처리한다 (#104)
            recurringDueScheduler.runNow()
            handleLaunchIntent(intent)
            // 앱을 연 뒤부터 아이콘을 길게 누르면 "내역 추가"가 보인다. 매번 같은 내용으로 덮어쓴다
            AppShortcuts.register(this)
        }
        // 처리할 화면 이동은 일회성 이벤트라, 한 번 받으면 다시 오지 않는다
        val launchTargets = viewModel.sideEffect.map { effect ->
            when (effect) {
                is MainSideEffect.OpenLaunchTarget -> effect.request
            }
        }
        setContent {
            val state by viewModel.uiState.collectAsStateWithLifecycle()
            // 읽기 전(null)에는 아무것도 그리지 않는다. 첫 그리기는 keepSplashUntilLoaded()가 막는다
            val mode = state.themeMode ?: return@setContent
            val showOnboarding = state.showOnboarding ?: return@setContent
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
                // 첫 실행 안내는 NavHost 밖에서 전체 화면으로 그린다. 홈의 시작 화면과 탭 이동은 그대로 둔다
                if (showOnboarding) {
                    OnboardingRoute(
                        onFinished = { viewModel.onIntent(MainIntent.OnboardingFinished) }
                    )
                } else {
                    CashNoteApp(
                        launchTargets = launchTargets,
                        showWhatsNew = state.showWhatsNew,
                        isOpeningLaunchTarget = state.isOpeningLaunchTarget,
                        onLaunchTargetOpened = {
                            viewModel.onIntent(MainIntent.LaunchTargetOpened)
                        },
                        onWhatsNewDismissed = { viewModel.onIntent(MainIntent.WhatsNewDismissed) }
                    )
                }
            }
        }
    }

    // 앱이 켜져 있을 때 알림 버튼 등으로 다시 열리면 Activity를 새로 만들지 않고 여기로 온다
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    /** 알림 버튼·바로가기로 특정 화면을 열라는 Intent면 ViewModel에 넘기고, 누른 알림을 닫는다 */
    private fun handleLaunchIntent(intent: Intent) {
        val request = AppLaunchIntents.parse(intent) ?: return
        if (intent.hasExtra(AppLaunchIntents.EXTRA_NOTIFICATION_ID)) {
            NotificationManagerCompat.from(this)
                .cancel(intent.getIntExtra(AppLaunchIntents.EXTRA_NOTIFICATION_ID, 0))
        }
        viewModel.onIntent(MainIntent.LaunchTargetReceived(request))
    }

    /**
     * 저장된 테마와 첫 실행 안내 여부를 읽을 때까지 첫 화면을 그리지 않는다.
     * 그동안은 스플래시(API 31+)나 시작 창이 그대로 보여, 시스템 테마 화면이나 홈이 잠깐 보였다가 바뀌지 않는다.
     * DataStore 읽기와 거래·예산 존재 확인은 몇 ms라 체감 지연은 거의 없다
     */
    private fun keepSplashUntilLoaded() {
        val content = findViewById<View>(android.R.id.content)
        content.viewTreeObserver.addOnPreDrawListener(
            object : ViewTreeObserver.OnPreDrawListener {
                override fun onPreDraw(): Boolean {
                    if (!viewModel.uiState.value.isLoaded) return false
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
