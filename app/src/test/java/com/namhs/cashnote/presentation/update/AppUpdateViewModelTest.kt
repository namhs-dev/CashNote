package com.namhs.cashnote.presentation.update

import android.app.Activity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContract
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityOptionsCompat
import app.cash.turbine.test
import com.google.android.play.core.appupdate.testing.FakeAppUpdateManager
import com.google.android.play.core.install.model.AppUpdateType
import com.namhs.cashnote.domain.model.AppVersionInfo
import com.namhs.cashnote.domain.usecase.CheckUpdateRequirementUseCase
import com.namhs.cashnote.testing.FakeAppVersionRepository
import com.namhs.cashnote.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/** FakeAppUpdateManager가 Context를 받아 Robolectric으로 돌린다 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AppUpdateViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val fakeManager = FakeAppUpdateManager(RuntimeEnvironment.getApplication())
    private val versionRepository = FakeAppVersionRepository()

    // 같은 프로세스를 흉내 내려고 ViewModel(Activity)을 새로 만들어도 정책은 하나를 같이 쓴다
    private val policy = UpdatePromptPolicy()

    // FakeAppUpdateManager는 launcher를 실행하지 않고 업데이트 창이 떴다고만 기록한다
    private val launcher = object : ActivityResultLauncher<IntentSenderRequest>() {
        override fun launch(input: IntentSenderRequest, options: ActivityOptionsCompat?) = Unit

        override fun unregister() = Unit

        override val contract: ActivityResultContract<IntentSenderRequest, *> =
            ActivityResultContracts.StartIntentSenderForResult()
    }

    private fun viewModel() = AppUpdateViewModel(
        appUpdateManager = fakeManager,
        checkUpdateRequirement = CheckUpdateRequirementUseCase(versionRepository, CURRENT),
        promptPolicy = policy
    )

    private fun versionFile(min: Int, latest: Int) {
        versionRepository.info = AppVersionInfo(minVersionCode = min, latestVersionCode = latest)
    }

    private fun required() = versionFile(min = CURRENT + 1, latest = CURRENT + 1)

    private fun recommended() = versionFile(min = CURRENT, latest = CURRENT + 1)

    private fun playHasUpdate(@AppUpdateType type: Int) {
        fakeManager.setUpdateAvailable(CURRENT + 1, type)
    }

    // 권장

    @Test
    fun recommended_startsFlexibleUpdate() = runTest {
        recommended()
        playHasUpdate(AppUpdateType.FLEXIBLE)
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(AppUpdateIntent.Resumed)

            val effect = awaitItem() as AppUpdateSideEffect.StartUpdateFlow
            assertEquals(AppUpdateType.FLEXIBLE, effect.updateType)
            viewModel.onIntent(
                AppUpdateIntent.LaunchUpdateFlow(effect.info, effect.updateType, launcher)
            )
            assertTrue(fakeManager.isConfirmationDialogVisible)
            expectNoEvents()
        }
        assertFalse(viewModel.uiState.value.isUpdateRequired)
    }

    @Test
    fun recommended_resumedAgainInSameActivity_promptsOnce() = runTest {
        recommended()
        playHasUpdate(AppUpdateType.FLEXIBLE)
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(AppUpdateIntent.Resumed)
            awaitItem()

            viewModel.onIntent(AppUpdateIntent.Resumed)

            expectNoEvents()
        }
    }

    @Test
    fun recommended_afterCancel_doesNotPromptAgainInSameProcess() = runTest {
        recommended()
        playHasUpdate(AppUpdateType.FLEXIBLE)
        val first = viewModel()
        first.sideEffect.test {
            first.onIntent(AppUpdateIntent.Resumed)
            val effect = awaitItem() as AppUpdateSideEffect.StartUpdateFlow
            first.onIntent(
                AppUpdateIntent.LaunchUpdateFlow(effect.info, effect.updateType, launcher)
            )
        }
        fakeManager.userRejectsUpdate()
        first.onIntent(AppUpdateIntent.UpdateFlowResult(Activity.RESULT_CANCELED))

        // Activity를 다시 만들어도(새 ViewModel) 같은 프로세스의 정책이라 다시 띄우지 않는다
        val second = viewModel()
        second.sideEffect.test {
            second.onIntent(AppUpdateIntent.Resumed)

            expectNoEvents()
        }
    }

    @Test
    fun recommended_whenPlayHasNoUpdate_doesNothing() = runTest {
        recommended()
        fakeManager.setUpdateNotAvailable()
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(AppUpdateIntent.Resumed)

            expectNoEvents()
        }
    }

    // 없음

    @Test
    fun upToDate_doesNothingEvenIfPlayHasUpdate() = runTest {
        versionFile(min = CURRENT, latest = CURRENT)
        playHasUpdate(AppUpdateType.FLEXIBLE)
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(AppUpdateIntent.Resumed)

            expectNoEvents()
        }
        assertFalse(viewModel.uiState.value.isUpdateRequired)
    }

    @Test
    fun versionFileUnavailable_doesNothing() = runTest {
        // 오프라인 등으로 버전 파일을 못 받으면 앱을 그대로 쓴다
        versionRepository.info = null
        playHasUpdate(AppUpdateType.IMMEDIATE)
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(AppUpdateIntent.Resumed)

            expectNoEvents()
        }
        assertFalse(viewModel.uiState.value.isUpdateRequired)
    }

    // 강제

    @Test
    fun required_blocksWithDialogState() = runTest {
        required()
        playHasUpdate(AppUpdateType.IMMEDIATE)
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(AppUpdateIntent.Resumed)

            // 버튼을 누르기 전까지는 업데이트 창을 띄우지 않고 안내로 막기만 한다
            expectNoEvents()
        }
        assertTrue(viewModel.uiState.value.isUpdateRequired)
    }

    @Test
    fun required_clicked_startsImmediateUpdate() = runTest {
        required()
        playHasUpdate(AppUpdateType.IMMEDIATE)
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(AppUpdateIntent.Resumed)
            viewModel.onIntent(AppUpdateIntent.RequiredUpdateClicked)

            val effect = awaitItem() as AppUpdateSideEffect.StartUpdateFlow
            assertEquals(AppUpdateType.IMMEDIATE, effect.updateType)
            viewModel.onIntent(
                AppUpdateIntent.LaunchUpdateFlow(effect.info, effect.updateType, launcher)
            )
            assertTrue(fakeManager.isImmediateFlowVisible)
        }
    }

    @Test
    fun required_whenPlayHasNoUpdate_clickedOpensPlayStore() = runTest {
        // 배포 지연 등으로 Play가 아직 새 버전을 모르거나 Play 외 설치인 경우
        required()
        fakeManager.setUpdateNotAvailable()
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(AppUpdateIntent.Resumed)
            viewModel.onIntent(AppUpdateIntent.RequiredUpdateClicked)

            assertEquals(AppUpdateSideEffect.OpenPlayStore, awaitItem())
        }
        assertTrue(viewModel.uiState.value.isUpdateRequired)
    }

    @Test
    fun required_immediateCanceled_staysBlockedAndPromptsAgain() = runTest {
        required()
        playHasUpdate(AppUpdateType.IMMEDIATE)
        val first = viewModel()
        first.sideEffect.test {
            first.onIntent(AppUpdateIntent.Resumed)
            first.onIntent(AppUpdateIntent.RequiredUpdateClicked)
            val effect = awaitItem() as AppUpdateSideEffect.StartUpdateFlow
            first.onIntent(
                AppUpdateIntent.LaunchUpdateFlow(effect.info, effect.updateType, launcher)
            )
        }
        fakeManager.userRejectsUpdate()
        first.onIntent(AppUpdateIntent.UpdateFlowResult(Activity.RESULT_CANCELED))

        assertTrue(first.uiState.value.isUpdateRequired)
        // 앱을 다시 켜도 다시 막고, 버튼을 누르면 즉시 업데이트를 다시 띄운다
        val second = viewModel()
        second.sideEffect.test {
            second.onIntent(AppUpdateIntent.Resumed)
            second.onIntent(AppUpdateIntent.RequiredUpdateClicked)

            val effect = awaitItem() as AppUpdateSideEffect.StartUpdateFlow
            assertEquals(AppUpdateType.IMMEDIATE, effect.updateType)
        }
        assertTrue(second.uiState.value.isUpdateRequired)
    }

    @Test
    fun required_resumedWhileImmediateInProgress_resumesImmediateUpdate() = runTest {
        required()
        playHasUpdate(AppUpdateType.IMMEDIATE)
        val first = viewModel()
        first.sideEffect.test {
            first.onIntent(AppUpdateIntent.Resumed)
            first.onIntent(AppUpdateIntent.RequiredUpdateClicked)
            val effect = awaitItem() as AppUpdateSideEffect.StartUpdateFlow
            first.onIntent(
                AppUpdateIntent.LaunchUpdateFlow(effect.info, effect.updateType, launcher)
            )
        }
        fakeManager.userAcceptsUpdate()
        fakeManager.downloadStarts()

        // 업데이트 중 앱으로 돌아오면 버튼 없이 즉시 업데이트를 이어서 띄운다
        val second = viewModel()
        second.sideEffect.test {
            second.onIntent(AppUpdateIntent.Resumed)

            val effect = awaitItem() as AppUpdateSideEffect.StartUpdateFlow
            assertEquals(AppUpdateType.IMMEDIATE, effect.updateType)
        }
        assertTrue(second.uiState.value.isUpdateRequired)
    }

    // 다운로드 완료

    @Test
    fun flexibleDownloadCompletes_showsRestartSnackbar() = runTest {
        recommended()
        playHasUpdate(AppUpdateType.FLEXIBLE)
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(AppUpdateIntent.Resumed)
            val effect = awaitItem() as AppUpdateSideEffect.StartUpdateFlow
            viewModel.onIntent(
                AppUpdateIntent.LaunchUpdateFlow(effect.info, effect.updateType, launcher)
            )
            fakeManager.userAcceptsUpdate()
            fakeManager.downloadStarts()
            fakeManager.downloadCompletes()

            assertEquals(AppUpdateSideEffect.ShowRestartSnackbar, awaitItem())
            expectNoEvents()
        }
    }

    @Test
    fun resumedWhenAlreadyDownloaded_showsRestartSnackbar() = runTest {
        downloadFlexibleUpdate()

        // 앱을 다시 켜거나 다른 앱에서 돌아온 경우
        val viewModel = viewModel()
        viewModel.sideEffect.test {
            viewModel.onIntent(AppUpdateIntent.Resumed)

            assertEquals(AppUpdateSideEffect.ShowRestartSnackbar, awaitItem())
            expectNoEvents()
        }
    }

    @Test
    fun restartClicked_completesUpdate() = runTest {
        downloadFlexibleUpdate()
        val viewModel = viewModel()

        viewModel.onIntent(AppUpdateIntent.RestartClicked)

        assertTrue(fakeManager.isInstallSplashScreenVisible)
    }

    /** 권장 안내 → 수락 → 다운로드 완료까지 진행해 DOWNLOADED 상태로 만든다 */
    private suspend fun downloadFlexibleUpdate() {
        recommended()
        playHasUpdate(AppUpdateType.FLEXIBLE)
        val viewModel = viewModel()
        viewModel.sideEffect.test {
            viewModel.onIntent(AppUpdateIntent.Resumed)
            val effect = awaitItem() as AppUpdateSideEffect.StartUpdateFlow
            viewModel.onIntent(
                AppUpdateIntent.LaunchUpdateFlow(effect.info, effect.updateType, launcher)
            )
            fakeManager.userAcceptsUpdate()
            fakeManager.downloadStarts()
            fakeManager.downloadCompletes()
            cancelAndIgnoreRemainingEvents()
        }
    }

    private companion object {
        const val CURRENT = 2
    }
}
