package com.namhs.cashnote.presentation.update

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.namhs.cashnote.R
import kotlinx.coroutines.launch

/**
 * 업데이트 안내를 [AppUpdateViewModel]과 연결한다. 강제 업데이트 다이얼로그는 [AppUpdateScreen]이 그린다.
 *
 * NavHost 바깥에서 불러 ViewModel이 Activity 범위가 되게 한다.
 * 다시 시작 안내는 앱 전체 [snackbarHostState]에 띄워 어느 화면에서든 보이게 한다.
 */
@Composable
fun AppUpdateRoute(
    snackbarHostState: SnackbarHostState,
    viewModel: AppUpdateViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val resources = LocalResources.current
    val context = LocalContext.current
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
                is AppUpdateSideEffect.StartUpdateFlow -> viewModel.onIntent(
                    AppUpdateIntent.LaunchUpdateFlow(effect.info, effect.updateType, launcher)
                )

                AppUpdateSideEffect.OpenPlayStore -> openPlayStore(context)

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

    AppUpdateScreen(state = state, onIntent = viewModel::onIntent)
}

/** Play 스토어 앱의 이 앱 페이지를 연다. Play 스토어 앱이 없으면 웹 페이지로 연다 */
private fun openPlayStore(context: Context) {
    val packageName = context.packageName
    try {
        context.startActivity(
            Intent(Intent.ACTION_VIEW, "market://details?id=$packageName".toUri())
                .setPackage(PLAY_STORE_PACKAGE)
        )
    } catch (e: ActivityNotFoundException) {
        context.startActivity(
            Intent(
                Intent.ACTION_VIEW,
                "https://play.google.com/store/apps/details?id=$packageName".toUri()
            )
        )
    }
}

private const val PLAY_STORE_PACKAGE = "com.android.vending"
