package com.namhs.cashnote.presentation.update

import android.app.Activity
import androidx.lifecycle.viewModelScope
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.ktx.requestAppUpdateInfo
import com.namhs.cashnote.domain.model.UpdateRequirement
import com.namhs.cashnote.domain.usecase.CheckUpdateRequirementUseCase
import com.namhs.cashnote.presentation.base.MviViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

/**
 * 업데이트 안내. 버전 파일로 강제/권장/없음을 정하고 Play 인앱 업데이트로 연결한다.
 *
 * - 강제: 닫을 수 없는 안내로 막고, 버튼을 누르면 즉시(immediate) 업데이트나 Play 스토어로 간다
 * - 권장: 유연한(flexible) 업데이트 창을 띄운다
 *
 * 버전 판단은 [CheckUpdateRequirementUseCase]를 거친다. 반면 [AppUpdateManager]는 업데이트 창을 띄울 때
 * Activity(ActivityResultLauncher)가 필요한 Play API라 domain에 둘 수 없어, UseCase를 거치지 않고
 * ViewModel이 직접 호출한다. 어떻게 안내할지는 [UpdatePromptPolicy]에 맡긴다.
 *
 * Activity 범위로 만들어 화면 회전에는 살아남고, 설치 상태 리스너는 [onCleared]에서 해제한다.
 */
@HiltViewModel
class AppUpdateViewModel @Inject constructor(
    private val appUpdateManager: AppUpdateManager,
    checkUpdateRequirement: CheckUpdateRequirementUseCase,
    private val promptPolicy: UpdatePromptPolicy
) : MviViewModel<AppUpdateUiState, AppUpdateIntent, AppUpdateSideEffect>(AppUpdateUiState()) {

    // 버전 파일은 Activity를 만들 때 한 번 받는다. 받는 동안에도 화면은 먼저 그려진다
    private val requirement: Deferred<UpdateRequirement> =
        viewModelScope.async { checkUpdateRequirement() }

    // 다른 앱에 다녀올 때마다 다시 띄우지 않도록 권장 안내는 이 Activity에서 한 번만 띄운다
    private var flexiblePromptedInThisActivity = false

    // 업데이트 창의 결과(resultCode)만으로는 어느 창이었는지 몰라 마지막으로 띄운 종류를 기억한다
    @AppUpdateType
    private var lastLaunchedType: Int? = null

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

            is AppUpdateIntent.LaunchUpdateFlow -> {
                lastLaunchedType = intent.updateType
                appUpdateManager.startUpdateFlowForResult(
                    intent.info,
                    intent.launcher,
                    AppUpdateOptions.defaultOptions(intent.updateType)
                )
            }

            is AppUpdateIntent.UpdateFlowResult -> onUpdateFlowResult(intent.resultCode)

            AppUpdateIntent.RequiredUpdateClicked -> startRequiredUpdate()

            AppUpdateIntent.RestartClicked -> appUpdateManager.completeUpdate()
        }
    }

    private fun checkUpdate() {
        viewModelScope.launch {
            val info = requestAppUpdateInfoOrNull()
            if (info?.installStatus() == InstallStatus.DOWNLOADED) {
                postSideEffect(AppUpdateSideEffect.ShowRestartSnackbar)
            }
            when (promptPolicy.decide(requirement.await(), info?.toUpdateOffer())) {
                UpdatePrompt.None -> Unit

                UpdatePrompt.Flexible -> if (info != null && !flexiblePromptedInThisActivity) {
                    flexiblePromptedInThisActivity = true
                    postSideEffect(
                        AppUpdateSideEffect.StartUpdateFlow(info, AppUpdateType.FLEXIBLE)
                    )
                }

                UpdatePrompt.Required -> setState { copy(isUpdateRequired = true) }

                UpdatePrompt.ResumeImmediate -> {
                    setState { copy(isUpdateRequired = true) }
                    if (info != null) {
                        postSideEffect(
                            AppUpdateSideEffect.StartUpdateFlow(info, AppUpdateType.IMMEDIATE)
                        )
                    }
                }
            }
        }
    }

    /**
     * 강제 안내의 버튼. AppUpdateInfo는 업데이트 시작에 한 번만 쓸 수 있어 누를 때마다 새로 조회한다.
     * 인앱 업데이트를 쓸 수 없으면(Play 외 설치, Play가 아직 새 버전을 모름 등) Play 스토어로 보낸다.
     */
    private fun startRequiredUpdate() {
        viewModelScope.launch {
            val info = requestAppUpdateInfoOrNull()
            when {
                // 권장으로 미리 받아 둔 새 버전이 있으면 바로 설치한다
                info?.installStatus() == InstallStatus.DOWNLOADED ->
                    appUpdateManager.completeUpdate()

                info != null && info.toUpdateOffer().canStartImmediate ->
                    postSideEffect(
                        AppUpdateSideEffect.StartUpdateFlow(info, AppUpdateType.IMMEDIATE)
                    )

                else -> postSideEffect(AppUpdateSideEffect.OpenPlayStore)
            }
        }
    }

    private fun onUpdateFlowResult(resultCode: Int) {
        // 강제(즉시) 업데이트는 취소해도 안내가 그대로 남아 다시 막는다
        if (resultCode == Activity.RESULT_CANCELED && lastLaunchedType == AppUpdateType.FLEXIBLE) {
            promptPolicy.onRecommendedDeclined()
        }
        lastLaunchedType = null
    }

    /** Play에서 설치하지 않은 앱(디버그 빌드 등)이나 Play 스토어가 없는 기기에서는 실패해 null이다 */
    private suspend fun requestAppUpdateInfoOrNull(): AppUpdateInfo? = try {
        appUpdateManager.requestAppUpdateInfo()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }

    override fun onCleared() {
        appUpdateManager.unregisterListener(installStateListener)
        super.onCleared()
    }
}
