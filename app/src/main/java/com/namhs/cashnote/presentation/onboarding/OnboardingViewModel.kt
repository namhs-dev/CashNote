package com.namhs.cashnote.presentation.onboarding

import androidx.lifecycle.viewModelScope
import com.namhs.cashnote.domain.usecase.SetOnboardingCompletedUseCase
import com.namhs.cashnote.presentation.base.MviViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val setOnboardingCompleted: SetOnboardingCompletedUseCase
) : MviViewModel<OnboardingUiState, OnboardingIntent, OnboardingSideEffect>(OnboardingUiState()) {

    override fun onIntent(intent: OnboardingIntent) {
        when (intent) {
            // 건너뛰어도 다 본 것으로 기록한다. 다시 보고 싶으면 설정에서 볼 수 있다
            OnboardingIntent.SkipClicked,
            OnboardingIntent.StartClicked -> finish()
        }
    }

    private fun finish() {
        if (currentState.isSaving) return
        setState { copy(isSaving = true) }
        viewModelScope.launch {
            setOnboardingCompleted()
            postSideEffect(OnboardingSideEffect.Finished)
        }
    }
}
