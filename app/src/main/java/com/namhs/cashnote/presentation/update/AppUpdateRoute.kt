package com.namhs.cashnote.presentation.update

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalResources
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.namhs.cashnote.R
import kotlinx.coroutines.launch

/**
 * Play 인앱 업데이트 안내를 [AppUpdateViewModel]과 연결한다. 그리는 화면은 없다.
 *
 * NavHost 바깥에서 불러 ViewModel이 Activity 범위가 되게 한다.
 * 다시 시작 안내는 앱 전체 [snackbarHostState]에 띄워 어느 화면에서든 보이게 한다.
 */
@Composable
fun AppUpdateRoute(
    snackbarHostState: SnackbarHostState,
    viewModel: AppUpdateViewModel = hiltViewModel()
) {
    val resources = LocalResources.current
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.onIntent(AppUpdateIntent.UpdateFlowResult(result.resultCode))
    }

    // 앱 시작과 다른 앱에서 돌아올 때 모두 업데이트 상태를 확인한다
    LifecycleResumeEffect(viewModel) {
        viewModel.onIntent(AppUpdateIntent.Resumed)
        onPauseOrDispose { }
    }

    LaunchedEffect(viewModel) {
        viewModel.sideEffect.collect { effect ->
            when (effect) {
                is AppUpdateSideEffect.StartFlexibleUpdate ->
                    viewModel.onIntent(AppUpdateIntent.LaunchUpdateFlow(effect.info, launcher))

                // 스낵바가 떠 있는 동안 다음 이벤트 처리가 막히지 않도록 따로 띄운다
                AppUpdateSideEffect.ShowRestartSnackbar -> launch {
                    val message = resources.getString(R.string.update_downloaded_message)
                    // 리스너와 복귀 시 확인이 겹칠 수 있어, 이미 떠 있으면 다시 띄우지 않는다
                    if (snackbarHostState.currentSnackbarData?.visuals?.message == message) {
                        return@launch
                    }
                    val result = snackbarHostState.showSnackbar(
                        message = message,
                        actionLabel = resources.getString(R.string.action_restart),
                        duration = SnackbarDuration.Indefinite
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.onIntent(AppUpdateIntent.RestartClicked)
                    }
                }
            }
        }
    }
}
