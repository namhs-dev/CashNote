package com.namhs.cashnote.presentation.onboarding

import app.cash.turbine.test
import com.namhs.cashnote.domain.usecase.SetOnboardingCompletedUseCase
import com.namhs.cashnote.testing.FakeSettingsRepository
import com.namhs.cashnote.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class OnboardingViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val settingsRepository = FakeSettingsRepository()

    private fun viewModel() = OnboardingViewModel(SetOnboardingCompletedUseCase(settingsRepository))

    @Test
    fun init_notSaved() {
        viewModel()

        // 화면을 열기만 해서는 저장하지 않는다
        assertNull(settingsRepository.onboardingCompleted)
    }

    @Test
    fun skipClicked_savesAndFinishes() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(OnboardingIntent.SkipClicked)

            assertEquals(OnboardingSideEffect.Finished, awaitItem())
        }
        assertEquals(true, settingsRepository.onboardingCompleted)
    }

    @Test
    fun startClicked_savesAndFinishes() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(OnboardingIntent.StartClicked)

            assertEquals(OnboardingSideEffect.Finished, awaitItem())
        }
        assertEquals(true, settingsRepository.onboardingCompleted)
    }

    @Test
    fun clickedTwice_finishesOnce() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(OnboardingIntent.StartClicked)
            viewModel.onIntent(OnboardingIntent.StartClicked)

            assertEquals(OnboardingSideEffect.Finished, awaitItem())
            expectNoEvents()
        }
    }
}
