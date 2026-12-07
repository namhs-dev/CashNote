package com.namhs.cashnote.presentation

import app.cash.turbine.test
import com.namhs.cashnote.domain.model.ThemeMode
import com.namhs.cashnote.domain.usecase.GetThemeModeUseCase
import com.namhs.cashnote.presentation.navigation.AppLaunchTarget
import com.namhs.cashnote.testing.FakeSettingsRepository
import com.namhs.cashnote.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class MainViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val settingsRepository = FakeSettingsRepository()

    private fun viewModel() = MainViewModel(GetThemeModeUseCase(settingsRepository))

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
            viewModel.onIntent(MainIntent.LaunchTargetReceived(AppLaunchTarget.NEW_TRANSACTION))

            assertEquals(
                MainSideEffect.OpenLaunchTarget(AppLaunchTarget.NEW_TRANSACTION),
                awaitItem()
            )
        }
    }

    @Test
    fun launchTargetReceivedBeforeCollecting_isNotLost() = runTest {
        // 앱이 막 켜질 때는 화면이 구독하기 전에 Intent가 먼저 들어온다
        val viewModel = viewModel()
        viewModel.onIntent(MainIntent.LaunchTargetReceived(AppLaunchTarget.STATISTICS))

        viewModel.sideEffect.test {
            assertEquals(
                MainSideEffect.OpenLaunchTarget(AppLaunchTarget.STATISTICS),
                awaitItem()
            )
        }
    }

    @Test
    fun handledLaunchTarget_isNotDeliveredAgain() = runTest {
        // 화면 회전으로 구독이 다시 시작돼도 이미 처리한 화면 이동은 다시 오지 않는다
        val viewModel = viewModel()
        viewModel.onIntent(MainIntent.LaunchTargetReceived(AppLaunchTarget.NEW_TRANSACTION))
        viewModel.sideEffect.test {
            awaitItem()
            cancelAndIgnoreRemainingEvents()
        }

        viewModel.sideEffect.test {
            expectNoEvents()
        }
    }
}
