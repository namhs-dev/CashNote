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
import com.namhs.cashnote.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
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
    private val policy = StalenessUpdatePromptPolicy()

    // FakeAppUpdateManager는 launcher를 실행하지 않고 확인 창이 떴다고만 기록한다
    private val launcher = object : ActivityResultLauncher<IntentSenderRequest>() {
        override fun launch(input: IntentSenderRequest, options: ActivityOptionsCompat?) = Unit

        override fun unregister() = Unit

        override val contract: ActivityResultContract<IntentSenderRequest, *> =
            ActivityResultContracts.StartIntentSenderForResult()
    }

    private fun viewModel() = AppUpdateViewModel(fakeManager, policy)

    private fun updateAvailable(stalenessDays: Int?) {
        fakeManager.setUpdateAvailable(NEW_VERSION_CODE, AppUpdateType.FLEXIBLE)
        fakeManager.setClientVersionStalenessDays(stalenessDays)
    }

    @Test
    fun updateAvailableForThreeDays_startsFlexibleUpdate() = runTest {
        updateAvailable(stalenessDays = 3)
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(AppUpdateIntent.Resumed)

            val effect = awaitItem()
            assertTrue(effect is AppUpdateSideEffect.StartFlexibleUpdate)
            expectNoEvents()
        }
    }

    @Test
    fun launchUpdateFlow_opensConfirmationDialog() = runTest {
        updateAvailable(stalenessDays = 3)
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(AppUpdateIntent.Resumed)
            val effect = awaitItem() as AppUpdateSideEffect.StartFlexibleUpdate
            viewModel.onIntent(AppUpdateIntent.LaunchUpdateFlow(effect.info, launcher))

            assertTrue(fakeManager.isConfirmationDialogVisible)
        }
    }

    @Test
    fun noUpdate_doesNothing() = runTest {
        fakeManager.setUpdateNotAvailable()
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(AppUpdateIntent.Resumed)

            expectNoEvents()
        }
    }

    @Test
    fun lessThanThreeDays_doesNothing() = runTest {
        updateAvailable(stalenessDays = 2)
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(AppUpdateIntent.Resumed)

            expectNoEvents()
        }
    }

    @Test
    fun resumedAgainInSameActivity_doesNotPromptTwice() = runTest {
        updateAvailable(stalenessDays = 3)
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(AppUpdateIntent.Resumed)
            awaitItem()

            viewModel.onIntent(AppUpdateIntent.Resumed)

            expectNoEvents()
        }
    }

    @Test
    fun afterCancel_doesNotPromptAgainInSameProcess() = runTest {
        updateAvailable(stalenessDays = 3)
        val first = viewModel()
        first.sideEffect.test {
            first.onIntent(AppUpdateIntent.Resumed)
            awaitItem()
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
    fun downloadCompletes_showsRestartSnackbar() = runTest {
        updateAvailable(stalenessDays = 3)
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(AppUpdateIntent.Resumed)
            val effect = awaitItem() as AppUpdateSideEffect.StartFlexibleUpdate
            viewModel.onIntent(AppUpdateIntent.LaunchUpdateFlow(effect.info, launcher))
            fakeManager.userAcceptsUpdate()
            fakeManager.downloadStarts()
            fakeManager.downloadCompletes()

            assertTrue(awaitItem() == AppUpdateSideEffect.ShowRestartSnackbar)
            expectNoEvents()
        }
    }

    @Test
    fun resumedWhenAlreadyDownloaded_showsRestartSnackbar() = runTest {
        downloadUpdate()

        // 앱을 다시 켜거나 다른 앱에서 돌아온 경우
        val viewModel = viewModel()
        viewModel.sideEffect.test {
            viewModel.onIntent(AppUpdateIntent.Resumed)

            assertTrue(awaitItem() == AppUpdateSideEffect.ShowRestartSnackbar)
            expectNoEvents()
        }
    }

    @Test
    fun restartClicked_completesUpdate() = runTest {
        downloadUpdate()
        val viewModel = viewModel()

        viewModel.onIntent(AppUpdateIntent.RestartClicked)

        assertTrue(fakeManager.isInstallSplashScreenVisible)
    }

    /** 안내 → 수락 → 다운로드 완료까지 진행해 DOWNLOADED 상태로 만든다 */
    private suspend fun downloadUpdate() {
        updateAvailable(stalenessDays = 3)
        val viewModel = viewModel()
        viewModel.sideEffect.test {
            viewModel.onIntent(AppUpdateIntent.Resumed)
            val effect = awaitItem() as AppUpdateSideEffect.StartFlexibleUpdate
            viewModel.onIntent(AppUpdateIntent.LaunchUpdateFlow(effect.info, launcher))
            fakeManager.userAcceptsUpdate()
            fakeManager.downloadStarts()
            fakeManager.downloadCompletes()
            cancelAndIgnoreRemainingEvents()
        }
    }

    private companion object {
        const val NEW_VERSION_CODE = 3
    }
}
