package com.namhs.cashnote.presentation.update

import android.app.Activity
import androidx.lifecycle.viewModelScope
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.ktx.requestAppUpdateInfo
import com.namhs.cashnote.presentation.base.MviViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Play 인앱 업데이트(유연한 업데이트) 안내.
 *
 * [AppUpdateManager]는 업데이트 창을 띄울 때 Activity(ActivityResultLauncher)가 필요한 Play API라
 * domain에 둘 수 없다. 그래서 다른 화면과 달리 UseCase를 거치지 않고 ViewModel이 직접 호출한다.
 * 안내를 띄울지 판단하는 조건은 [UpdatePromptPolicy]에 맡긴다.
 *
 * Activity 범위로 만들어 화면 회전에는 살아남고, 설치 상태 리스너는 [onCleared]에서 해제한다.
 */
@HiltViewModel
class AppUpdateViewModel @Inject constructor(
    private val appUpdateManager: AppUpdateManager,
    private val promptPolicy: UpdatePromptPolicy
) : MviViewModel<AppUpdateUiState, AppUpdateIntent, AppUpdateSideEffect>(AppUpdateUiState) {

    // 다른 앱에 다녀올 때마다 다시 띄우지 않도록 이 Activity에서는 한 번만 안내한다
    private var promptedInThisActivity = false

    private val installStateListener = InstallStateUpdatedListener { state ->
        if (state.installStatus() == InstallStatus.DOWNLOADED) {
            postSideEffect(AppUpdateSideEffect.ShowRestartSnackbar)
        }
    }

    init {
        appUpdateManager.registerListener(installStateListener)
    }

    override fun onIntent(intent: AppUpdateIntent) {
        when (intent) {
            AppUpdateIntent.Resumed -> checkUpdate()

            is AppUpdateIntent.LaunchUpdateFlow -> appUpdateManager.startUpdateFlowForResult(
                intent.info,
                intent.launcher,
                AppUpdateOptions.defaultOptions(AppUpdateType.FLEXIBLE)
            )

            is AppUpdateIntent.UpdateFlowResult -> {
                if (intent.resultCode == Activity.RESULT_CANCELED) promptPolicy.onDeclined()
            }

            AppUpdateIntent.RestartClicked -> appUpdateManager.completeUpdate()
        }
    }

    private fun checkUpdate() {
        viewModelScope.launch {
            val info = try {
                appUpdateManager.requestAppUpdateInfo()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Play에서 설치하지 않은 앱(디버그 빌드 등)이나 Play 스토어가 없는 기기에서는 실패한다
                return@launch
            }
            when {
                info.installStatus() == InstallStatus.DOWNLOADED ->
                    postSideEffect(AppUpdateSideEffect.ShowRestartSnackbar)

                !promptedInThisActivity && promptPolicy.shouldPrompt(info.toUpdateOffer()) -> {
                    promptedInThisActivity = true
                    postSideEffect(AppUpdateSideEffect.StartFlexibleUpdate(info))
                }
            }
        }
    }

    override fun onCleared() {
        appUpdateManager.unregisterListener(installStateListener)
        super.onCleared()
    }
}
