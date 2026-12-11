package com.namhs.cashnote.presentation

import app.cash.turbine.test
import com.namhs.cashnote.domain.model.ThemeMode
import com.namhs.cashnote.domain.model.Transaction
import com.namhs.cashnote.domain.model.TransactionType
import com.namhs.cashnote.domain.usecase.GetThemeModeUseCase
import com.namhs.cashnote.domain.usecase.IsExistingUserUseCase
import com.namhs.cashnote.domain.usecase.SetWhatsNewSeenUseCase
import com.namhs.cashnote.domain.usecase.ShouldShowOnboardingUseCase
import com.namhs.cashnote.domain.usecase.ShouldShowWhatsNewUseCase
import com.namhs.cashnote.presentation.navigation.AppLaunchRequest
import com.namhs.cashnote.presentation.navigation.AppLaunchTarget
import com.namhs.cashnote.testing.FakeBudgetRepository
import com.namhs.cashnote.testing.FakeSettingsRepository
import com.namhs.cashnote.testing.FakeTransactionRepository
import com.namhs.cashnote.testing.MainDispatcherRule
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class MainViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val settingsRepository = FakeSettingsRepository()

    private var transactions = emptyList<Transaction>()

    private val versionCode = 4

    private fun viewModel(): MainViewModel {
        val isExistingUser =
            IsExistingUserUseCase(FakeTransactionRepository(transactions), FakeBudgetRepository())
        return MainViewModel(
            getThemeMode = GetThemeModeUseCase(settingsRepository),
            shouldShowOnboarding = ShouldShowOnboardingUseCase(settingsRepository, isExistingUser),
            shouldShowWhatsNew = ShouldShowWhatsNewUseCase(
                settingsRepository,
                isExistingUser,
                versionCode,
                listOf("백업 파일로 데이터를 저장하고 복원할 수 있어요")
            ),
            setWhatsNewSeen = SetWhatsNewSeenUseCase(settingsRepository, versionCode)
        )
    }

    private fun existingTransaction() = Transaction(
        amount = 5_000,
        type = TransactionType.EXPENSE,
        categoryId = 1,
        date = LocalDate.of(2026, 11, 13),
        createdAt = Instant.parse("2026-11-13T03:00:00Z")
    )

    // 업데이트 후 바뀐 점 안내

    @Test
    fun newInstall_doesNotShowWhatsNew() {
        val state = viewModel().uiState.value

        assertEquals(true, state.showOnboarding)
        assertFalse(state.showWhatsNew)
        assertEquals(versionCode, settingsRepository.whatsNewSeenVersionCode)
    }

    @Test
    fun updateWithData_showsWhatsNewWithoutSaving() {
        transactions = listOf(existingTransaction())

        val state = viewModel().uiState.value

        assertEquals(false, state.showOnboarding)
        assertTrue(state.showWhatsNew)
        assertNull(settingsRepository.whatsNewSeenVersionCode)
    }

    @Test
    fun whatsNewDismissed_hidesAndSaves() {
        transactions = listOf(existingTransaction())
        val viewModel = viewModel()

        viewModel.onIntent(MainIntent.WhatsNewDismissed)

        assertFalse(viewModel.uiState.value.showWhatsNew)
        assertEquals(versionCode, settingsRepository.whatsNewSeenVersionCode)
        // 다시 실행하면 안 보인다
        assertFalse(viewModel().uiState.value.showWhatsNew)
    }

    @Test
    fun launchTarget_blocksWhatsNewUntilOpened_withoutSaving() {
        transactions = listOf(existingTransaction())
        val viewModel = viewModel()

        viewModel.onIntent(
            MainIntent.LaunchTargetReceived(AppLaunchRequest(AppLaunchTarget.NEW_TRANSACTION))
        )
        assertTrue(viewModel.uiState.value.isOpeningLaunchTarget)

        viewModel.onIntent(MainIntent.LaunchTargetOpened)
        val state = viewModel.uiState.value
        assertFalse(state.isOpeningLaunchTarget)
        // 띄울 차례는 그대로라 홈으로 돌아오면 뜬다. 보지 않았으니 저장하지 않는다
        assertTrue(state.showWhatsNew)
        assertNull(settingsRepository.whatsNewSeenVersionCode)
    }

    // 첫 실행 안내

    @Test
    fun newInstall_showsOnboarding() {
        val state = viewModel().uiState.value

        assertEquals(true, state.showOnboarding)
        assertTrue(state.isLoaded)
    }

    @Test
    fun onboardingAlreadySeen_hidesOnboarding() {
        settingsRepository.onboardingCompleted = true

        assertEquals(false, viewModel().uiState.value.showOnboarding)
    }

    @Test
    fun updatedFromOldVersionWithData_hidesOnboarding() {
        transactions = listOf(
            Transaction(
                amount = 5_000,
                type = TransactionType.EXPENSE,
                categoryId = 1,
                date = LocalDate.of(2026, 11, 13),
                createdAt = Instant.parse("2026-11-13T03:00:00Z")
            )
        )

        assertEquals(false, viewModel().uiState.value.showOnboarding)
    }

    @Test
    fun onboardingFinished_hidesOnboarding() {
        val viewModel = viewModel()

        viewModel.onIntent(MainIntent.OnboardingFinished)

        assertEquals(false, viewModel.uiState.value.showOnboarding)
    }

    @Test
    fun launchTargetOnFirstRun_skipsOnboardingWithoutSaving() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(
                MainIntent.LaunchTargetReceived(AppLaunchRequest(AppLaunchTarget.NEW_TRANSACTION))
            )

            assertEquals(
                MainSideEffect.OpenLaunchTarget(AppLaunchRequest(AppLaunchTarget.NEW_TRANSACTION)),
                awaitItem()
            )
        }
        assertEquals(false, viewModel.uiState.value.showOnboarding)
        // 다음에 앱 아이콘으로 열면 다시 나오도록 봤다고 저장하지 않는다
        assertNull(settingsRepository.onboardingCompleted)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun launchTargetBeforeOnboardingDecided_stillSkipsOnboarding() {
        // 앱이 막 켜질 때는 안내 여부를 읽기 전에 알림 Intent가 먼저 들어온다
        val dispatcher = StandardTestDispatcher()
        Dispatchers.setMain(dispatcher)
        val viewModel = viewModel()
        assertNull(viewModel.uiState.value.showOnboarding)

        viewModel.onIntent(
            MainIntent.LaunchTargetReceived(AppLaunchRequest(AppLaunchTarget.STATISTICS))
        )
        dispatcher.scheduler.advanceUntilIdle()

        assertEquals(false, viewModel.uiState.value.showOnboarding)
    }

    // 화면 테마

    @Test
    fun themeMode_loadsSavedValue() {
        settingsRepository.themeMode.value = ThemeMode.DARK

        assertEquals(ThemeMode.DARK, viewModel().uiState.value.themeMode)
    }

    @Test
    fun themeMode_followsChanges() {
        val viewModel = viewModel()

        settingsRepository.themeMode.value = ThemeMode.LIGHT

        assertEquals(ThemeMode.LIGHT, viewModel.uiState.value.themeMode)
    }

    // 앱 밖에서 화면 열기

    @Test
    fun launchTargetReceived_opensTarget() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(
                MainIntent.LaunchTargetReceived(AppLaunchRequest(AppLaunchTarget.NEW_TRANSACTION))
            )

            assertEquals(
                MainSideEffect.OpenLaunchTarget(AppLaunchRequest(AppLaunchTarget.NEW_TRANSACTION)),
                awaitItem()
            )
        }
    }

    @Test
    fun launchTargetReceivedBeforeCollecting_isNotLost() = runTest {
        // 앱이 막 켜질 때는 화면이 구독하기 전에 Intent가 먼저 들어온다
        val viewModel = viewModel()
        viewModel.onIntent(
            MainIntent.LaunchTargetReceived(AppLaunchRequest(AppLaunchTarget.STATISTICS))
        )

        viewModel.sideEffect.test {
            assertEquals(
                MainSideEffect.OpenLaunchTarget(AppLaunchRequest(AppLaunchTarget.STATISTICS)),
                awaitItem()
            )
        }
    }

    @Test
    fun handledLaunchTarget_isNotDeliveredAgain() = runTest {
        // 화면 회전으로 구독이 다시 시작돼도 이미 처리한 화면 이동은 다시 오지 않는다
        val viewModel = viewModel()
        viewModel.onIntent(
            MainIntent.LaunchTargetReceived(AppLaunchRequest(AppLaunchTarget.NEW_TRANSACTION))
        )
        viewModel.sideEffect.test {
            awaitItem()
            cancelAndIgnoreRemainingEvents()
        }

        viewModel.sideEffect.test {
            expectNoEvents()
        }
    }
}
