package com.namhs.cashnote.presentation.onboarding

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * 첫 실행 안내. 처음 실행할 때(MainActivity)와 설정의 "사용법 다시 보기"에서 함께 쓴다.
 *
 * @param onFinished 봤다고 저장한 뒤 불린다. 처음 실행이면 홈을, 다시 보기면 설정을 보여 준다
 */
@Composable
fun OnboardingRoute(
    onFinished: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: OnboardingViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnFinished by rememberUpdatedState(onFinished)

    LaunchedEffect(viewModel) {
        viewModel.sideEffect.collect { effect ->
            when (effect) {
                OnboardingSideEffect.Finished -> currentOnFinished()
            }
        }
    }

    OnboardingScreen(state = state, onIntent = viewModel::onIntent, modifier = modifier)
}
