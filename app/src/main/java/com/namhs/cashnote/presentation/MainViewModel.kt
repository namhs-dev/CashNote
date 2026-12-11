package com.namhs.cashnote.presentation

import androidx.lifecycle.viewModelScope
import com.namhs.cashnote.domain.usecase.GetThemeModeUseCase
import com.namhs.cashnote.domain.usecase.SetWhatsNewSeenUseCase
import com.namhs.cashnote.domain.usecase.ShouldShowOnboardingUseCase
import com.namhs.cashnote.domain.usecase.ShouldShowWhatsNewUseCase
import com.namhs.cashnote.presentation.base.MviViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

/**
 * MainActivity의 ViewModel. 화면 테마, 첫 실행 안내 여부, 업데이트 후 바뀐 점 안내,
 * 앱 밖에서 들어온 화면 열기 요청을 다룬다.
 *
 * 화면 ViewModel은 아니지만 Intent를 받고 화면 이동(일회성 이벤트)을 보내므로 MviViewModel 규칙을 따른다.
 */
@HiltViewModel
class MainViewModel @Inject constructor(
    getThemeMode: GetThemeModeUseCase,
    shouldShowOnboarding: ShouldShowOnboardingUseCase,
    shouldShowWhatsNew: ShouldShowWhatsNewUseCase,
    private val setWhatsNewSeen: SetWhatsNewSeenUseCase
) : MviViewModel<MainUiState, MainIntent, MainSideEffect>(MainUiState()) {

    // 알림·바로가기로 처음 열렸으면 안내를 건너뛰고 그 화면으로 간다.
    // 안내 여부를 읽기 전에 요청이 먼저 올 수 있어 따로 기억한다
    private var skipOnboarding = false

    init {
        viewModelScope.launch {
            getThemeMode().collect { mode -> setState { copy(themeMode = mode) } }
        }
        viewModelScope.launch {
            val show = shouldShowOnboarding() && !skipOnboarding
            setState { copy(showOnboarding = show) }
            // 온보딩 판단이 1.0 사용자에게 온보딩 저장값을 남긴 뒤에 판단하도록 같은 순서로 부른다
            val showWhatsNew = shouldShowWhatsNew()
            setState { copy(showWhatsNew = showWhatsNew) }
        }
    }

    override fun onIntent(intent: MainIntent) {
        when (intent) {
            is MainIntent.LaunchTargetReceived -> {
                // 안내는 봤다고 저장하지 않으므로 다음에 앱 아이콘으로 열면 다시 나온다
                skipOnboarding = true
                setState {
                    copy(
                        showOnboarding = if (showOnboarding == true) false else showOnboarding,
                        isOpeningLaunchTarget = true
                    )
                }
                postSideEffect(MainSideEffect.OpenLaunchTarget(intent.request))
            }

            MainIntent.LaunchTargetOpened -> setState { copy(isOpeningLaunchTarget = false) }

            MainIntent.OnboardingFinished -> setState { copy(showOnboarding = false) }

            MainIntent.WhatsNewDismissed -> {
                setState { copy(showWhatsNew = false) }
                viewModelScope.launch { setWhatsNewSeen() }
            }
        }
    }
}
