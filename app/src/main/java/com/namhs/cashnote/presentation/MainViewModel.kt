package com.namhs.cashnote.presentation

import androidx.lifecycle.viewModelScope
import com.namhs.cashnote.domain.usecase.GetThemeModeUseCase
import com.namhs.cashnote.presentation.base.MviViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

/**
 * MainActivity의 ViewModel. 화면 테마와 앱 밖에서 들어온 화면 열기 요청을 다룬다.
 *
 * 화면 ViewModel은 아니지만 Intent를 받고 화면 이동(일회성 이벤트)을 보내므로 MviViewModel 규칙을 따른다.
 */
@HiltViewModel
class MainViewModel @Inject constructor(getThemeMode: GetThemeModeUseCase) :
    MviViewModel<MainUiState, MainIntent, MainSideEffect>(MainUiState()) {

    init {
        viewModelScope.launch {
            getThemeMode().collect { mode -> setState { copy(themeMode = mode) } }
        }
    }

    override fun onIntent(intent: MainIntent) {
        when (intent) {
            is MainIntent.LaunchTargetReceived ->
                postSideEffect(MainSideEffect.OpenLaunchTarget(intent.target))
        }
    }
}
