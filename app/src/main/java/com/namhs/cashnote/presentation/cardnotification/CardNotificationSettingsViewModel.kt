package com.namhs.cashnote.presentation.cardnotification

import androidx.lifecycle.viewModelScope
import com.namhs.cashnote.R
import com.namhs.cashnote.domain.usecase.ObserveCardNotificationEnabledUseCase
import com.namhs.cashnote.domain.usecase.SetCardNotificationEnabledUseCase
import com.namhs.cashnote.presentation.base.MviViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.launch

/**
 * 카드 결제 알림으로 입력 켜기·끄기 (#130).
 *
 * 켤 때는 무엇을 읽고 저장하는지 알리는 다이얼로그에서 동의를 받은 뒤에만 켠다.
 * 알림 접근이 없으면 이어서 시스템 설정을 연다. 끌 때는 앱 설정만 끄고(알림을 읽지 않는다),
 * 시스템의 알림 접근은 사용자가 원하면 설정 화면에서 직접 거둔다
 */
@HiltViewModel
class CardNotificationSettingsViewModel @Inject constructor(
    observeCardNotificationEnabled: ObserveCardNotificationEnabledUseCase,
    private val setCardNotificationEnabled: SetCardNotificationEnabledUseCase
) : MviViewModel<
    CardNotificationSettingsUiState,
    CardNotificationSettingsIntent,
    CardNotificationSettingsSideEffect
    >(CardNotificationSettingsUiState()) {
    init {
        viewModelScope.launch {
            observeCardNotificationEnabled().collect { setState { copy(enabled = it) } }
        }
    }

    override fun onIntent(intent: CardNotificationSettingsIntent) {
        when (intent) {
            CardNotificationSettingsIntent.BackClicked ->
                postSideEffect(CardNotificationSettingsSideEffect.NavigateBack)

            is CardNotificationSettingsIntent.Toggled -> if (intent.enabled) {
                setState { copy(isDisclosureVisible = true) }
            } else {
                save(false)
            }

            CardNotificationSettingsIntent.DisclosureAccepted -> {
                setState { copy(isDisclosureVisible = false) }
                save(true)
                // 아직 확인하지 못했으면(null) 설정을 연다. 이미 허용돼 있었다면 한 번 더 열릴 뿐이다 (#240)
                if (uiState.value.hasNotificationAccess != true) {
                    postSideEffect(
                        CardNotificationSettingsSideEffect.OpenNotificationAccessSettings
                    )
                }
            }

            CardNotificationSettingsIntent.DisclosureDismissed ->
                setState { copy(isDisclosureVisible = false) }

            is CardNotificationSettingsIntent.NotificationAccessChecked ->
                setState { copy(hasNotificationAccess = intent.granted) }

            CardNotificationSettingsIntent.OpenNotificationAccessClicked ->
                postSideEffect(CardNotificationSettingsSideEffect.OpenNotificationAccessSettings)
        }
    }

    private fun save(enabled: Boolean) {
        viewModelScope.launch {
            try {
                setCardNotificationEnabled(enabled)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                postSideEffect(
                    CardNotificationSettingsSideEffect.ShowMessage(
                        R.string.card_notification_save_failed
                    )
                )
            }
        }
    }
}
