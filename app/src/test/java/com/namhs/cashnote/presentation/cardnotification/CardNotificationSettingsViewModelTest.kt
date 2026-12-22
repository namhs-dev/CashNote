package com.namhs.cashnote.presentation.cardnotification

import app.cash.turbine.test
import com.namhs.cashnote.domain.usecase.ObserveCardNotificationEnabledUseCase
import com.namhs.cashnote.domain.usecase.SetCardNotificationEnabledUseCase
import com.namhs.cashnote.testing.FakeSettingsRepository
import com.namhs.cashnote.testing.MainDispatcherRule
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/** 카드 결제 알림으로 입력 켜기(동의 후)·끄기와 알림 접근 안내 (#130) */
class CardNotificationSettingsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val settingsRepository = FakeSettingsRepository()

    private fun viewModel() = CardNotificationSettingsViewModel(
        ObserveCardNotificationEnabledUseCase(settingsRepository),
        SetCardNotificationEnabledUseCase(settingsRepository)
    )

    @Test
    fun initialState_accessUnknown_showsNoWarning() {
        settingsRepository.cardNotificationEnabled.value = true
        val viewModel = viewModel()

        // 권한을 확인하기 전에는 "모름"이라 빨간 안내를 띄우지 않는다 (#240)
        assertNull(viewModel.uiState.value.hasNotificationAccess)
        assertFalse(viewModel.uiState.value.needsNotificationAccess)
    }

    @Test
    fun accepting_beforeAccessChecked_opensAccessSettings() = runTest {
        val viewModel = viewModel()
        viewModel.onIntent(CardNotificationSettingsIntent.Toggled(true))

        viewModel.sideEffect.test {
            viewModel.onIntent(CardNotificationSettingsIntent.DisclosureAccepted)

            // 아직 확인하지 못했으면 허용하러 가는 쪽을 택한다 (#240)
            assertEquals(
                CardNotificationSettingsSideEffect.OpenNotificationAccessSettings,
                awaitItem()
            )
        }
        assertTrue(settingsRepository.cardNotificationEnabled.value)
    }

    @Test
    fun turningOn_asksConsentFirst() {
        val viewModel = viewModel()

        viewModel.onIntent(CardNotificationSettingsIntent.Toggled(true))

        assertTrue(viewModel.uiState.value.isDisclosureVisible)
        assertFalse(settingsRepository.cardNotificationEnabled.value)
    }

    @Test
    fun dismissingConsent_keepsOff() {
        val viewModel = viewModel()
        viewModel.onIntent(CardNotificationSettingsIntent.Toggled(true))

        viewModel.onIntent(CardNotificationSettingsIntent.DisclosureDismissed)

        assertFalse(viewModel.uiState.value.isDisclosureVisible)
        assertFalse(settingsRepository.cardNotificationEnabled.value)
    }

    @Test
    fun accepting_withoutAccess_turnsOnAndOpensAccessSettings() = runTest {
        val viewModel = viewModel()
        viewModel.onIntent(CardNotificationSettingsIntent.NotificationAccessChecked(false))
        viewModel.onIntent(CardNotificationSettingsIntent.Toggled(true))

        viewModel.sideEffect.test {
            viewModel.onIntent(CardNotificationSettingsIntent.DisclosureAccepted)

            assertEquals(
                CardNotificationSettingsSideEffect.OpenNotificationAccessSettings,
                awaitItem()
            )
        }
        val state = viewModel.uiState.value
        assertTrue(settingsRepository.cardNotificationEnabled.value)
        assertEquals(true, state.enabled)
        assertFalse(state.isDisclosureVisible)
        assertTrue(state.needsNotificationAccess)
    }

    @Test
    fun accepting_withAccess_turnsOnWithoutLeaving() = runTest {
        val viewModel = viewModel()
        viewModel.onIntent(CardNotificationSettingsIntent.NotificationAccessChecked(true))
        viewModel.onIntent(CardNotificationSettingsIntent.Toggled(true))

        viewModel.sideEffect.test {
            viewModel.onIntent(CardNotificationSettingsIntent.DisclosureAccepted)

            expectNoEvents()
        }
        assertTrue(settingsRepository.cardNotificationEnabled.value)
        assertFalse(viewModel.uiState.value.needsNotificationAccess)
    }

    @Test
    fun turningOff_savesWithoutConsent() {
        settingsRepository.cardNotificationEnabled.value = true
        val viewModel = viewModel()

        viewModel.onIntent(CardNotificationSettingsIntent.Toggled(false))

        assertFalse(settingsRepository.cardNotificationEnabled.value)
        assertFalse(viewModel.uiState.value.isDisclosureVisible)
    }

    @Test
    fun accessGrantedLater_clearsWarning() {
        settingsRepository.cardNotificationEnabled.value = true
        val viewModel = viewModel()
        viewModel.onIntent(CardNotificationSettingsIntent.NotificationAccessChecked(false))
        assertTrue(viewModel.uiState.value.needsNotificationAccess)

        viewModel.onIntent(CardNotificationSettingsIntent.NotificationAccessChecked(true))

        assertFalse(viewModel.uiState.value.needsNotificationAccess)
    }

    @Test
    fun openAccessAndBack_postEffects() = runTest {
        val viewModel = viewModel()

        viewModel.sideEffect.test {
            viewModel.onIntent(CardNotificationSettingsIntent.OpenNotificationAccessClicked)
            assertEquals(
                CardNotificationSettingsSideEffect.OpenNotificationAccessSettings,
                awaitItem()
            )
            viewModel.onIntent(CardNotificationSettingsIntent.BackClicked)
            assertEquals(CardNotificationSettingsSideEffect.NavigateBack, awaitItem())
        }
    }
}
